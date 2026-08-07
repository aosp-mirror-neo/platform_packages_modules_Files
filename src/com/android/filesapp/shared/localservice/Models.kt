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
import com.android.filesapp.shared.localservice.LoadingResponse.Loading
import com.android.filesapp.shared.localservice.LoadingResponse.Success
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

/**
 * A typealias representing a stream of [LoadingResponse]s.
 *
 * This allows for incremental updates to be sent from the backend to the UI.
 */
typealias FlowResult<T> = Flow<LoadingResponse<T>>

/** Represents the result of a data loading operation. */
sealed interface LoadingResponse<T> {
    /** Indicates that data is currently being loaded. May contain stale data. */
    data class Loading<T>(val data: T? = null) : LoadingResponse<T>

    /** Indicates that data has been successfully loaded. */
    data class Success<T>(val data: T) : LoadingResponse<T>

    /** Indicates that an error occurred during loading. May contain previous data. */
    data class Error<T>(val error: Throwable, val data: T? = null) : LoadingResponse<T>

    fun <R> map(transform: (T) -> R): LoadingResponse<R> {
        return when (this) {
            is Loading -> Loading(data?.let { transform(it) })
            is Success -> Success(transform(data))
            is Error -> Error(error, data?.let { transform(it) })
        }
    }
}

fun <T> FlowResult<T>.asResultFlow(): Flow<Result<T>> {
    return mapNotNull {
        when (it) {
            is Loading -> null
            is Success -> Result.success(it.data)
            is LoadingResponse.Error -> Result.failure(it.error)
        }
    }
}

/** A snapshot of a query result. */
data class PagedQueryResult(val pagingData: Flow<PagingData<Item>>)

/** Represents a target that can be resolved to an [Item] by the [LocalService]. */
sealed interface ResolveTarget {
    /**
     * A target identified by an external [android.net.Uri].
     *
     * This is typically used when the app is launched via an external Intent.
     */
    data class Uri(val uri: android.net.Uri) : ResolveTarget

    /**
     * A target identified by its internal [com.android.filesapp.shared.ItemId].
     *
     * This is typically used for internal navigation within the app.
     */
    data class ItemId(val itemId: com.android.filesapp.shared.ItemId) : ResolveTarget
}

/**
 * Represents a parameterized query that can be executed against the backend data sources.
 *
 * This provides a unified way to request structured datasets, such as the available roots, global
 * search results, or recently accessed items.
 */
sealed interface Query {

    /**
     * A query that executes a global search across all available data sources.
     *
     * This aggregates all search results into a single unified view. For scoped search (at either
     * the Root or Directory level), use the capability on the Root or Directory instead.
     *
     * @property searchTerm The string query to search for.
     */
    data class Search(val searchTerm: String) : Query

    /**
     * A query that retrieves a stream of the most recently accessed [Item]s.
     *
     * This provides an aggregated view of recently accessed items from all data sources, combining
     * local and remote sources.
     */
    object Recents : Query
}
