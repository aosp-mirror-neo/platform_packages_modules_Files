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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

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
                PagedQueryResult(
                    Pager(
                            config = pagingConfig,
                            pagingSourceFactory = {
                                SizedPagingSource(
                                    userHandle,
                                    DataSourceName("search"),
                                    searchParent,
                                    0,
                                )
                            },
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

                var currentParent: Container? = null
                var targetItem: Item? = null

                for ((index, part) in pathParts.withIndex()) {
                    val match = currentConfigs.find { it.name == part } ?: break
                    val currentId =
                        ItemId(
                            id.source,
                            pathParts.take(index + 1).joinToString("/"),
                            userHandle.identifier,
                        )

                    val item =
                        if (index == 0) {
                            val rootConfig = match as? RootConfig
                            val totalBytes = rootConfig?.totalBytes ?: 1024L * 1024L * 1024L
                            val availableBytes = rootConfig?.availableBytes ?: 512L * 1024L * 1024L
                            lateinit var root: Root
                            root =
                                Root(
                                    id = currentId,
                                    displayName = match.name,
                                    totalBytes = totalBytes,
                                    availableBytes = availableBytes,
                                    capabilities =
                                        ItemCapabilities.with(
                                            queryable =
                                                object : Queryable {
                                                    override suspend fun children(
                                                        observeScope: CoroutineScope,
                                                        sortState: SortState,
                                                        pagingConfig: PagingConfig,
                                                    ): PagedQueryResult {
                                                        return createFakeQueryable(
                                                                userHandle,
                                                                match,
                                                                id.source,
                                                                root,
                                                            )
                                                            .children(
                                                                observeScope,
                                                                sortState,
                                                                pagingConfig,
                                                            )
                                                    }
                                                }
                                        ),
                                )
                            root
                        } else if (match is FakeFileConfig) {
                            File(
                                id = currentId,
                                displayName = match.name,
                                lastModifiedMs = match.lastModifiedMs,
                                mimeType = match.mimeType,
                                size = match.bytes,
                                capabilities =
                                    ItemCapabilities.with(
                                        parentQueryable = { currentParent },
                                        sourceAttributable = fakeSourceIcon,
                                    ),
                            )
                        } else {
                            lateinit var directory: Directory
                            directory =
                                Directory(
                                    id = currentId,
                                    displayName = match.name,
                                    lastModifiedMs = match.lastModifiedMs,
                                    capabilities =
                                        ItemCapabilities.with(
                                            parentQueryable = { currentParent },
                                            queryable =
                                                object : Queryable {
                                                    override suspend fun children(
                                                        observeScope: CoroutineScope,
                                                        sortState: SortState,
                                                        pagingConfig: PagingConfig,
                                                    ): PagedQueryResult {
                                                        return createFakeQueryable(
                                                                userHandle,
                                                                match,
                                                                id.source,
                                                                directory,
                                                            )
                                                            .children(
                                                                observeScope,
                                                                sortState,
                                                                pagingConfig,
                                                            )
                                                    }
                                                },
                                            sourceAttributable = fakeSourceIcon,
                                        ),
                                )
                            directory
                        }

                    if (index == pathParts.size - 1) {
                        targetItem = item
                        break
                    }

                    currentParent = item as? Container
                    currentConfigs =
                        when (match) {
                            is StaticDirectoryConfig -> match.children
                            is RootConfig -> match.children
                            else -> emptyList()
                        }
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
            val rootConfig = config as? RootConfig
            val totalBytes = rootConfig?.totalBytes ?: 1024L * 1024L * 1024L
            val availableBytes = rootConfig?.availableBytes ?: 512L * 1024L * 1024L

            lateinit var root: Root
            root =
                Root(
                    id = rootId,
                    displayName = config.name,
                    totalBytes = totalBytes,
                    availableBytes = availableBytes,
                    capabilities =
                        ItemCapabilities.with(
                            queryable =
                                object : Queryable {
                                    override suspend fun children(
                                        observeScope: CoroutineScope,
                                        sortState: SortState,
                                        pagingConfig: PagingConfig,
                                    ): PagedQueryResult {
                                        return createFakeQueryable(
                                                userHandle,
                                                config,
                                                sourceName,
                                                root,
                                            )
                                            .children(observeScope, sortState, pagingConfig)
                                    }
                                },
                            sourceAttributable = fakeSourceIcon,
                        ),
                )
            root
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
}
