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

import android.os.UserHandle
import android.util.Log
import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import androidx.paging.PagingState
import com.android.filesapp.services.local.data.DataSource
import com.android.filesapp.services.local.data.DataSourceProvider
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import dagger.hilt.android.scopes.ServiceScoped
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * Concrete implementation of the [LocalService].
 *
 * This implementation acts as the central coordinator for the backend, delegating data retrieval to
 * specialized data sources (like [FileSystemDataSource]).
 *
 * It is scoped to the [LocalBoundService] to ensure that all internal state and observers are
 * correctly torn down when the service is destroyed.
 */
@ServiceScoped
class LocalServiceImpl @Inject constructor(private val dataSourceProvider: DataSourceProvider) :
    LocalService {

    companion object {
        private const val TAG = "LocalServiceImpl"
    }

    // Stores all of the discovered [DataSource]s for a [UserHandle].
    private val userHandleDataSources = ConcurrentHashMap<UserHandle, Map<String, DataSource>>()

    /**
     * Retrieves the cached [DataSource] map for the provided [UserHandle]. If this is not yet
     * cached, this will initiate discovery for that user.
     *
     * @return The map of {sourceName : DataSource} for the requested [UserHandle]
     */
    private fun getDataSourcesForUser(userHandle: UserHandle): Map<String, DataSource> {
        return userHandleDataSources.getOrPut(userHandle) {
            Log.i(TAG, "Discovering all datasources for user $userHandle")
            dataSourceProvider.createDataSources(userHandle)
        }
    }

    override fun observeRoots(userHandle: UserHandle): FlowResult<List<Root>> {
        val dataSources = getDataSourcesForUser(userHandle)
        val rootFlows = dataSources.values.map { it.observeRoots(userHandle) }
        if (rootFlows.isEmpty()) {
            return flowOf(LoadingResponse.Success(emptyList()))
        }

        // Strongly type the Flow to be any type of FlowResult, or the compiler will infer it only
        // returns LoadingResponse.Success
        val combinedFlow: FlowResult<List<Root>> =
            combine(rootFlows) { arrays: Array<List<Root>> ->
                val allRoots = mutableListOf<Root>()
                for (roots in arrays) {
                    // Apply protection here! e.g., cap at 50 per source
                    allRoots.addAll(roots.take(50))
                }
                LoadingResponse.Success(allRoots.toList())
            }
        return combinedFlow.catch { e -> emit(LoadingResponse.Error(e)) }
    }

    /**
     * Executes a unified query against the backend.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param query The query parameters.
     * @return A [PagedQueryResult] containing a factory for the requested data.
     */
    override suspend fun query(userHandle: UserHandle, query: Query): PagedQueryResult {

        // For now just return an empty page to avoid crashing anything.
        return PagedQueryResult(
            pagingSourceFactory = {
                object : PagingSource<Int, Item>() {
                    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null

                    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> =
                        LoadResult.Page(emptyList<Item>(), prevKey = null, nextKey = null)
                }
            }
        )
    }

    /**
     * Resolves a [ResolveTarget] into a reactive stream of [Item] updates.
     *
     * This method delegates the resolution to the appropriate registered [DataSource] based on the
     * source identifier of the [ItemId].
     */
    override fun resolve(userHandle: UserHandle, target: ResolveTarget): FlowResult<Item> {
        return when (target) {
            is ResolveTarget.ItemId -> {
                val dataSources = getDataSourcesForUser(userHandle)
                val dataSource = dataSources[target.itemId.source]
                if (dataSource != null) {
                    return dataSource.resolveItem(userHandle, target.itemId)
                }

                flow {
                    emit(
                        LoadingResponse.Error(
                            IllegalArgumentException(
                                "Unsupported source or item not found: ${target.itemId}"
                            )
                        )
                    )
                }
            }
            is ResolveTarget.Uri -> {
                flow {
                    emit(
                        LoadingResponse.Error(
                            UnsupportedOperationException("resolve Uri not implemented")
                        )
                    )
                }
            }
        }
    }
}
