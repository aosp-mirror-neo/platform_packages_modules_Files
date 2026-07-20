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

package com.android.filesapp.shared.capability

import androidx.paging.PagingConfig
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.localservice.PagedQueryResult
import kotlinx.coroutines.CoroutineScope

/**
 * The logic for querying the children of an item. This is primarily used by [Container] items like
 * [Root] and [Directory].
 */
interface Queryable {
    /**
     * Returns a stream of paginated results for the children of this item.
     *
     * @param observeScope A [CoroutineScope] that is used to handle observing changes to this
     *   queryable.
     * @param sortState The requested sorting criteria for the children.
     * @param pagingConfig The configuration for the pager.
     * @return A [Flow] of [PagingData] of the children of this [Queryable].
     */
    suspend fun children(
        observeScope: CoroutineScope,
        sortState: SortState,
        pagingConfig: PagingConfig,
    ): PagedQueryResult
}
