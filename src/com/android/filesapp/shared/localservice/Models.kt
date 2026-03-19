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

package com.android.filesapp.shared.localservice

import androidx.paging.PagingData
import com.android.filesapp.shared.Item
import kotlinx.coroutines.flow.Flow

/**
 * A typealias representing a stream of [LoadResult]s.
 *
 * This allows for incremental updates to be sent from the backend to the UI.
 */
typealias FlowResult<T> = Flow<LoadResult<T>>

/** Represents the result of a data loading operation. */
sealed interface LoadResult<T> {
    /** Indicates that data is currently being loaded. May contain stale data. */
    data class Loading<T>(val data: T? = null) : LoadResult<T>

    /** Indicates that data has been successfully loaded. */
    data class Success<T>(val data: T) : LoadResult<T>

    /** Indicates that an error occurred during loading. May contain previous data. */
    data class Error<T>(val error: Throwable, val data: T? = null) : LoadResult<T>
}

/**
 * A static snapshot of a query result.
 *
 * This contains a [PagingData] instance from the Paging 3 library which is a reactive container for
 * paginated data. Along with this is the total number of items available at the time of this
 * emission, and whether the count is currently an estimate. This allows for the frontend to provide
 * features like scrubbers as they get an idea of the "total size" without having all the data on
 * hand.
 */
data class PagedQueryResult(
    /**
     * The reactive container for paginated data. The PagingSource is owned by the local bound
     * service and when an [Item] is attempted to be bound to, that is not visible, this will cause
     * a proxy method to be called on the service which triggers the PagingSource to load() more
     * [Item]s.
     */
    val data: PagingData<Item>,

    /** The (possible approximate) total number of items available at the time of this emission. */
    val totalCount: Int,

    /** Whether the count is currently an estimate. */
    val isCountApproximate: Boolean,
)

/** Options for configuring a request to the local service. */
data class RequestOptions(val limit: Int = 100, val offset: Int = 0)
