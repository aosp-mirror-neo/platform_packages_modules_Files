/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.services.local.localstorage

import android.content.ContentResolver
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.database.getLongOrNull
import androidx.exifinterface.media.ExifInterface
import androidx.paging.InvalidatingPagingSourceFactory
import com.android.filesapp.R
import com.android.filesapp.services.local.ChildrenQueryable
import com.android.filesapp.services.local.DataSource
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.services.local.PackedItem
import com.android.filesapp.services.local.PackedItemType
import com.android.filesapp.services.local.PagedQueryManager
import com.android.filesapp.services.local.capabilityBitField
import com.android.filesapp.services.local.observeQuery
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.ExifData
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.RootCategory
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.ChildCreatable
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.capability.ExifMetadataRetrievable
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ItemPath
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.shared.capability.PathQueryable
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.shared.isImage
import com.android.filesapp.shared.isVideo
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.toExifData
import java.io.File as IoFile
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.io.path.absolutePathString
import kotlin.io.path.exists
import kotlin.io.path.isWritable
import kotlin.io.path.name
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withContext

/**
 * LocalStorageDataSource provides access to local storage using standard java.io.File APIs and
 * MediaStore operations.
 *
 * It is responsible for:
 * 1. Discovering and surfacing storage volumes (Internal Storage, SD Cards, USB drives) as [Root]s.
 * 2. Mapping absolute file paths to the app's unified [Item] model.
 * 3. Monitoring volume mounting changes to keep the root list up-to-date.
 * 4. Providing paginated access to the contents of local directories.
 *
 * @param context The context for the UserHandle that this data source operates on. IMPORTANT: This
 *   context object must be the correct context for the userHandle that is also passed in this
 *   constructor, as this class does not internally re-create its context, and instances of this
 *   class are intended to be bound to a specific userHandle.
 * @param userHandle The user profile this data source operates under.
 * @param authority The specific authority of the `DocumentsProvider` (e.g.,
 *   "com.android.providers.downloads.documents").
 * @param observationManager Manager for observing URI changes and dispatching updates.
 * @param serviceScope A coroutine scope tied to the lifecycle of the service, used for long-running
 *   observation jobs.
 */
