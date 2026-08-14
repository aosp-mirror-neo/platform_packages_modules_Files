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
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.android.filesapp.services.local.operations.FileOperationManager
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.VersionedMap
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.OperationId
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import dagger.hilt.android.scopes.ServiceScoped
import java.io.FileNotFoundException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Concrete implementation of the [LocalService].
 *
 * This implementation acts as the central coordinator for the backend, delegating data retrieval to
 * specialized data sources (like
 * [com.android.filesapp.services.local.localstorage.LocalStorageDataSource]).
 *
 * It is scoped to the [LocalBoundService] to ensure that all internal state and observers are
 * correctly torn down when the service is destroyed.
 */
@ServiceScoped
class LocalServiceImpl
@Inject
constructor(
    private val dataSourceProvider: DataSourceProvider,
    @param:ServiceCoroutineScope private val serviceScope: CoroutineScope,
    private val fileOperationManager: FileOperationManager,
    private val pagedQueryManager: PagedQueryManager,
) : LocalService {

    companion object {
        private const val TAG = "LocalServiceImpl"
    }

    override fun observeRoots(userHandle: UserHandle): FlowResult<List<Root>> =
        observeRootsInternal(userHandle).map { response ->
            response.map { rootSets -> rootSets.flatMap { it.roots }.distinctBy { it.id } }
        }

    /**
     * Executes a unified query against the backend.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param query The query parameters. @@return A [PagedQueryResult] containing the requested
     *   data.
     */
    override suspend fun query(
        userHandle: UserHandle,
        query: Query,
        pagingConfig: PagingConfig,
    ): PagedQueryResult {
        // For now just return an empty page to avoid crashing anything.
        return PagedQueryResult(
            Pager(
                    config = pagingConfig,
                    pagingSourceFactory = {
                        object : PagingSource<Int, Item>() {
                            override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null

                            override suspend fun load(
                                params: LoadParams<Int>
                            ): LoadResult<Int, Item> =
                                LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
                        }
                    },
                )
                .flow
        )
    }

    /**
     * Resolves a [ResolveTarget] into a reactive stream of [Item] updates.
     *
     * This method delegates the resolution to the appropriate registered [DataSource] based on the
     * source identifier of the [ItemId].
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun resolve(userHandle: UserHandle, target: ResolveTarget): FlowResult<Item> {
        when (target) {
            is ResolveTarget.ItemId -> {
                return dataSourceProvider.observeDataSources(userHandle).flatMapLatest { dataSources
                    ->
                    val dataSourceName = target.itemId.source
                    dataSources[dataSourceName]?.let { dataSource ->
                        dataSource.resolveItem(target.itemId).map { response ->
                            response.map { dataSource.hydrate(it) }
                        }
                    }
                        ?: flowOf(
                            LoadingResponse.Error(
                                FileNotFoundException("not found: $dataSourceName")
                            )
                        )
                }
            }
            is ResolveTarget.Uri -> {
                return flowOf(
                    LoadingResponse.Error(
                        UnsupportedOperationException("resolve Uri not implemented")
                    )
                )
            }
        }
    }

    /** Queues up a list of [Deletable]s to deletion on the [FileOperationManager]. */
    override suspend fun enqueueDelete(deletables: List<Deletable>): Result<OperationId> {
        return fileOperationManager.enqueueDelete(deletables)
    }

    /** Represents the current set of roots for a single data source. */
    private data class RootSet(val dataSource: DataSource, val roots: List<Root>)

    private fun observeRootsInternal(userHandle: UserHandle): FlowResult<List<RootSet>> =
        channelFlow<LoadingResponse<List<RootSet>>> {
                val rootUpdates = Channel<Triple<DataSourceName, DataSource?, List<Root>>>()
                var dataSources = VersionedMap<DataSourceName, DataSource>()

                launch {
                    val rootMonitorJobs = mutableMapOf<DataSourceName, Job>()
                    dataSourceProvider.observeDataSources(userHandle).collect { newDataSources ->
                        val diff = newDataSources.diff(dataSources)
                        dataSources = newDataSources
                        for (sourceName in (diff.added + diff.changed)) {
                            val source = dataSources[sourceName]!!
                            rootMonitorJobs[sourceName]?.cancel()
                            rootMonitorJobs[sourceName] = launch {
                                source
                                    .observeRoots()
                                    .catch { e ->
                                        Log.e(TAG, "Error observing roots for $sourceName", e)
                                        emit(emptyList())
                                    }
                                    .collect { roots ->
                                        rootUpdates.send(
                                            Triple(
                                                sourceName,
                                                source,
                                                // TODO: avoid cast?
                                                roots.map { source.hydrate(it) as Root },
                                            )
                                        )
                                    }
                            }
                        }
                        for (sourceName in diff.removed) {
                            rootMonitorJobs.remove(sourceName)?.cancel()
                            rootUpdates.send(
                                Triple(sourceName, /* dataSource= */ null, emptyList())
                            )
                        }
                    }
                }

                // Loading state will get cleared the moment the first source reports a set
                // of roots.
                send(LoadingResponse.Loading(null))

                val currentRoots = mutableMapOf<DataSourceName, RootSet>()
                for ((sourceName, source, response) in rootUpdates) {
                    if (response.isEmpty() || source == null) {
                        currentRoots.remove(sourceName)
                    } else {
                        // Apply protection here! e.g., cap at 50 per source
                        currentRoots[sourceName] =
                            RootSet(dataSource = source, roots = response.take(50))
                    }
                    send(LoadingResponse.Success(currentRoots.values.toList()))
                }
            }
            .catch { e -> emit(LoadingResponse.Error(e)) }
}
