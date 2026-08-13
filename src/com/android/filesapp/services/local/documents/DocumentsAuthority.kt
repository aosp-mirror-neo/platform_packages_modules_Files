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
package com.android.filesapp.services.local.documents

import android.content.Context
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.UserHandle
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import com.android.filesapp.services.local.ChildrenQueryable
import com.android.filesapp.services.local.DataSource
import com.android.filesapp.services.local.PackedItem
import com.android.filesapp.services.local.PackedItemType
import com.android.filesapp.services.local.PagedQueryManager
import com.android.filesapp.services.local.SearchQueryable
import com.android.filesapp.services.local.SharedFlowMap
import com.android.filesapp.services.local.capabilityBitField
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.ExifData
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.ChildCreatable
import com.android.filesapp.shared.capability.ExifMetadataRetrievable
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ItemPath
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.shared.capability.ParentQueryable
import com.android.filesapp.shared.capability.PathQueryable
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.shared.capability.UriResolvable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.asResultFlow
import com.android.filesapp.shared.toExifData
import java.io.FileNotFoundException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Provides access to user's content exposed by apps via the DocumentsProvider API.
 * - Discovers and monitors the list of packages exposing DocumentsProvider authorities.
 * - Discovers and monitors the set of roots for each authority.
 * - Implements content operations to browse and search documents exposed by these authorities, and
 *   observe changes to them.
 *
 * @param userContext context specific to the user specified by [userHandle].
 * @param userHandle The user this data source is owned by.
 * @param serviceScope A coroutine scope tied to the lifecycle of the service owning this data
 *   source, used for long-running observation jobs.
 * @param backgroundDispatcher a dispatcher to run any I/O calls. In this cause it's
 *   DocumentsProvider-related Binder calls.
 * @see [android.provider.DocumentsProvider]
 */