class LocalStorageDataSource(
    private val userContext: Context,
    override val userHandle: UserHandle,
    private val observationManager: ObservationManager,
    private val serviceScope: CoroutineScope,
    private val backgroundDispatcher: CoroutineDispatcher,
    private val pagedQueryManager: PagedQueryManager,
) : DataSource {

    override val sourceName: DataSourceName = SOURCE_NAME

    companion object {
        /** The unique source identifier for the local filesystem backend. */
        val SOURCE_NAME = DataSourceName("com.android.filesapp.localstoragedatasource")
        private const val TAG = "LocalStorageDataSource"
    }

    // Maps a directory path to the list of active Paging factories given to the UI
    private val activeFactories =
        ConcurrentHashMap<
            String,
            CopyOnWriteArrayList<InvalidatingPagingSourceFactory<Int, Item>>,
        >()
    // Maps a directory path to its active observation Job
    private val activeJobs = ConcurrentHashMap<String, Job>()

    // Cache of known roots for this data source's user.
    @Volatile private var rootCache: List<PackedItem>? = null

    private val sourceIconDeferred: Deferred<Drawable.ConstantState> =
        serviceScope.async(backgroundDispatcher, start = CoroutineStart.LAZY) {
            // TODO(b/530780608): Conditionally return desktop or phone icons instead of hardcoding.
            requireNotNull(userContext.getDrawable(R.drawable.ic_phone)?.constantState)
        }

    /** A shared source icon handler for all files in this data source. */
    private val sourceIconHandler = SourceAttributable {
        runCatching { sourceIconDeferred.await() }
    }

    override fun observeRoots(): Flow<List<PackedItem>> =
        flow {
                Log.d(TAG, "Initial load of volume roots.")
                emit(getRoots())

                observationManager
                    .observeBroadcast(userHandle, ObservationManager.BroadcastType.VolumeChanges)
                    .collect {
                        Log.d(TAG, "Volume change detected, updating roots.")
                        emit(getRoots())
                    }
            }
            .conflate()

    /**
     * Queries the [StorageManager] for all currently mounted storage volumes and converts them into
     * [PackedItem] items representing roots.
     */
    private suspend fun getRoots(): List<PackedItem> =
        withContext(backgroundDispatcher) {
            val roots: List<PackedItem> =
                runCatching {
                        val storageManager =
                            requireNotNull(userContext.getSystemService(StorageManager::class.java))
                        val volumes = storageManager.storageVolumes
                        Log.d(TAG, "getRoots: found ${volumes.size} volumes")
                        volumes.mapNotNull { volume ->
                            val dir = volume.directory
                            if (dir == null) {
                                Log.w(
                                    TAG,
                                    "getRoots: volume ${volume.getDescription(userContext)} directory is null",
                                )
                                return@mapNotNull null
                            }
                            val rootId = ItemId(sourceName, dir.absolutePath, userHandle.identifier)
                            Log.d(
                                TAG,
                                "getRoots: Mapping volume ${volume.getDescription(userContext)} at ${dir.absolutePath}",
                            )

                            // Override the volume name to be the device name for the primary volume
                            // only, otherwise use the volume description for this root.
                            val displayName =
                                if (volume.isPrimary && volume.isEmulated) {
                                    Settings.Global.getString(
                                        userContext.contentResolver,
                                        Settings.Global.DEVICE_NAME,
                                    )
                                } else {
                                    volume.getDescription(userContext)
                                }
                            val category =
                                if (volume.isPrimary && volume.isEmulated) {
                                    RootCategory.Local
                                } else {
                                    // TODO(b/535759198): We need a better way to identify if the
                                    // device
                                    // is an SD card vs USB or other removable media.
                                    RootCategory.Sd
                                }

                            PackedItem(
                                PackedItemType.Root,
                                itemId = rootId,
                                displayName = displayName,
                                size = null,
                                lastModifiedMs = dir.lastModified(),
                                mimeType = null,
                                totalBytes = dir.totalSpace,
                                availableBytes = dir.usableSpace,
                                itemCapabilities =
                                    capabilityBitField(
                                        Capability.CHILD_CREATABLE to
                                            (dir.exists() && dir.canWrite()),
                                        Capability.PATH_QUERYABLE to true,
                                    ),
                                isLocalOnly = true,
                                category = category,
                            )
                        }
                    }
                    .getOrDefault(emptyList())

            if (roots.isNotEmpty()) {
                rootCache = roots
            }
            roots
        }

    override fun resolveItem(itemId: ItemId): FlowResult<PackedItem> {
        return flow {
            emit(LoadingResponse.Loading(null))
            val path =
                itemId.toInternalId().getOrElse {
                    emit(LoadingResponse.Error(it))
                    return@flow
                }
            getRoot(path)?.let {
                emit(LoadingResponse.Success(it))
                return@flow
            }
            val initialItem =
                getItem(path).getOrElse {
                    emit(LoadingResponse.Error(it))
                    return@flow
                }
            emit(LoadingResponse.Success(initialItem))

            Log.d(TAG, "resolveItem: Starting observation for $path")
            observationManager.observeLocalFile(userHandle, path.absolutePathString()).collect {
                Log.d(TAG, "resolveItem: Change detected for $path, refetching...")
                val updatedItem =
                    getItem(path).getOrElse {
                        emit(LoadingResponse.Error(it))
                        return@collect
                    }
                emit(LoadingResponse.Success(updatedItem))
            }
        }
    }

    override fun children(parentItemId: ItemId): FlowResult<List<PackedItem>> = channelFlow {
        val dir =
            parentItemId.toInternalId().getOrElse {
                send(LoadingResponse.Error(it))
                return@channelFlow
            }

        suspend fun listDirectory() =
            withContext(backgroundDispatcher) {
                Log.d(TAG, "FileSystemDataSource: listing children for $dir")
                try {
                    // None should be not found.
                    val packedItems =
                        Files.list(dir).toList().mapNotNull { getItem(it).getOrNull() }
                    send(LoadingResponse.Success(packedItems))
                } catch (e: Exception) {
                    Log.e(TAG, "Error listing files in $dir", e)
                    send(LoadingResponse.Error(e))
                }
            }

        send(LoadingResponse.Loading(null))
        listDirectory()
        observationManager.observeLocalFile(userHandle, dir.absolutePathString()).collect {
            Log.d(TAG, "children: Change detected for $dir, refetching...")
            listDirectory()
        }
    }

    override fun search(parentItemId: ItemId, searchTerm: String): FlowResult<List<PackedItem>> {
        // TODO(b/535759198)
        return flowOf(LoadingResponse.Success(emptyList()))
    }

    override fun recents(rootItemId: ItemId): FlowResult<List<PackedItem>> = flow {
        rootItemId.toInternalId().getOrElse {
            emit(LoadingResponse.Error(it))
            return@flow
        }

        // Check if root exists
        val root =
            getRoot(rootItemId)
                ?: run {
                    emit(
                        LoadingResponse.Error(FileNotFoundException("Root not found: $rootItemId"))
                    )
                    return@flow
                }

        if (root.category != RootCategory.Local) {
            emit(
                LoadingResponse.Error(
                    UnsupportedOperationException("Recents not supported for this root")
                )
            )
            return@flow
        }

        emit(LoadingResponse.Loading(null))

        val projection =
            arrayOf(
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.Files.FileColumns.MIME_TYPE,
            )

        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"

        val queryArgs =
            Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED),
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
                )
                putInt(ContentResolver.QUERY_ARG_LIMIT, DataSource.MAX_RECENTS_LIMIT)
            }

        emitAll(
            observeQuery(
                context = userContext,
                backgroundDispatcher = backgroundDispatcher,
                uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
                projection = projection,
                limit = DataSource.MAX_RECENTS_LIMIT,
                queryArgs = queryArgs,
            ) { cursor ->
                val dataIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val displayNameIndex =
                    cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateModifiedIndex =
                    cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeTypeIndex =
                    cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                val pathString = cursor.getString(dataIndex) ?: return@observeQuery null
                val file = IoFile(pathString)
                if (!file.exists() || file.isDirectory) {
                    return@observeQuery null
                }

                val displayName = cursor.getString(displayNameIndex)
                val size = cursor.getLongOrNull(sizeIndex)
                val dateModifiedSeconds = cursor.getLongOrNull(dateModifiedIndex)
                val mimeType = cursor.getString(mimeTypeIndex)

                val itemId = ItemId(sourceName, pathString, userHandle.identifier)
                val mime = MimeType(mimeType)

                val isWritable = file.canWrite()
                val canDelete = isWritable
                val hasMetadata = mime.isImage() || mime.isVideo()

                val capabilities =
                    capabilityBitField(
                        Capability.DELETABLE to canDelete,
                        Capability.EXIF_METADATA_RETRIEVABLE to hasMetadata,
                        Capability.PATH_QUERYABLE to true,
                    )

                PackedItem(
                    type = PackedItemType.File,
                    itemId = itemId,
                    displayName = displayName ?: file.name,
                    size = size,
                    lastModifiedMs = dateModifiedSeconds?.let { it * 1000L },
                    mimeType = mimeType,
                    itemCapabilities = capabilities,
                )
            }
        )
    }

    override fun hydrate(item: PackedItem): Item {
        val path = Paths.get(item.itemId.internalId)
        val deletable =
            if ((item.itemCapabilities and Capability.DELETABLE.mask) != 0L) {
                object : Deletable {
                    override val id = item.itemId
                }
            } else null
        val childCreatable =
            if ((item.itemCapabilities and Capability.CHILD_CREATABLE.mask) != 0L) {
                LocalStorageChildCreatable(path)
            } else null
        val exifRetriever =
            if ((item.itemCapabilities and Capability.EXIF_METADATA_RETRIEVABLE.mask) != 0L) {
                LocalStorageExifMetadataRetrievable(path)
            } else null
        val pathQueryable =
            if ((item.itemCapabilities and Capability.PATH_QUERYABLE.mask) != 0L) {
                LocalStoragePathQueryable(path)
            } else null
        return when (item.type) {
            is PackedItemType.Root -> {
                Root(
                    id = item.itemId,
                    displayName = item.displayName,
                    lastModifiedMs = null,
                    capabilities =
                        ItemCapabilities.with(
                            sourceAttributable = sourceIconHandler,
                            childCreatable = childCreatable,
                            queryable = ChildrenQueryable(pagedQueryManager, this, item.itemId),
                            pathQueryable = pathQueryable,
                        ),
                    totalBytes = item.totalBytes,
                    availableBytes = item.availableBytes,
                    isLocalOnly = item.isLocalOnly,
                    category = item.category,
                )
            }
            is PackedItemType.Directory -> {
                Directory(
                    id = item.itemId,
                    displayName = item.displayName,
                    lastModifiedMs = item.lastModifiedMs,
                    capabilities =
                        ItemCapabilities.with(
                            deletable = deletable,
                            sourceAttributable = sourceIconHandler,
                            childCreatable = childCreatable,
                            queryable = ChildrenQueryable(pagedQueryManager, this, item.itemId),
                            pathQueryable = pathQueryable,
                        ),
                )
            }
            is PackedItemType.File -> {
                val openable = Openable {
                    withContext(backgroundDispatcher) {
                        runCatching {
                            ParcelFileDescriptor.open(
                                path.toFile(),
                                ParcelFileDescriptor.MODE_READ_ONLY,
                            )
                        }
                    }
                }
                File(
                    id = item.itemId,
                    displayName = item.displayName,
                    lastModifiedMs = item.lastModifiedMs,
                    capabilities =
                        ItemCapabilities.with(
                            deletable = deletable,
                            openable = openable,
                            sourceAttributable = sourceIconHandler,
                            exifMetadataRetrievable = exifRetriever,
                            pathQueryable = pathQueryable,
                        ),
                    mimeType = MimeType.File(item.mimeType),
                    size = item.size ?: 0,
                )
            }
        }
    }

    private suspend fun getItem(path: Path): Result<PackedItem> =
        withContext(backgroundDispatcher) {
            val root = getRoot(path)
            if (root != null) {
                return@withContext Result.success(root)
            }
            if (!path.exists()) {
                return@withContext Result.failure(FileNotFoundException("not found: $path"))
            }
            val attrs = Files.readAttributes(path, BasicFileAttributes::class.java)
            val extension = MimeTypeMap.getFileExtensionFromUrl(path.absolutePathString())
            val mimeType =
                if (attrs.isDirectory) {
                    MimeType.Dir
                } else {
                    MimeType.File(
                        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())
                    )
                }
            val isWritable = path.isWritable()
            val canDelete = isWritable && path.parent?.isWritable() == true
            val canCreateChild = attrs.isDirectory && isWritable
            val hasMetadata = !attrs.isDirectory && (mimeType.isImage() || mimeType.isVideo())
            Result.success(
                PackedItem(
                    if (attrs.isDirectory) PackedItemType.Directory else PackedItemType.File,
                    itemId = ItemId(sourceName, path.absolutePathString(), userHandle.identifier),
                    displayName = path.name,
                    lastModifiedMs = attrs.lastModifiedTime().toMillis(),
                    mimeType = mimeType.value,
                    size = attrs.size(),
                    totalBytes = null,
                    availableBytes = null,
                    itemCapabilities =
                        capabilityBitField(
                            Capability.DELETABLE to canDelete,
                            Capability.CHILD_CREATABLE to canCreateChild,
                            Capability.EXIF_METADATA_RETRIEVABLE to hasMetadata,
                            Capability.PATH_QUERYABLE to true,
                        ),
                )
            )
        }

    /** If a given root matches the predicate, returns the root. */
    private suspend fun getRoot(predicate: (PackedItem) -> Boolean): PackedItem? {
        // Ensure roots are cached for this user.
        val knownRoots = rootCache ?: getRoots()
        return knownRoots.find(predicate)
    }

    /** If a given [path] matches an existing root, returns the root. */
    private suspend fun getRoot(path: Path): PackedItem? {
        return getRoot { it.itemId.internalId == path.absolutePathString() }
    }

    /** If a given [itemId] matches an existing root, returns the root. */
    private suspend fun getRoot(itemId: ItemId): PackedItem? {
        return getRoot { it.itemId == itemId }
    }

    /**
     * Attempt to convert an [ItemId] to internal item ID representation (absolute path). If
     * successful, the returned path exists, and belongs to this data source and user.
     */
    private fun ItemId.toInternalId(): Result<Path> {
        val expectedSource = this@LocalStorageDataSource.sourceName
        if (source != expectedSource) {
            return Result.failure(
                IllegalArgumentException("source mismatch: want=$expectedSource itemId=$this")
            )
        }
        val expectedUserId: Int = userHandle.identifier
        if (userId != expectedUserId) {
            return Result.failure(
                IllegalArgumentException("userId mismatch, want=$expectedUserId itemId=$this")
            )
        }
        val path = Paths.get(internalId)
        if (!path.exists()) {
            return Result.failure(IllegalArgumentException("not found: $path"))
        }
        return Result.success(path)
    }

    private inner class LocalStoragePathQueryable(private val itemPath: Path) : PathQueryable {
        override suspend fun path(): Result<ItemPath> {
            return withContext(backgroundDispatcher) {
                runCatching {
                    val items =
                        buildList {
                                var current: Path? = itemPath
                                while (current != null) {
                                    val item = getItem(current).map { hydrate(it) }.getOrThrow()
                                    add(item)
                                    if (item is Root) {
                                        return@buildList
                                    }
                                    current = current.parent
                                }
                                throw IllegalStateException("root not found for $itemPath")
                            }
                            .reversed()
                    ItemPath(
                        root =
                            items.first() as? Root
                                ?: throw IllegalStateException("expected first item to be root"),
                        dirs =
                            items.drop(1).dropLast(1).map {
                                it as? Directory
                                    ?: throw IllegalStateException(
                                        "expected intermediate items to be directories"
                                    )
                            },
                        self = items.last(),
                    )
                }
            }
        }
    }

    private inner class LocalStorageChildCreatable(private val path: Path) : ChildCreatable {
        override suspend fun create(displayName: String, mimeType: MimeType): Result<Item> {
            return runCatching {
                    withContext(backgroundDispatcher) {
                        val newFilePath = path.resolve(displayName)
                        if (mimeType is MimeType.Dir) {
                            Files.createDirectory(newFilePath)
                        } else {
                            Files.createFile(newFilePath)
                        }
                    }
                }
                .mapCatching { createdPath ->
                    getItem(createdPath).map { hydrate(it) }.getOrThrow()
                }
        }
    }

    private inner class LocalStorageExifMetadataRetrievable(private val path: Path) :
        ExifMetadataRetrievable {
        override suspend fun getExif(): Result<ExifData> {
            return withContext(backgroundDispatcher) {
                runCatching { ExifInterface(path.toFile()).toExifData() }
            }
        }
    }
}
