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

package com.android.filesapp.clients.shared.selection

import com.android.filesapp.shared.Capability
import com.android.filesapp.shared.CapabilityMatch
import com.android.filesapp.shared.Deletable
import com.android.filesapp.shared.Selectable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Represents the current selection state, including the selected items and a frequency map of their
 * supported capabilities.
 *
 * @property items The set of currently selected items.
 * @property capabilityCounts A map that tracks how many items in the selection possess each
 *   capability.
 */
data class SelectionState<T : Selectable>(
    val items: Set<T> = emptySet(),
    val capabilityCounts: Map<Capability<*>, Int> = emptyMap(),
)

/**
 * A reusable logic block to transform the raw [SelectionState] into a type-safe [CapabilityMatch].
 *
 * @param capability The capability requirement to check.
 * @return [CapabilityMatch.Match] if all selected items possess the capability, otherwise
 *   [CapabilityMatch.NoMatch].
 */
fun <T : Selectable, C> SelectionState<T>.match(capability: Capability<C>): CapabilityMatch<C> {
    val allMatch = capabilityCounts[capability] == items.size

    return if (items.isNotEmpty() && allMatch) {
        // All items in the matched set satisfy the interface defined by C
        CapabilityMatch.Match(
            items.mapNotNull { item -> capability.extract(item.capabilities)?.let { item to it } }
        )
    } else {
        CapabilityMatch.NoMatch
    }
}

/**
 * A coordinator for tracking a set of chosen items. It provides reactive flows so the UI can
 * observe changes without needing to know about internal state representation.
 */
interface Selection<T : Selectable> {
    /** A flow that emits the current [SelectionState]. */
    val state: StateFlow<SelectionState<T>>

    /**
     * Extracts capability implementations based on the selection state.
     *
     * This provides a type-safe way to extract behaviors (like [Deletable]) from the current
     * selection.
     *
     * @param C The interface type of the capability.
     * @param capability The typed key for the behavior you want to extract.
     * @return A [Flow] of [CapabilityMatch].
     */
    fun <C> match(capability: Capability<C>): Flow<CapabilityMatch<C>>

    /**
     * Toggles whether the given [item] is part of the selection.
     *
     * If the item is already selected, it will be removed. Otherwise, it will be added.
     *
     * @param item The item to toggle.
     */
    fun toggle(item: T)

    /**
     * Returns true if the [item] is currently selected.
     *
     * @param item The item to check.
     * @return True if selected, false otherwise.
     */
    fun isSelected(item: T): Boolean

    /** Clears the current selection. */
    fun clear()
}