class DocumentsAuthority(
    private val userContext: Context,
    override val userHandle: UserHandle,
    override val sourceName: DataSourceName,
    private val authority: AuthorityId,
    private val serviceScope: CoroutineScope,
    private val backgroundDispatcher: CoroutineDispatcher,
    private val pagedQueryManager: PagedQueryManager,
) : DataSource {
    companion object {
        const val TAG = "DocumentsAuthority"

        fun createSourceName(authority: AuthorityId) =
            DataSourceName("com.android.filesapp.documentsprovider:${authority.authorityName}")

        private val OBSERVER_TIMEOUT = 5.seconds
        private const val MAX_ROOTS_PER_AUTHORITY = 10
        private val RESOLVE_ITEM_TIMEOUT = 5.seconds
    }

    private val iconConstantStateDeferred: Deferred<Drawable.ConstantState> =
        serviceScope.async(backgroundDispatcher, start = CoroutineStart.LAZY) {
            userContext.packageManager.getApplicationIcon(authority.packageName).constantState
                ?: throw IllegalStateException("Icon has no constant state")
        }

    override fun observeRoots(): Flow<List<PackedItem>> {
        return observeRootsInternal().map { response ->
            when (response) {
                is LoadingResponse.Success -> response.data.map { it.toPackedItem() }.toList()
                else -> emptyList()
            }
        }
    }

    override fun resolveItem(itemId: ItemId): FlowResult<PackedItem> = flow {
        emit(LoadingResponse.Loading(null))
        val id =
            itemId.toInternalId().getOrElse {
                emit(LoadingResponse.Error(it))
                return@flow
            }
        when (id) {
            is EntryId.Root -> {
                emitAll(
                    observeRootsInternal().map { response ->
                        when (response) {
                            is LoadingResponse.Loading -> LoadingResponse.Loading(null)
                            is LoadingResponse.Success -> {
                                response.data
                                    .find { it.rootId == id }
                                    ?.let { LoadingResponse.Success(it.toPackedItem()) }
                                    ?: LoadingResponse.Error(
                                        FileNotFoundException("root not found: $id")
                                    )
                            }
                            is LoadingResponse.Error -> LoadingResponse.Error(response.error)
                        }
                    }
                )
            }
            is EntryId.Document -> {
                emitAll(
                    observeDocumentsInternal(DocumentsQuery.Document(authority.authorityName, id))
                        .map {
                            when (it) {
                                is LoadingResponse.Loading -> LoadingResponse.Loading(null)
                                is LoadingResponse.Success -> {
                                    val docs = it.data
                                    docs.firstOrNull()?.let { doc ->
                                        LoadingResponse.Success(doc.toPackedItem())
                                    }
                                        ?: LoadingResponse.Error(
                                            FileNotFoundException("not found: $itemId")
                                        )
                                }
                                is LoadingResponse.Error -> LoadingResponse.Error(it.error)
                            }
                        }
                )
            }
        }
    }

    override fun children(parentItemId: ItemId): FlowResult<List<PackedItem>> = flow {
        val id =
            parentItemId
                .toInternalId()
                .fold(
                    onSuccess = { it },
                    onFailure = {
                        emit(LoadingResponse.Error(it))
                        return@flow
                    },
                )

        val children: suspend (EntryId.Document) -> FlowResult<List<PackedItem>> =
            { docId: EntryId.Document ->
                val dq = DocumentsQuery.Children(authority.authorityName, docId.value)
                observeDocumentsInternal(dq).map { response ->
                    response.map { docs -> docs.map { it.toPackedItem() } }
                }
            }

        when (id) {
            is EntryId.Root -> {
                // root ID -> root doc ID
                val root =
                    (observeRootsInternal().first { it is LoadingResponse.Success }
                            as LoadingResponse.Success)
                        .data
                        .first { it.rootId == id }
                emitAll(children(root.documentId))
            }
            is EntryId.Document -> {
                emitAll(children(id))
            }
        }
    }

    override fun search(parentItemId: ItemId, searchTerm: String): FlowResult<List<PackedItem>> =
        flow {
            val id =
                parentItemId.toInternalId().getOrElse {
                    emit(LoadingResponse.Error(it))
                    return@flow
                }

            val query =
                when (id) {
                    is EntryId.Root -> {
                        DocumentsQuery.Search(authority.authorityName, id.value, searchTerm)
                    }
                    is EntryId.Document -> {
                        DocumentsQuery.SubtreeSearch(authority.authorityName, id.value, searchTerm)
                    }
                }

            emitAll(
                observeDocumentsInternal(query).map { response ->
                    response.map { docs -> docs.map { it.toPackedItem() } }
                }
            )
        }

    override fun recents(rootItemId: ItemId): FlowResult<List<PackedItem>> {
        // TODO(b/535759198)
        return flowOf(LoadingResponse.Success(emptyList()))
    }

    override fun hydrate(item: PackedItem): Item {
        val id = item.itemId.toInternalId().getOrThrow()
        val resolvable = UriResolvable { id.toUri() }
        val childCreatable =
            if ((item.itemCapabilities and Capability.CHILD_CREATABLE.mask) != 0L) {
                DocumentsChildCreatable(id.toUri())
            } else {
                null
            }
        val exifRetrievable =
            if ((item.itemCapabilities and Capability.EXIF_METADATA_RETRIEVABLE.mask) != 0L) {
                DocumentsExifMetadataRetrievable(id.toUri())
            } else {
                null
            }
        val searchable =
            if ((item.itemCapabilities and Capability.SEARCHABLE.mask) != 0L) {
                SearchQueryable(pagedQueryManager, this, item.itemId)
            } else {
                null
            }
        val pathQueryable =
            if ((item.itemCapabilities and Capability.PATH_QUERYABLE.mask) != 0L) {
                DocumentsPathQueryable(id)
            } else {
                null
            }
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
                            searchable = searchable,
                            pathQueryable = pathQueryable,
                        ),
                    totalBytes = item.totalBytes,
                    availableBytes = item.availableBytes,
                    isLocalOnly = item.isLocalOnly,
                    category = item.category,
                )
            }
            is PackedItemType.Directory -> {
                val dirId = id as EntryId.Document
                Directory(
                    id = id.toItemId(),
                    displayName = item.displayName,
                    lastModifiedMs = item.lastModifiedMs,
                    capabilities =
                        ItemCapabilities.with(
                            parentQueryable = DocumentsParentQueryable(dirId),
                            sourceAttributable = sourceIconHandler,
                            uriResolvable = resolvable,
                            childCreatable = childCreatable,
                            queryable = ChildrenQueryable(pagedQueryManager, this, item.itemId),
                            searchable = searchable,
                            pathQueryable = pathQueryable,
                        ),
                )
            }
            is PackedItemType.File -> {
                val fileId = id as EntryId.Document
                val openable = Openable {
                    withContext(backgroundDispatcher) {
                        runCatching {
                            val uri = id.toUri()
                            userContext.contentResolver.openFileDescriptor(uri, "r")
                                ?: throw FileNotFoundException(
                                    "openFileDescriptor returned null for $uri"
                                )
                        }
                    }
                }
                File(
                    id = id.toItemId(),
                    displayName = item.displayName,
                    lastModifiedMs = item.lastModifiedMs,
                    capabilities =
                        ItemCapabilities.with(
                            parentQueryable = DocumentsParentQueryable(fileId),
                            openable = openable,
                            sourceAttributable = sourceIconHandler,
                            uriResolvable = resolvable,
                            exifMetadataRetrievable = exifRetrievable,
                            pathQueryable = pathQueryable,
                        ),
                    mimeType = MimeType.File(item.mimeType),
                    // TODO(b/505174337): File.size should be nullable.
                    size = item.size ?: 0,
                )
            }
        }
    }

    /**
     * Observes the roots for the authority.
     *
     * Load the initial set f roots, then observe the roots URI for changes and emit a new set or
     * roots any time a change is signalled.
     */
    private fun observeRootsInternal(): FlowResult<List<DocumentsRoot>> =
        loadRootsForAuthority(
            userContext,
            backgroundDispatcher,
            authority.authorityName,
            MAX_ROOTS_PER_AUTHORITY,
        )

    /** A cache of hot flows observing query results. */
    private val documentQueries =
        SharedFlowMap<DocumentsQuery, LoadingResponse<out List<Document>>>(
            serviceScope,
            OBSERVER_TIMEOUT,
        )

    private fun observeDocumentsInternal(
        query: DocumentsQuery
    ): Flow<LoadingResponse<out List<Document>>> {
        return documentQueries.getOrCreateStateFlow(
            query,
            /*initialValue=*/ LoadingResponse.Loading(null),
        ) {
            loadDocuments(userContext, backgroundDispatcher, query)
        }
    }

    private inner class DocumentsParentQueryable(private val documentId: EntryId.Document) :
        ParentQueryable {
        override suspend fun parent(): Container? {
            val path =
                try {
                    withContext(backgroundDispatcher) {
                        DocumentsContract.findDocumentPath(
                            userContext.contentResolver,
                            // Tree URI can be of two forms:
                            // 1) /tree/[parent doc ID]
                            // 2) /tree/[parent doc ID]/document/[child doc ID]
                            // findDocumentPath expects format (2) from regular apps. An app holding
                            // MANAGE_DOCUMENTS permission is allowed to pass a plain document URI
                            // (/document/[doc ID]) and find the path from the root.
                            documentId.toUri(),
                        )
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "findDocumentPath failed", e)
                    return null
                }
            if (path == null || path.path.size < 2) {
                return null
            }
            val parentDocumentId = EntryId.Document(path.path.dropLast(1).last())
            // Check against the first non-empty set of roots to see if we reached a root document.
            val documentRoots =
                observeRootsInternal().asResultFlow().first().getOrNull() ?: return null
            val root =
                documentRoots
                    .firstOrNull { it.documentId == parentDocumentId }
                    ?.let { hydrate(it.toPackedItem()) }
            val item: Item? = root ?: resolveAndHydrate(parentDocumentId.toItemId()).getOrNull()
            return item as? Container
        }
    }

    /**
     * Helper method to construct a [ChildCreatable] capability for an item.
     *
     * @param parentUri The [Uri] of the parent item that supports creation.
     */
    private inner class DocumentsChildCreatable(private val parentUri: Uri) : ChildCreatable {
        override suspend fun create(displayName: String, mimeType: MimeType): Result<Item> {
            return runCatching {
                val newUri =
                    withContext(backgroundDispatcher) {
                        // DocumentsContract.createDocument returns a nullable Uri? instead of
                        // throwing if the underlying provider fails to create the document.
                        requireNotNull(
                            DocumentsContract.createDocument(
                                userContext.contentResolver,
                                parentUri,
                                mimeType.value ?: "application/octet-stream",
                                displayName,
                            )
                        ) {
                            "Provider failed to create document, returned null"
                        }
                    }

                val newItemId = ItemId(sourceName, newUri.toString(), userHandle.identifier)
                resolveAndHydrate(newItemId).getOrThrow()
            }
        }
    }

    private inner class DocumentsExifMetadataRetrievable(private val uri: Uri) :
        ExifMetadataRetrievable {
        override suspend fun getExif(): Result<ExifData> {
            return withContext(backgroundDispatcher) {
                runCatching {
                    DocumentsContract.getDocumentMetadata(userContext.contentResolver, uri)
                        ?.getBundle(DocumentsContract.METADATA_EXIF)
                        ?.toExifData() ?: throw FileNotFoundException("No EXIF metadata for $uri")
                }
            }
        }
    }

    /**
     * [resolveItem] wrapper to call from capability handlers. All capability handlers for an item
     * are constructed during [hydrate], which is injected with capability overrides that handle
     * caching. Any capabilities that emit items from another item need to attach the same overrides
     * to these items. Also used as a helper in some tests.
     *
     * @see [hydrate]
     */
    suspend fun resolveAndHydrate(itemId: ItemId): Result<Item> {
        // We use withTimeout to prevent hanging if the provider fails to resolve. If 5s
        // elapses without a terminal state, withTimeout throws a TimeoutCancellationException,
        // which runCatching translates into a Result.failure.
        return withTimeout(RESOLVE_ITEM_TIMEOUT) {
            resolveItem(itemId).asResultFlow().first().map { hydrate(it) }
        }
    }

    /** A shared source icon handler for all items in this authority. */
    private val sourceIconHandler = SourceAttributable {
        runCatching { iconConstantStateDeferred.await() }
    }

    private inner class DocumentsPathQueryable(private val entryId: EntryId) : PathQueryable {
        override suspend fun path(): Result<ItemPath> = runCatching {
            val roots = observeRootsInternal().asResultFlow().first().getOrThrow()
            when (entryId) {
                is EntryId.Root -> {
                    val root =
                        roots.firstOrNull { it.rootId == entryId }
                            ?: throw FileNotFoundException("root not found: $entryId")
                    val rootItem = hydrate(root.toPackedItem()) as Root
                    ItemPath(root = rootItem, dirs = emptyList(), self = rootItem)
                }

                is EntryId.Document -> {
                    val path =
                        withContext(backgroundDispatcher) {
                            DocumentsContract.findDocumentPath(
                                userContext.contentResolver,
                                // Tree URI can be of two forms:
                                // 1) /tree/[parent doc ID]
                                // 2) /tree/[parent doc ID]/document/[child doc ID]
                                // findDocumentPath expects format (2) from regular apps.An app
                                // holding MANAGE_DOCUMENTS permission is allowed to pass a
                                // plain document URI (/document/[doc ID]) and find the path
                                // from the root.
                                entryId.toUri(),
                            )
                        } ?: throw IllegalStateException("path not found for ${entryId.toUri()}")
                    // size of 1 means only root, which should have been handled by the root case.
                    if (path.path.size < 2) {
                        throw IllegalStateException("expected path.size>=2 for ${entryId.toUri()}")
                    }
                    val root =
                        roots.firstOrNull {
                            (it.rootId.value == path.rootId) &&
                                (path.path.first() == it.documentId.value)
                        } ?: throw FileNotFoundException("root not found for $entryId")
                    val rootItem = hydrate(root.toPackedItem()) as Root
                    val dirs =
                        path.path.drop(1).dropLast(1).map { dirDocId ->
                            val dirItemId = EntryId.Document(dirDocId).toItemId()
                            resolveAndHydrate(dirItemId).getOrThrow() as? Directory
                                ?: throw IllegalStateException(
                                    "expected intermediate items to be directories"
                                )
                        }
                    val selfItem = resolveAndHydrate(entryId.toItemId()).getOrThrow()
                    ItemPath(root = rootItem, dirs = dirs, self = selfItem)
                }
            }
        }
    }

    private fun DocumentsRoot.toPackedItem(): PackedItem {
        val category =
            matchDocumentsRootCategory(
                authority = authority,
                rootId = rootId.value,
                isLocalOnly = flags.isLocalOnly,
            )
        return PackedItem(
            type = PackedItemType.Root,
            itemId = rootId.toItemId(),
            displayName = displayName,
            size = null,
            lastModifiedMs = null,
            mimeType = null,
            totalBytes = capacityBytes,
            availableBytes = availableBytes,
            itemCapabilities =
                capabilityBitField(
                    Capability.CHILD_CREATABLE to flags.supportsCreate,
                    Capability.SEARCHABLE to flags.supportsSearch,
                    Capability.PATH_QUERYABLE to true,
                ),
            isLocalOnly = flags.isLocalOnly,
            category = category,
        )
    }

    private fun Document.toPackedItem(): PackedItem {
        return PackedItem(
            type = if (mimeType is MimeType.Dir) PackedItemType.Directory else PackedItemType.File,
            itemId = id.toItemId(),
            displayName = displayName,
            size = size,
            lastModifiedMs = lastModifiedMs,
            mimeType = mimeType.value,
            totalBytes = null,
            availableBytes = null,
            itemCapabilities =
                capabilityBitField(
                    Capability.CHILD_CREATABLE to flags.dirSupportsCreate,
                    Capability.EXIF_METADATA_RETRIEVABLE to flags.hasMetadata,
                    Capability.SEARCHABLE to
                        (mimeType is MimeType.Dir && flags.supportsSubtreeSearch),
                    Capability.PATH_QUERYABLE to true,
                ),
        )
    }

    /**
     * [DocumentsContract.isDocumentUri] without a binder call so it's safe to call from the UI
     * thread.
     */
    private fun isDocumentUri(uri: Uri) =
        uri.pathSegments.let { it.size == 2 && it[0] == "document" }

    /**
     * [DocumentsContract.isRootUri] without a binder call so it's safe to call from the UI thread.
     */
    private fun isRootUri(uri: Uri) = uri.pathSegments.let { it.size == 2 && it[0] == "root" }

    private fun ItemId.toInternalId(): Result<EntryId> {
        val expectedSource = this@DocumentsAuthority.sourceName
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
        val uri = internalId.toUri()
        val expectedAuthority = authority.authorityName
        if (uri.authority == null || uri.authority != expectedAuthority) {
            return Result.failure(
                IllegalArgumentException(
                    "authority mismatch, want=$expectedAuthority, itemId=$this"
                )
            )
        }
        return when {
            isRootUri(uri) -> {
                Result.success(EntryId.Root(DocumentsContract.getRootId(uri)))
            }
            isDocumentUri(uri) -> {
                Result.success(EntryId.Document(DocumentsContract.getDocumentId(uri)))
            }
            else ->
                Result.failure(
                    IllegalArgumentException("resolveItem: unknown URI type, itemId=$this")
                )
        }
    }

    private fun EntryId.toUri(): Uri {
        return when (this) {
            is EntryId.Root -> DocumentsContract.buildRootUri(authority.authorityName, value)
            is EntryId.Document ->
                DocumentsContract.buildDocumentUri(authority.authorityName, value)
        }
    }

    private fun EntryId.toItemId(): ItemId {
        return ItemId(
            source = sourceName,
            internalId = toUri().toString(),
            userId = userHandle.identifier,
        )
    }
}
