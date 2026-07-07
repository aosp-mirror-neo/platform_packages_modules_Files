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

package com.android.filesapp.services.local.data

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.android.filesapp.R
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Deletable
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Openable
import com.android.filesapp.shared.ParentQueryable
import com.android.filesapp.shared.Queryable
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.SourceAttributable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import java.io.File as JavaFile
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/**
 * FileSystemDataSource provides access to the local filesystem using standard java.io.File APIs.
 *
 * It is responsible for:
 * 1. Discovering and surfacing storage volumes (Internal Storage, SD Cards, USB drives) as [Root]s.
 * 2. Mapping physical [JavaFile] objects to the app's unified [Item] model.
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
class FileSystemDataSource(
    private val userContext: Context,
    override val userHandle: UserHandle,
    private val observationManager: ObservationManager,
    private val serviceScope: CoroutineScope,
    private val backgroundDispatcher: CoroutineDispatcher,
) : DataSource {

    override val sourceName: DataSourceName = SOURCE_NAME

    companion object {
        /** The unique source identifier for the local filesystem backend. */
        val SOURCE_NAME = DataSourceName("com.android.filesapp.filesystemdatasource")
        private const val TAG = "FileSystemDataSource"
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
    @Volatile private var rootCache: List<Root>? = null

    private val sourceIconDeferred: Deferred<Drawable.ConstantState> =
        serviceScope.async(backgroundDispatcher, start = CoroutineStart.LAZY) {
            // TODO(b/530780608): Conditionally return desktop or phone icons instead of hardcoding.
            requireNotNull(userContext.getDrawable(R.drawable.ic_phone)?.constantState)
        }

    /** A shared source icon handler for all files in this data source. */
    private val sourceIconHandler = SourceAttributable {
        runCatching { sourceIconDeferred.await() }
    }

    /** A shared deletable handler for all files in this data source. */
    private val deletableHandler = Deletable { items ->
        withContext(Dispatchers.IO) {
            // TODO(b/500909776): Use the operation service for background execution.
            items.chunked(10).forEach { batch ->
                batch
                    .map { item ->
                        async {
                            val file = JavaFile(item.id.internalId)
                            if (file.exists()) {
                                Log.d(TAG, "Deleting file: ${file.absolutePath}")
                                val deleted = runInterruptible { file.deleteRecursively() }
                                if (!deleted) {
                                    throw IOException("Failed to delete file: ${file.absolutePath}")
                                }
                            }
                        }
                    }
                    .awaitAll()
            }
        }
    }

    override fun observeRoots(): Flow<List<Root>> =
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
     * [Root] items.
     */
    private fun getRoots(): List<Root> {
        val roots: List<Root> =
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
                            if (volume.isPrimary() && volume.isEmulated()) {
                                Settings.Global.getString(
                                    userContext.contentResolver,
                                    Settings.Global.DEVICE_NAME,
                                )
                            } else {
                                volume.getDescription(userContext)
                            }

                        Root(
                            id = rootId,
                            displayName,
                            lastModifiedMs = dir.lastModified(),
                            totalBytes = dir.totalSpace,
                            availableBytes = dir.usableSpace,
                            capabilities =
                                ItemCapabilities(
                                    queryable = FileSystemQueryable(dir),
                                    sourceAttributable = sourceIconHandler,
                                ),
                        )
                    }
                }
                .getOrDefault(emptyList())

        if (roots.isNotEmpty()) {
            rootCache = roots
        }
        return roots
    }

    override fun resolveItem(itemId: ItemId): FlowResult<Item> {
        return flow {
            emit(LoadingResponse.Loading(null))
            val path = itemId.internalId
            val initialItem = getItem(itemId)
            if (initialItem != null) {
                Log.d(TAG, "resolveItem: Initial item found: ${initialItem.displayName}")
                emit(LoadingResponse.Success(initialItem))
            } else {
                Log.e(TAG, "resolveItem: Item not found: $path")
                emit(LoadingResponse.Error(IllegalArgumentException("Item not found: $path")))
                return@flow
            }

            Log.d(TAG, "resolveItem: Starting observation for $path")
            observationManager.observeLocalFile(userHandle, path).collect {
                Log.d(TAG, "resolveItem: Change detected for $path, refetching...")
                val updatedItem = getItem(itemId)
                if (updatedItem != null) {
                    emit(LoadingResponse.Success(updatedItem))
                } else {
                    Log.e(TAG, "resolveItem: Updated item not found after change: $path")
                    emit(
                        LoadingResponse.Error(IllegalArgumentException("Item deleted or not found"))
                    )
                }
            }
        }
    }

    /**
     * Attempts to resolve a specific [ItemId] into a physical [Item].
     *
     * @param itemId The identifier containing the source and the absolute file path.
     * @return The resolved [Item], or null if the source is incorrect or the file doesn't exist.
     */
    internal fun getItem(itemId: ItemId): Item? {
        if (itemId.source != sourceName) return null
        val javaFile = JavaFile(itemId.internalId)
        if (!javaFile.exists()) {
            Log.w(TAG, "getItem: File does not exist: ${itemId.internalId}")
            return null
        }
        return fileToItem(javaFile)
    }

    /**
     * Converts a standard [JavaFile] into the domain [Item] model (File, Directory, or Root).
     *
     * This method also reconstructs the parent hierarchy to ensure the [Item] has the correct
     * context for navigation and breadcrumbs.
     */
    internal fun fileToItem(javaFile: JavaFile): Item {
        val itemId = ItemId(sourceName, javaFile.absolutePath, userHandle.identifier)

        // Ensure roots are cached for this user
        val knownRoots = rootCache ?: getRoots()

        // Check if the file itself is a root
        val currentRoot = knownRoots.find { it.id.internalId == javaFile.absolutePath }
        if (currentRoot != null) {
            return currentRoot
        }

        val isDeletable =
            javaFile.exists() && javaFile.canWrite() && javaFile.parentFile?.canWrite() == true
        val deletable = if (isDeletable) deletableHandler else null

        return if (javaFile.isDirectory) {
            Directory(
                id = itemId,
                displayName = javaFile.name,
                lastModifiedMs = javaFile.lastModified(),
                capabilities =
                    ItemCapabilities(
                        queryable = FileSystemQueryable(javaFile),
                        deletable = deletable,
                        parentQueryable = FileSystemParentQueryable(javaFile),
                        sourceAttributable = sourceIconHandler,
                    ),
            )
        } else {
            val extension = MimeTypeMap.getFileExtensionFromUrl(javaFile.absolutePath)
            val mimeType =
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())
            // TODO(b/526476541): Should be shared.
            val openable = Openable {
                withContext(backgroundDispatcher) {
                    runCatching {
                        ParcelFileDescriptor.open(javaFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                }
            }
            File(
                id = itemId,
                displayName = javaFile.name,
                lastModifiedMs = javaFile.lastModified(),
                mimeType = MimeType.File(mimeType),
                size = javaFile.length(),
                capabilities =
                    ItemCapabilities(
                        deletable = deletable,
                        // TODO(b/526476541): Should be shared.
                        parentQueryable = FileSystemParentQueryable(javaFile),
                        openable = openable,
                        sourceAttributable = sourceIconHandler,
                    ),
            )
        }
    }

    /**
     * Implementation of [Queryable] for local directories.
     *
     * Creates a self-invalidating factory for the UI and binds the lifecycle of the directory
     * observation to the provided UI CoroutineScope.
     */
    private inner class FileSystemQueryable(private val dir: JavaFile) : Queryable {

        override suspend fun children(
            observeScope: CoroutineScope,
            sortState: SortState,
        ): PagedQueryResult {
            val path = dir.absolutePath
            val itemId = ItemId(sourceName, path, userHandle.identifier)
            Log.d(TAG, "FileSystemQueryable: children request for $path")

            // Create the factory
            val factory = InvalidatingPagingSourceFactory { FileSystemPagingSource(dir) }

            // Register the factory as an active listener for this path
            val listeners = activeFactories.getOrPut(path) { CopyOnWriteArrayList() }
            listeners.add(factory)

            // Start the backend observation job if it isn't already running
            if (activeJobs[path]?.isActive != true) {
                activeJobs[path] =
                    serviceScope.launch {
                        observationManager.observeLocalFile(userHandle, path).collect {
                            // Observer has notified of a change. (There's no data here it's just an
                            // empty [Unit].) All the paging sources that are tied to this path
                            // need to now be invalidated so that they refetch the current data.
                            Log.d(
                                TAG,
                                "FileSystemDataSource: Change detected for $path, pushing invalidation.",
                            )
                            // Push invalidation to all active UI components looking at this
                            // directory
                            activeFactories[path]?.forEach { it.invalidate() }
                        }
                    }
            }

            // Attach the lifecycle observer to the UI's scope, to ensure that the underlying
            // observer
            // is unsubscribed from when the coroutine is closed.
            observeScope.coroutineContext.job.invokeOnCompletion {
                Log.d(TAG, "FileSystemDataSource: UI scope cleared. Cleaning up watcher for $path")
                listeners.remove(factory)

                // If no UI components are looking at this directory anymore, tear down the watcher
                // I.e. this is the last watcher currently being torn down.
                if (listeners.isEmpty()) {
                    activeFactories.remove(path)
                    activeJobs.remove(path)?.cancel()
                    Log.d(
                        TAG,
                        "FileSystemDataSource: No more observers for $path. Watcher cancelled.",
                    )
                }
            }

            return PagedQueryResult(pagingSourceFactory = factory)
        }
    }

    /**
     * A Paging 3 [PagingSource] that lists files in a local directory.
     *
     * This source uses [Files.newDirectoryStream] to lazily iterate over the directory contents.
     * This avoids the OutOfMemoryError that would occur with [JavaFile.listFiles] on directories
     * with a very large amount of items.
     */
    private inner class FileSystemPagingSource(private val dir: JavaFile) :
        PagingSource<Int, Item>() {

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
            val pageNumber = params.key ?: 0
            val loadSize = params.loadSize
            val startOffset = pageNumber * loadSize
            Log.d(
                TAG,
                "FileSystemPagingSource: load request for ${dir.absolutePath}, page=$pageNumber, size=$loadSize",
            )

            val pageFiles = mutableListOf<JavaFile>()
            var hasMore = false

            // TODO: This is a reasonable attempt at preventing OOM errors by streaming and only
            // loading in files that are expected to be in the current page. HOWEVER; there's no
            // ordering stability guarantee for these underlying filesystem, and so while this
            // approach seems to work it may in fact actually be a bit problematic, and this should
            // be improved to make it more robust / tolerant of unstable ordering in the filesystem
            // underneath this class.
            //
            // That being said, at least gigantic directories won't cause the application to crash,
            // though the loads will still be quite slow on large directories as this is O(N) over
            // the (loadSize * pageNumber), Since we have to advance the iterator to the correct
            // position linerally before generating results.
            try {
                Files.newDirectoryStream(dir.toPath()).use { stream ->
                    val iterator = stream.iterator()

                    // Skip items up to the current offset
                    var skipped = 0
                    while (iterator.hasNext() && skipped < startOffset) {
                        iterator.next()
                        skipped++
                    }

                    // Collect items for the current page
                    while (iterator.hasNext() && pageFiles.size < loadSize) {
                        pageFiles.add(iterator.next().toFile())
                    }

                    // Check if there are more items for the next page
                    hasMore = iterator.hasNext()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error listing files in ${dir.absolutePath}", e)
                return LoadResult.Error(e)
            }

            Log.d(TAG, "FileSystemPagingSource: returning page with ${pageFiles.size} items")
            val items = pageFiles.map { fileToItem(it) }

            return LoadResult.Page(
                data = items,
                prevKey = if (pageNumber > 0) pageNumber - 1 else null,
                nextKey = if (hasMore) pageNumber + 1 else null,
            )
        }

        override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
    }

    private inner class FileSystemParentQueryable(private val file: JavaFile) : ParentQueryable {
        override suspend fun parent(): Container? {
            val parentFile = file.parentFile
            return if (parentFile != null) {
                // Ensure roots are cached for this user
                val knownRoots = rootCache ?: getRoots()
                // If the parent is the root directory of a volume, treat it as a Root item.
                val parentRoot = knownRoots.find { it.id.internalId == parentFile.absolutePath }
                parentRoot ?: fileToItem(parentFile) as Container
            } else {
                // Fallback root for the very top of the filesystem.
                Root(
                    ItemId(sourceName, "/", userHandle.identifier),
                    "/",
                    0,
                    ItemCapabilities(),
                    0,
                    0,
                )
            }
        }
    }
}
