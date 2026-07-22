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
package com.android.filesapp.services.local

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.map
import com.android.filesapp.services.local.filesystem.FileSystemDataSource
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Queryable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** Common entry point for all [Queryable] handlers. */
@ServiceScoped
class PagedQueryManager
@Inject
constructor(@param:ServiceCoroutineScope private val serviceScope: CoroutineScope) {
    /**
     * A map that maintains one hot flow per each unique query. Each query for the same key will
     * attach to an existing flow.
     */
    private val queries =
        SharedFlowMap<String, LoadingResponse<List<PackedItem>>>(serviceScope, 5.seconds)

    /**
     * A pass-through [Queryable] that is backed by a flow on lists of packed items, returned by a
     * [DataSource].
     *
     * TODO(b/532000999): Replace this with a caching Queryable.
     */
    inner class InMemoryQueryable(
        val key: String,
        val query: () -> FlowResult<List<PackedItem>>,
        // TODO(b/535759198): Make this work for aggregate queries where every item may belong to a
        //   different source, e.g. pass Flow<Pair<DataSource, List<PackedItem>>>.
        val dataSource: DataSource,
    ) : Queryable {
        override suspend fun children(
            observeScope: CoroutineScope,
            sortState: SortState,
            pagingConfig: PagingConfig,
        ): PagedQueryResult {
            val flow =
                queries
                    .getOrCreateStateFlow(key, LoadingResponse.Loading(null)) { query() }
                    .map {
                        when (it) {
                            is LoadingResponse.Success -> it.data
                            else -> emptyList()
                        }
                    }
                    .stateIn(observeScope)
            val factory = InvalidatingPagingSourceFactory { ListPagingSource(flow.value) }
            // Avoid invalidating on the current value from the state flow.
            flow.drop(1).onEach { factory.invalidate() }.launchIn(observeScope)
            return PagedQueryResult(
                pagingData =
                    Pager(config = pagingConfig, pagingSourceFactory = factory).flow.map {
                        pagingData ->
                        pagingData.map {
                            dataSource.hydrate(
                                it,
                                ItemCapabilities.with(
                                    queryable =
                                        InMemoryQueryable(
                                            it.itemId.toString(),
                                            { dataSource.children(it.itemId) },
                                            dataSource,
                                        )
                                ),
                            )
                        }
                    }
            )
        }
    }

    // TODO(b/535759198): Implement packed representation for roots to make all PackedItem->Item
    //  conversion paths uniform, then this function can be dropped.
    fun <T : Item> wrapItem(item: T, dataSource: DataSource): T {
        // TODO(b/535759198): Implement hydrate()/children() for FileSystemDataSource first.
        if (item.id.source == FileSystemDataSource.SOURCE_NAME) {
            return item
        }
        val capabilities =
            item.capabilities.copy(
                queryable =
                    InMemoryQueryable(
                        item.id.toString(),
                        { dataSource.children(item.id) },
                        dataSource,
                    )
            )
        return when (item) {
            is Root -> item.copy(capabilities = capabilities)
            is Directory -> item.copy(capabilities = capabilities)
            is File -> item.copy(capabilities = capabilities)
        }
            as T
    }

    private class ListPagingSource<T : Any>(private val list: List<T>) : PagingSource<Int, T>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
            val startKey = params.key ?: 0
            val loadSize = params.loadSize

            val endIndex = (startKey + loadSize).coerceAtMost(list.size)
            val data = list.subList(startKey, endIndex)

            return LoadResult.Page(
                data = data,
                prevKey = if (startKey == 0) null else startKey - loadSize,
                nextKey = if (endIndex >= list.size) null else endIndex,
            )
        }

        override fun getRefreshKey(state: PagingState<Int, T>): Int? {
            val closestPage = state.closestPageToPosition(state.anchorPosition ?: return null)
            return closestPage?.prevKey?.plus(state.config.pageSize)
                ?: closestPage?.nextKey?.minus(state.config.pageSize)
        }
    }
}
