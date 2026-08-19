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

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.android.filesapp.services.local.database.QueryDescriptor
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.capability.Queryable
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Represents an update of items from a single storage root. */
data class PerRootQueryResult(val rootId: ItemId, val items: List<PackedItem>)

/** Common entry point for all [Queryable] handlers. */
@ServiceScoped
class PagedQueryManager
@Inject
constructor(
    @param:ServiceCoroutineScope private val serviceScope: CoroutineScope,
    @InMemoryDb private val cacheDao: CacheDatabaseDao,
) {

    /**
     * A map that maintains one hot flow per each unique query. Each query for the same key will
     * attach to an existing flow.
     */
    private val queries = SharedFlowMap<String, List<PerRootQueryResult>>(serviceScope, 5.seconds)

    /**
     * Executes a query via [queryLambda], caches its results in the database, and returns a
     * [PagingData] flow backed by the cache.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun query(
        descriptor: QueryDescriptor,
        queryLambda: () -> Flow<List<PerRootQueryResult>>,
        pagingConfig: PagingConfig,
        sortState: SortState = SortState(Column.MODIFIED, SortDirection.DESCENDING),
    ): Flow<PagingData<PackedItem>> {
        val key = descriptor.queryKey

        // Perform the DB write inside the shared flow creation to ensure it only runs once
        // per emission, regardless of the number of downstream collectors.
        val fetchFlow =
            queries.getOrCreateSharedFlow(key) {
                queryLambda().onEach { updates ->
                    cacheDao.updateQueryMultipleSources(key, updates)
                }
            }

        val pagingSourceFactory = { cacheDao.observeItemsQuery(key, sortState) }
        val pagingDataFlow = channelFlow {
            launch {
                fetchFlow.collect {} // Keep the shared flow active
            }

            Pager(config = pagingConfig, pagingSourceFactory = pagingSourceFactory)
                .flow
                .map { pagingData -> pagingData.map { entity -> entity.packedItem } }
                .collect { send(it) }
        }

        return pagingDataFlow
    }
}
