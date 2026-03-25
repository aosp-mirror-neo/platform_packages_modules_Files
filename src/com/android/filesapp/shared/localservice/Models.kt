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

import androidx.paging.PagingSource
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
 * This contains a factory for a [PagingSource] from the Paging 3 library.
 */
data class PagedQueryResult(
    /**
     * A factory that creates a [PagingSource] for paginated data. The [PagingSource] is owned by
     * the local bound service. When an [Item] is bound that is not visible, the Paging library will
     * trigger the PagingSource to load() more [Item]s. The service retains the ability to
     * invalidate the returned PagingSource.
     */
    val pagingSourceFactory: () -> PagingSource<Int, Item>,
)

/**
 * Represents a target that can be resolved to an [Item] by the [LocalService].
 */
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
     * A query for the top-level storage roots available on the device.
     *
     * This ultimately populates features like the sidebar in desktop mode or the initial Browse
     * view on mobile.
     */
    object Roots : Query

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
