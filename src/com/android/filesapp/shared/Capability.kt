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

package com.android.filesapp.shared

import android.graphics.drawable.Drawable
import android.os.ParcelFileDescriptor
import androidx.paging.PagingConfig
import com.android.filesapp.shared.localservice.PagedQueryResult
import kotlinx.coroutines.CoroutineScope

/**
 * Capabilities define what items in the application can do, like being deleted.
 *
 * There are 3 different components to defining and interacting with Item and Capability.
 * - Providers (ItemCapability): Data backends provide a shared capability handler for each item.
 * - Requests (Capability): Plugins ask if the selection supports a capability (e.g. the
 *   DeletePlugin might check if all items in the selection are deletable).
 * - Results (CapabilityMatch): If all items in the selection support the capability, the feature
 *   gets type-safe results which enable the ability to execute handlers that perform the
 *   capability.
 */

/**
 * A marker capability indicating that an item is deletable. This is used by the backend service to
 * create FileManager API requests.
 *
 * // TODO(b/505175596): Update this to a method signature that vends out FileOperationRequest
 * source objects in the future
 */
interface Deletable {
    val id: ItemId
}

/** The logic for opening an item. */
fun interface Openable {
    suspend fun open(): Result<ParcelFileDescriptor>
}

/**
 * The logic for providing the icon of the source (e.g. the data source or device) that provides an
 * item. This is typically retrieved during UI composition in file lists.
 */
fun interface SourceAttributable {
    /** Returns the icon of the source. */
    suspend fun getIcon(): Result<Drawable.ConstantState>
}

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

/** The logic for querying the parent of an item. */
fun interface ParentQueryable {
    suspend fun parent(): Container?
}

/**
 * A key used to request a specific capability from a selection. Use these keys to ensure that an
 * action only runs if every selected item supports it.
 */
class Capability<T> private constructor(val extract: (ItemCapabilities) -> T?) {
    companion object {
        /** Represents the absence of any capability. */
        val NONE = Capability { null }

        /** Requirement that all items in a selection must be deletable. */
        val DELETABLE = Capability { it.deletable }

        /** Requirement that an item must be queryable (i.e. have children). */
        val QUERYABLE = Capability { it.queryable }

        /** Requirement that an item must be queryable for its parent. */
        val PARENT_QUERYABLE = Capability { it.parentQueryable }

        /** Requirement that an item must be openable. */
        val OPENABLE = Capability { it.openable }

        /** Requirement that an item must have a source icon. */
        val SOURCE_ATTRIBUTABLE = Capability { it.sourceAttributable }
    }
}

/**
 * The set of capabilities an item supports. When creating items, backends should provide a shared
 * handler (equal referentially) for each capability to minimize memory overhead.
 *
 * Example:
 * ```
 * class MyFile(override val id: ItemId, override val capabilities: ItemCapabilities) : Item
 *
 * // Backends create items with a shared handler
 * val handler = Deletable { items -> /* batch delete logic */ }
 * val file = MyFile(id, ItemCapabilities(deletable = handler))
 * ```
 */
data class ItemCapabilities(
    val deletable: Deletable? = null,
    val queryable: Queryable? = null,
    val parentQueryable: ParentQueryable? = null,
    val openable: Openable? = null,
    val sourceAttributable: SourceAttributable? = null,
) {
    /** A list of all capabilities supported by this item, derived from the presence of handlers. */
    val all: List<Capability<*>> =
        listOfNotNull(
            deletable?.let { Capability.DELETABLE },
            queryable?.let { Capability.QUERYABLE },
            parentQueryable?.let { Capability.PARENT_QUERYABLE },
            openable?.let { Capability.OPENABLE },
            sourceAttributable?.let { Capability.SOURCE_ATTRIBUTABLE },
        )
}

/**
 * The result of a capability request. It currently supports either a full match (all items possess
 * the capability) or a no-match (one or more items are missing the capability).
 *
 * Implementations should ensure handlers use referential equality. This allows items to be grouped
 * by handler so that the action can be executed in bulk across the selection.
 *
 * Example:
 * ```
 * selection.match(Capability.DELETABLE).collect { match ->
 *     when (match) {
 *         is CapabilityMatch.Match -> {
 *             // All items are deletable; group them by their handler and run the action
 *             deleteButton.isEnabled = true
 *             deleteButton.setOnClickListener {
 *                 match.items.groupBy({ it.second }, { it.first })
 *                     .forEach { (handler, items) -> handler.delete(items) }
 *             }
 *         }
 *         is CapabilityMatch.NoMatch -> {
 *             deleteButton.isEnabled = false
 *         }
 *     }
 * }
 * ```
 */
sealed interface CapabilityMatch<out T> {
    /** Every item in the selection supports the required capability. */
    data class Match<T>(val items: List<Pair<Item, T>>) : CapabilityMatch<T>

    /** One or more items in the selection are missing the required capability. */
    object NoMatch : CapabilityMatch<Nothing>
}
