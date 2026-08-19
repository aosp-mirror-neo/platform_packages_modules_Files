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

import androidx.paging.PagingConfig
import androidx.paging.map
import com.android.filesapp.services.local.database.QueryDescriptor
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.capability.Searchable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map

/**
 * Queryable implementation that executes paginated search queries on an item via
 * [DataSource.search].
 */
class SearchQueryable(
    private val pagedQueryManager: PagedQueryManager,
    private val dataSource: DataSource,
    private val itemId: ItemId,
) : Searchable {
    override suspend fun search(query: String, pagingConfig: PagingConfig): PagedQueryResult {
        val pagingDataFlow =
            pagedQueryManager
                .query(
                    descriptor = QueryDescriptor.forScopedSearch(itemId, query),
                    queryLambda = {
                        dataSource
                            .search(itemId, query)
                            .filterIsInstance<LoadingResponse.Success<List<PackedItem>>>()
                            .map { response -> listOf(PerRootQueryResult(itemId, response.data)) }
                    },
                    pagingConfig = pagingConfig,
                )
                .map { pagingData -> pagingData.map { dataSource.hydrate(it) } }
        return PagedQueryResult(pagingData = pagingDataFlow)
    }
}
