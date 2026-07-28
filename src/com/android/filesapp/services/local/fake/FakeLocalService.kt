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

package com.android.filesapp.services.local.fake

import android.graphics.Color
import android.os.UserHandle
import androidx.core.graphics.drawable.toDrawable
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Queryable
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.OperationId
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * A fake implementation of [LocalService] for testing and local development.
 *
 * This implementation simulates disk and network latency by emitting [LoadingResponse.Loading]
 * before fulfilling requests.
 */
class FakeLocalService(
    private val fileSystem: InMemoryFileSystem,
    private val docsProvider: InMemoryDocumentsProvider,
    private val simulatedLatencyMs: Long = 500L,
    private val searchParent: Container =
        Root(
            id = ItemId(DataSourceName("fake"), "search", 0),
            displayName = "Search",
            totalBytes = 0,
            availableBytes = 0,
        ),
    private val recentsParent: Container =
        Root(
            id = ItemId(DataSourceName("fake"), "recents", 0),
            displayName = "Recents",
            totalBytes = 0,
            availableBytes = 0,
        ),
) : LocalService {

    private val fakeSourceIcon = SourceAttributable {
        Result.success(requireNotNull(Color.GRAY.toDrawable().constantState))
    }

    override fun observeRoots(userHandle: UserHandle): FlowResult<List<Root>> = flow {
        emit(LoadingResponse.Loading())
        delay(simulatedLatencyMs)
        val fsRoots = mapToRoots(userHandle, fileSystem.getRoots(), fileSystem.sourceName)
        val docRoots = mapToRoots(userHandle, docsProvider.getRoots(), docsProvider.sourceName)
        val allRoots = fsRoots + docRoots
        emit(LoadingResponse.Success(allRoots))
    }

    override suspend fun query(
        userHandle: UserHandle,
        query: Query,
        pagingConfig: PagingConfig,
    ): PagedQueryResult {
        delay(simulatedLatencyMs)
        return when (query) {
            is Query.Search -> {
                val results =
                    withContext(Dispatchers.IO) {
                        (searchConfigs(
                                fileSystem.getRoots(),
                                fileSystem.sourceName,
                                userHandle,
                                query.searchTerm,
                            ) +
                                searchConfigs(
                                    docsProvider.getRoots(),
                                    docsProvider.sourceName,
                                    userHandle,
                                    query.searchTerm,
                                ))
                            .toList()
                    }
                PagedQueryResult(
                    Pager(
                            config = pagingConfig,
                            pagingSourceFactory = { ItemListPagingSource(results) },
                        )
                        .flow
                )
            }
            is Query.Recents -> {
                PagedQueryResult(
                    Pager(
                            config = pagingConfig,
                            pagingSourceFactory = {
                                SizedPagingSource(
                                    userHandle,
                                    DataSourceName("recents"),
                                    recentsParent,
                                    0,
                                )
                            },
                        )
                        .flow
                )
            }
        }
    }

    override suspend fun enqueueDelete(deletables: List<Deletable>): Result<OperationId> {
        // Simple mock implementation: just ignore the call for the fake backend.
        delay(simulatedLatencyMs)
        return Result.success(OperationId("fake-id"))
    }

    override fun resolve(userHandle: UserHandle, target: ResolveTarget): FlowResult<Item> = flow {
        emit(LoadingResponse.Loading())
        delay(simulatedLatencyMs)
        when (target) {
            is ResolveTarget.Uri -> {
                // Stub: resolveUri returns an error for now
                emit(
                    LoadingResponse.Error(
                        UnsupportedOperationException("resolveUri not implemented in fake")
                    )
                )
            }
            is ResolveTarget.ItemId -> {
                val id = target.itemId
                val pathParts = id.internalId.trim('/').split('/')
                var currentConfigs =
                    when (id.source) {
                        fileSystem.sourceName -> fileSystem.getRoots()
                        docsProvider.sourceName -> docsProvider.getRoots()
                        else -> emptyList()
                    }

                val targetItem: Item? =
                    withContext(Dispatchers.IO) {
                        var currentParent: Container? = null
                        var innerConfigs = currentConfigs
                        var foundItem: Item? = null

                        for ((index, part) in pathParts.withIndex()) {
                            val match = innerConfigs.find { it.name == part } ?: break
                            val currentId =
                                ItemId(
                                    id.source,
                                    pathParts.take(index + 1).joinToString("/"),
                                    userHandle.identifier,
                                )

                            val item =
                                createFakeItem(
                                    match,
                                    currentId,
                                    userHandle,
                                    id.source,
                                    currentParent,
                                    forceRoot = index == 0,
                                )

                            if (index == pathParts.size - 1) {
                                foundItem = item
                                break
                            }

                            currentParent = item as? Container
                            innerConfigs =
                                when (match) {
                                    is StaticDirectoryConfig -> match.children
                                    is RootConfig -> match.children
                                    else -> emptyList()
                                }
                        }
                        foundItem
                    }

                if (targetItem != null) {
                    emit(LoadingResponse.Success(targetItem))
                } else {
                    emit(LoadingResponse.Error(IllegalArgumentException("Item not found: $target")))
                }
            }
        }
    }

    private fun mapToRoots(
        userHandle: UserHandle,
        configs: List<FakeNodeConfig>,
        sourceName: DataSourceName,
    ): List<Root> {
        return configs.map { config ->
            val rootId = ItemId(sourceName, config.name, userHandle.identifier)
            createFakeItem(config, rootId, userHandle, sourceName, null, forceRoot = true) as Root
        }
    }

    private fun searchConfigs(
        configs: List<FakeNodeConfig>,
        sourceName: DataSourceName,
        userHandle: UserHandle,
        searchTerm: String,
        parentPath: String = "",
        parentContainer: Container? = searchParent,
    ): Sequence<Item> = sequence {
        for (config in configs) {
            val isMatch = config.name.contains(searchTerm, ignoreCase = true)
            val currentPath =
                if (parentPath.isEmpty()) config.name else "$parentPath/${config.name}"
            val currentId = ItemId(sourceName, currentPath, userHandle.identifier)

            val item = createFakeItem(config, currentId, userHandle, sourceName, parentContainer)

            if (isMatch && config !is RootConfig) yield(item)

            val children =
                when (config) {
                    is StaticDirectoryConfig -> config.children
                    is RootConfig -> config.children
                    else -> emptyList()
                }
            if (children.isNotEmpty()) {
                yieldAll(
                    searchConfigs(
                        children,
                        sourceName,
                        userHandle,
                        searchTerm,
                        currentPath,
                        item as Container,
                    )
                )
            }
        }
    }

    private fun createFakeQueryable(
        userHandle: UserHandle,
        config: FakeNodeConfig,
        sourceName: DataSourceName,
        parentContainer: Container,
    ): Queryable =
        object : Queryable {
            override suspend fun children(
                observeScope: CoroutineScope,
                sortState: SortState,
                pagingConfig: PagingConfig,
            ): PagedQueryResult {
                delay(simulatedLatencyMs)
                val pagingSourceFactory: () -> PagingSource<Int, Item> = {
                    when (config) {
                        is EndlessDirectoryConfig ->
                            EndlessPagingSource(userHandle, sourceName, parentContainer)
                        is SizedDirectoryConfig ->
                            SizedPagingSource(userHandle, sourceName, parentContainer, config.size)
                        is StaticDirectoryConfig ->
                            StaticPagingSource(
                                userHandle,
                                sourceName,
                                parentContainer,
                                config.children,
                            ) { childConfig, childId ->
                                createFakeQueryable(
                                    userHandle,
                                    childConfig,
                                    sourceName,
                                    Directory(
                                        id = childId,
                                        displayName = childConfig.name,
                                        lastModifiedMs = childConfig.lastModifiedMs,
                                        capabilities =
                                            ItemCapabilities.with(
                                                parentQueryable = { parentContainer },
                                                sourceAttributable = fakeSourceIcon,
                                            ),
                                    ),
                                )
                            }
                        is RootConfig ->
                            StaticPagingSource(
                                userHandle,
                                sourceName,
                                parentContainer,
                                config.children,
                            ) { childConfig, childId ->
                                createFakeQueryable(
                                    userHandle,
                                    childConfig,
                                    sourceName,
                                    Directory(
                                        id = childId,
                                        displayName = childConfig.name,
                                        lastModifiedMs = childConfig.lastModifiedMs,
                                        capabilities =
                                            ItemCapabilities.with(
                                                parentQueryable = { parentContainer },
                                                sourceAttributable = fakeSourceIcon,
                                            ),
                                    ),
                                )
                            }
                        is ErrorDirectoryConfig -> ErrorPagingSource(config.error)
                        is FakeFileConfig ->
                            throw IllegalStateException("Files cannot be queried for children")
                    }
                }

                return PagedQueryResult(
                    Pager(config = pagingConfig, pagingSourceFactory = pagingSourceFactory).flow
                )
            }
        }

    private fun createRootQueryable(
        userHandle: UserHandle,
        config: FakeNodeConfig,
        sourceName: DataSourceName,
        provider: () -> Container,
    ): Queryable =
        object : Queryable {
            override suspend fun children(
                observeScope: CoroutineScope,
                sortState: SortState,
                pagingConfig: PagingConfig,
            ): PagedQueryResult {
                return createFakeQueryable(userHandle, config, sourceName, provider())
                    .children(observeScope, sortState, pagingConfig)
            }
        }

    private fun createFakeItem(
        config: FakeNodeConfig,
        itemId: ItemId,
        userHandle: UserHandle,
        sourceName: DataSourceName,
        parentContainer: Container?,
        forceRoot: Boolean = false,
    ): Item {
        if (forceRoot || config is RootConfig) {
            var rootRef: Root? = null
            val rootConfig = config as? RootConfig
            return Root(
                    id = itemId,
                    displayName = config.name,
                    totalBytes = rootConfig?.totalBytes ?: 1024L * 1024L * 1024L,
                    availableBytes = rootConfig?.availableBytes ?: 512L * 1024L * 1024L,
                    capabilities =
                        ItemCapabilities.with(
                            queryable =
                                createRootQueryable(userHandle, config, sourceName) { rootRef!! },
                            sourceAttributable = fakeSourceIcon,
                        ),
                )
                .also { rootRef = it }
        }
        return when (config) {
            is FakeFileConfig -> {
                File(
                    id = itemId,
                    displayName = config.name,
                    lastModifiedMs = config.lastModifiedMs,
                    mimeType = config.mimeType,
                    size = config.bytes,
                    capabilities =
                        ItemCapabilities.with(
                            parentQueryable = { parentContainer },
                            sourceAttributable = fakeSourceIcon,
                        ),
                )
            }
            else -> {
                var directoryRef: Directory? = null
                Directory(
                        id = itemId,
                        displayName = config.name,
                        lastModifiedMs = config.lastModifiedMs,
                        capabilities =
                            ItemCapabilities.with(
                                parentQueryable = { parentContainer },
                                queryable =
                                    createRootQueryable(userHandle, config, sourceName) {
                                        directoryRef!!
                                    },
                                sourceAttributable = fakeSourceIcon,
                            ),
                    )
                    .also { directoryRef = it }
            }
        }
    }
}
