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
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.localservice.FlowResult
import kotlinx.coroutines.flow.Flow

/**
 * Represents a user-specific backend capable of resolving unique [ItemId]s into reactive data
 * streams.
 */
interface DataSource {
    /** The user this source is owned by. */
    val userHandle: UserHandle
    /** The unique identifier for this data source (e.g., "com.android.filesapp.local"). */
    val sourceName: DataSourceName

    /** Emits the current set of roots for this source, responding to system changes. */
    fun observeRoots(): Flow<List<PackedItem>>

    /**
     * Resolves an [ItemId] into a stream of updates.
     *
     * @param itemId The identifier containing the source and internal path/id.
     * @return A [FlowResult] emitting the item and its updates.
     */
    fun resolveItem(itemId: ItemId): FlowResult<PackedItem>

    /**
     * Observe the result of a query to list children of a directory.
     *
     * @param parentItemId item ID of the directory to list. Must be a root or a directory ID, and
     *   belong to this data source.
     * @return auto-updating flow of the latest directory contents.
     */
    fun children(parentItemId: ItemId): FlowResult<List<PackedItem>>

    /**
     * Searches for items matching the given search term.
     *
     * @param searchTerm the term to search for.
     * @param parentItemId item ID of the directory to search in. Must be a root or a directory ID,
     *   and belong to this data source.
     * @return auto-updating flow of the latest search result sets for the query.
     */
    fun search(parentItemId: ItemId, searchTerm: String): FlowResult<List<PackedItem>>

    /**
     * Returns recent/suggested documents for a specific root ID under this data source.
     *
     * @param rootItemId item ID of the root to return recent files for. Must be a root ID, and
     *   belong to this data source.
     * @return auto-updating flow of the latest recent files.
     */
    fun recents(rootItemId: ItemId): FlowResult<List<PackedItem>>

    /**
     * Converts a packed representation of this item to an [Item] with concrete backend's
     * capabilities attached.
     *
     * @param item packed item to convert.
     * @param overridden subset of capabilities to override backend-specific capabilities for the
     *   item.
     * @return The decorated [Item].
     */
    fun hydrate(item: PackedItem): Item

    companion object {
        /** The maximum number of recent items to query per root of data sources. */
        const val MAX_RECENTS_LIMIT = 500
    }
}
