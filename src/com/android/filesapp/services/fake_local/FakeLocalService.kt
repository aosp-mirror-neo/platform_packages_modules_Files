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

package com.android.filesapp.services.fake_local

import android.net.Uri
import androidx.paging.PagingSource
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Queryable
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadResult
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/**
 * A fake implementation of [LocalService] for testing and local development.
 *
 * This implementation simulates disk and network latency by emitting [LoadResult.Loading] before
 * fulfilling requests.
 */
class FakeLocalService(
    private val fileSystem: InMemoryFileSystem,
    private val docsProvider: InMemoryDocumentsProvider,
    private val simulatedLatencyMs: Long = 500L,
) : LocalService {

    override suspend fun query(query: Query): PagedQueryResult {
        delay(simulatedLatencyMs)
        return when (query) {
            is Query.Roots -> {
                val fsRoots = mapToRoots(fileSystem.getRoots(), fileSystem.sourceName)
                val docRoots = mapToRoots(docsProvider.getRoots(), docsProvider.sourceName)
                val allRoots = fsRoots + docRoots
                PagedQueryResult(
                    pagingSourceFactory = {
                        object : PagingSource<Int, Item>() {
                            override suspend fun load(params: LoadParams<Int>): PagingSource.LoadResult<Int, Item> {
                                return PagingSource.LoadResult.Page(allRoots, null, null)
                            }
                            override fun getRefreshKey(state: androidx.paging.PagingState<Int, Item>): Int? = null
                        }
                    },
                )
            }
            is Query.Search -> {
                PagedQueryResult(
                    pagingSourceFactory = { SizedPagingSource("search", placeholderRoot(), 0) },
                )
            }
            is Query.Recents -> {
                PagedQueryResult(
                    pagingSourceFactory = { SizedPagingSource("recents", placeholderRoot(), 0) },
                )
            }
        }
    }

    override fun resolveUri(uri: Uri): FlowResult<Item> = flow {
        emit(LoadResult.Loading())
        delay(simulatedLatencyMs)
        // Stub: resolveUri returns an error for now
        emit(LoadResult.Error(UnsupportedOperationException("resolveUri not implemented in fake")))
    }

    override fun item(id: ItemId): FlowResult<Item> = flow {
        emit(LoadResult.Loading())
        delay(simulatedLatencyMs)

        val config =
            when (id.source) {
                fileSystem.sourceName -> fileSystem.findConfig(id.internalId)
                docsProvider.sourceName -> docsProvider.findConfig(id.internalId)
                else -> null
            }

        if (config == null) {
            emit(LoadResult.Error(IllegalArgumentException("Item not found: $id")))
            return@flow
        }

        val item =
            when (config) {
                is FakeFileConfig ->
                    File(
                        id = id,
                        displayName = config.name,
                        parent = placeholderRoot(), // Simplified
                        lastModifiedMs = System.currentTimeMillis(),
                        mimeType = config.mimeType,
                        size = config.bytes,
                        capabilities = ItemCapabilities(),
                    )
                else ->
                    Directory(
                        id = id,
                        displayName = config.name,
                        parent = placeholderRoot(), // Simplified
                        lastModifiedMs = System.currentTimeMillis(),
                        capabilities =
                            ItemCapabilities(
                                queryable = createFakeQueryable(config, id.source, id, config.name)
                            ),
                    )
            }

        emit(LoadResult.Success(item))
    }

    private fun mapToRoots(configs: List<FakeNodeConfig>, sourceName: String): List<Root> {
        return configs.map { config ->
            val rootId = ItemId(sourceName, config.name, 0)
            Root(
                id = rootId,
                displayName = config.name,
                totalBytes = 1024L * 1024L * 1024L,
                availableBytes = 512L * 1024L * 1024L,
                capabilities =
                    ItemCapabilities(
                        queryable = createFakeQueryable(config, sourceName, rootId, config.name)
                    ),
            )
        }
    }

    private fun createFakeQueryable(
        config: FakeNodeConfig,
        sourceName: String,
        parentId: ItemId,
        parentName: String,
    ): Queryable =
        object : Queryable {
            override suspend fun children(): PagedQueryResult {
                delay(simulatedLatencyMs)

                val parentProxy =
                    Directory(
                        id = parentId,
                        displayName = parentName,
                        parent = placeholderRoot(), // Simplified for fake
                        lastModifiedMs = 0L,
                        capabilities = ItemCapabilities(),
                    )

                val pagingSourceFactory: () -> PagingSource<Int, Item> = {
                    when (config) {
                        is EndlessDirectoryConfig -> EndlessPagingSource(sourceName, parentProxy)
                        is SizedDirectoryConfig ->
                            SizedPagingSource(sourceName, parentProxy, config.size)
                        is StaticDirectoryConfig ->
                            StaticPagingSource(sourceName, parentProxy, config.children) {
                                childConfig,
                                childId ->
                                createFakeQueryable(
                                    childConfig,
                                    sourceName,
                                    childId,
                                    childConfig.name,
                                )
                            }
                        is ErrorDirectoryConfig -> ErrorPagingSource(config.error)
                        is FakeFileConfig ->
                            throw IllegalStateException("Files cannot be queried for children")
                    }
                }

                return PagedQueryResult(
                    pagingSourceFactory = pagingSourceFactory,
                )
            }
        }

    private fun placeholderRoot() =
        Root(
            id = ItemId("fake", "placeholder", 0),
            displayName = "Fake Root",
            totalBytes = 0,
            availableBytes = 0,
        )
}
PagingSource(config.error)
                        is FakeFileConfig ->
                            throw IllegalStateException("Files cannot be queried for children")
                    }
                }

                return PagedQueryResult(
                    pagingSourceFactory = pagingSourceFactory,
                )
            }
        }

    private fun placeholderRoot() =
        Root(
            id = ItemId("fake", "placeholder", 0),
            displayName = "Fake Root",
            totalBytes = 0,
            availableBytes = 0,
        )
}
