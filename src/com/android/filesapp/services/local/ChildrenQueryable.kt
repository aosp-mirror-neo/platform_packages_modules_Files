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
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.capability.Queryable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map

class ChildrenQueryable(
    private val pagedQueryManager: PagedQueryManager,
    private val dataSource: DataSource,
    private val itemId: ItemId,
) : Queryable {
    override suspend fun children(
        sortState: SortState,
        pagingConfig: PagingConfig,
    ): PagedQueryResult {
        val pagingDataFlow =
            pagedQueryManager
                .query(
                    descriptor = QueryDescriptor.forFolder(itemId),
                    queryLambda = {
                        dataSource
                            .children(itemId)
                            .filterIsInstance<LoadingResponse.Success<List<PackedItem>>>()
                            .map { response -> listOf(PerRootQueryResult(itemId, response.data)) }
                    },
                    pagingConfig = pagingConfig,
                    sortState = sortState,
                )
                .map { pagingData -> pagingData.map { dataSource.hydrate(it) } }
        return PagedQueryResult(pagingDataFlow)
    }
}
