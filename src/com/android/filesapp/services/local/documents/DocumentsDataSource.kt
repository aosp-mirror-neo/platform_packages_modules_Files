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
import android.os.UserHandle
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.android.filesapp.services.local.data.DataSource
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Queryable
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Provides access to user's content exposed by apps via the DocumentsProvider API.
 * - Discovers and monitors the list of packages exposing DocumentsProvider authorities.
 * - Discovers and monitors the set of roots for each authority.
 * - Implements content operations to browse and search documents exposed by these authorities, and
 *   observe changes to them.
 *
 * @param userContext context specific to the user specified by [userHandle].
 * @param userHandle The user this data source is owned by.
 * @param packageMonitor Service for observing changes to packages to detect changes to
 *   DocumentsProvider authorities.
 * @param serviceScope A coroutine scope tied to the lifecycle of the service owning this data
 *   source, used for long-running observation jobs.
 * @param backgroundDispatcher a dispatcher to run any I/O calls. In this cause it's
 *   DocumentsProvider-related Binder calls.
 * @see [android.provider.DocumentsProvider]
 */
class DocumentsDataSource(
    private val userContext: Context,
    override val userHandle: UserHandle,
    private val packageMonitor: PackageMonitor,
    private val serviceScope: CoroutineScope,
    private val backgroundDispatcher: CoroutineDispatcher,
) : DataSource {
    override val sourceName = SOURCE_NAME

    companion object {
        const val TAG = "DocumentsDataSource"
        /** The unique identifier of this backend in [ItemId]s. */
        const val SOURCE_NAME = "com.android.filesapp.documentsprovider"
        private const val OBSERVER_TIMEOUT = 5000L
        private const val MAX_ROOTS_PER_AUTHORITY = 10
    }

    override fun observeRoots(): Flow<List<Root>> {
        return rootsFlow.map { roots -> roots.map { it.toItem() } }
    }

    override fun resolveItem(itemId: ItemId): FlowResult<Item> = flow {
        emit(LoadingResponse.Loading(null))
        // TODO(b/513057020): Remove redundant source and user ID checks.
        if (itemId.source != SOURCE_NAME) {
            emit(
                LoadingResponse.Error(
                    IllegalArgumentException(
                        "resolveItem: not a DocumentsProvider item, itemId=$itemId"
                    )
                )
            )
            return@flow
        }
        if (itemId.userId != userHandle.identifier) {
            emit(
                LoadingResponse.Error(
                    IllegalArgumentException(
                        "resolveItem: userId mismatch, itemId=$itemId, userHandle=$userHandle"
                    )
                )
            )
            return@flow
        }
        val uri = itemId.internalId.toUri()
        val authority = uri.authority
        if (authority == null) {
            emit(
                LoadingResponse.Error(
                    IllegalArgumentException("resolveItem: unknown authority, itemId=$itemId")
                )
            )
            return@flow
        }
        when {
            DocumentsContract.isRootUri(userContext, uri) -> {
                val id = DocumentsContract.getRootId(uri)!!
                emitAll(
                    rootsFlow.map { roots ->
                        roots
                            .find { root -> root.authority == authority && root.rootId == id }
                            ?.let { root -> LoadingResponse.Success(root.toItem()) }
                            ?: LoadingResponse.Error(FileNotFoundException("not found: $itemId"))
                    }
                )
            }
            DocumentsContract.isDocumentUri(userContext, uri) -> {
                val id = DocumentsContract.getDocumentId(uri)
                emitAll(
                    observeDocumentsInternal(DocumentsQuery.Document(authority, id)).map {
                        when (it) {
                            is LoadingResponse.Loading -> LoadingResponse.Loading(null)
                            is LoadingResponse.Success -> {
                                val docs = it.data
                                docs.firstOrNull()?.let { doc ->
                                    LoadingResponse.Success(doc.toItem())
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
            else -> {
                emit(
                    LoadingResponse.Error(
                        IllegalArgumentException("resolveItem: unknown URI type, itemId=$itemId")
                    )
                )
                return@flow
            }
        }
    }

    /** A data-source-scoped singleton flow that observes all DocumentsProvider roots for a user. */
    private val rootsFlow =
        observeRootsInternal()
            .stateIn(
                scope = serviceScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = OBSERVER_TIMEOUT),
                initialValue = emptyList(),
            )

    /** Aggregates roots from all authorities for a single user. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeRootsInternal(): Flow<List<DocumentsRoot>> {
        var currentAuthoritySet = AuthoritySet()
        var currentRoots = mutableMapOf<AuthorityId, StateFlow<List<DocumentsRoot>>>()
        // Observes the current set of the user's authorities and in response to changes, either
        // starts, stops, or restarts observation of changed authorities' roots.
        return packageMonitor.observeDocumentsProviderAuthorities(userHandle).flatMapLatest {
            newAuthoritySet ->
            val authorityDiff = newAuthoritySet.diff(currentAuthoritySet)
            currentAuthoritySet = newAuthoritySet

            // 1) For each newly discovered authority, start observing its roots.
            // 2) For each updated authority, reload and restart observation. Flows for unchanged
            //    roots are untouched so we don't waste resources reloading everything in response
            //    to changes in a single authority.
            // 3) For each removed authority, remove the flow from the map.
            val newRoots = currentRoots.toMutableMap()
            for (authority in authorityDiff.added + authorityDiff.changed) {
                // If updating and existing authority, keep previous roots, so there is no
                // unnecessary removal/re-adding of roots.
                val roots = newRoots[authority]?.value ?: emptyList()
                newRoots[authority] =
                    observeRootsForAuthority(authority.authorityName)
                        .map { response ->
                            when (response) {
                                is LoadingResponse.Success -> response.data
                                is LoadingResponse.Error -> {
                                    // On a single-authority error we just hide it from the list.
                                    val e = response.error
                                    Log.e(
                                        TAG,
                                        "error loading roots for ${authority.authorityName}: $e",
                                    )
                                    emptyList()
                                }
                                // Keep existing roots while reloading.
                                else -> roots
                            }
                        }
                        .stateIn(
                            scope = serviceScope,
                            started =
                                SharingStarted.WhileSubscribed(
                                    stopTimeoutMillis = OBSERVER_TIMEOUT
                                ),
                            // Keep existing roots while reloading.
                            initialValue = roots,
                        )
                // TODO(b/505174337): Fix coroutine leak.
            }
            for (authority in authorityDiff.removed) {
                newRoots.remove(authority)
            }
            currentRoots = newRoots
            // Re-combine the latest roots list for the subscriber.
            if (newRoots.isEmpty()) {
                flow { emit(emptyList()) }
            } else {
                combine(newRoots.values) { arr -> arr.flatMap { it } }
            }
        }
    }

    /**
     * Observes the roots for a given [authority].
     *
     * Load the initial set f roots, then observe the roots URI for changes and emit a new set or
     * roots any time a change is signalled.
     */
    private fun observeRootsForAuthority(authority: String): FlowResult<List<DocumentsRoot>> =
        flow {
            emit(LoadingResponse.Loading(null))
            emitAll(
                loadRootsForAuthority(
                    userContext,
                    backgroundDispatcher,
                    authority,
                    MAX_ROOTS_PER_AUTHORITY,
                )
            )
        }

    /** A cache of hot flows observing query results. */
    private var documentQueries =
        ConcurrentHashMap<DocumentsQuery, Flow<LoadingResponse<out List<Document>>>>()

    private fun observeDocumentsInternal(
        query: DocumentsQuery
    ): Flow<LoadingResponse<out List<Document>>> {
        // TODO(b/505174337): Fix coroutine leak.
        return documentQueries.computeIfAbsent(query) {
            loadDocuments(userContext, backgroundDispatcher, query)
                .stateIn(
                    scope = serviceScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
                    initialValue = LoadingResponse.Loading(null),
                )
                .onCompletion { documentQueries.remove(query) }
        }
    }

    private fun DocumentsRoot.toItem(): Root {
        return Root(
            id =
                ItemId(
                    SOURCE_NAME,
                    DocumentsContract.buildRootUri(authority, rootId).toString(),
                    userHandle.identifier,
                ),
            displayName = displayName,
            lastModifiedMs = null,
            // TODO(b/505174337): Shared handlers.
            capabilities = ItemCapabilities(queryable = DocumentsQueryable(authority, documentId)),
            totalBytes = capacityBytes,
            availableBytes = availableBytes,
        )
    }

    private fun Document.toItem(): Item {
        val itemId =
            ItemId(
                source = SOURCE_NAME,
                internalId = DocumentsContract.buildDocumentUri(authority, id).toString(),
                userId = userHandle.identifier,
            )
        return if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
            Directory(
                id = itemId,
                displayName = displayName,
                lastModifiedMs = lastModifiedMs,
                // TODO(b/505174337): Shared handlers.
                capabilities = ItemCapabilities(queryable = DocumentsQueryable(authority, id)),
            )
        } else {
            File(
                id = itemId,
                displayName = displayName,
                lastModifiedMs = lastModifiedMs,
                capabilities = ItemCapabilities(),
                // TODO(b/513042936): Strong type for MIME type.
                mimeType = mimeType ?: "application/octet-stream",
                // TODO(b/505174337): File.size should be nullable.
                size = size ?: 0,
            )
        }
    }

    /**
     * Lists children of a given document.
     *
     * @param authority The documents authority to query.
     * @param parentDocumentId The ID of the document to query the children for.
     * @see [android.provider.DocumentsProvider.queryChildDocuments]
     */
    inner class DocumentsQueryable(val authority: String, val parentDocumentId: String) :
        Queryable {
        override suspend fun children(observeScope: CoroutineScope): PagedQueryResult {
            val query = DocumentsQuery.Children(authority, parentDocumentId)
            var currentValue: LoadingResponse<out List<Document>> = LoadingResponse.Loading(null)
            val factory = InvalidatingPagingSourceFactory {
                object : PagingSource<Int, Item>() {
                    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
                        val pageNumber = params.key ?: 0
                        val loadSize = params.loadSize
                        val startOffset = pageNumber * loadSize
                        val value = currentValue
                        val docs =
                            when (value) {
                                is LoadingResponse.Success -> value.data
                                is LoadingResponse.Error -> return LoadResult.Error(value.error)
                                is LoadingResponse.Loading -> emptyList()
                            }
                        val endOffset = minOf(startOffset + loadSize, docs.size)
                        val pagedDocs =
                            if (startOffset < docs.size) docs.subList(startOffset, endOffset)
                            else emptyList()

                        return LoadResult.Page(
                            data = pagedDocs.map { it.toItem() },
                            prevKey = if (pageNumber > 0) pageNumber - 1 else null,
                            nextKey = if (endOffset < docs.size) pageNumber + 1 else null,
                        )
                    }

                    // TODO(b/505174337): Implement refresh key.
                    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
                }
            }
            val docFlow = observeDocumentsInternal(query)
            // TODO(b/505174337): Coroutine leak.
            observeScope.launch {
                docFlow
                    .filter { it !is LoadingResponse.Loading }
                    .collect {
                        currentValue = it
                        factory.invalidate()
                    }
            }
            return PagedQueryResult(pagingSourceFactory = factory)
        }
    }
}
