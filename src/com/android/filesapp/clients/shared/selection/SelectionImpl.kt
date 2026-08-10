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

import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Thread-safe implementation of [Selection]. Uses [MutableStateFlow] to ensure that updates
 * (toggling or clearing) are handled safely across different threads.
 */
class SelectionImpl<T : Item> @Inject constructor() : Selection<T> {
    private val _state = MutableStateFlow(SelectionState<T>())
    override val state: StateFlow<SelectionState<T>> = _state.asStateFlow()

    override fun <C> match(capability: Capability<C>): Flow<CapabilityMatch<C>> {
        return _state.map { it.match(capability) }
    }

    override fun toggle(item: T, mode: SelectionMode) {
        _state.update { current ->
            if (mode == SelectionMode.Single) {
                val nextCounts = mutableMapOf<Capability<*>, Int>()
                updateCapabilities(nextCounts, toAdd = listOf(item))
                return@update SelectionState(setOf(item), nextCounts, mode)
            }

            val isRemoving = item in current.items

            val nextItems =
                if (isRemoving) {
                    current.items - item
                } else {
                    current.items + item
                }

            val nextCounts = current.capabilityCounts.toMutableMap()
            if (isRemoving) {
                updateCapabilities(nextCounts, toRemove = listOf(item))
            } else {
                updateCapabilities(nextCounts, toAdd = listOf(item))
            }

            SelectionState(nextItems, nextCounts, mode)
        }
    }

    override fun update(toAdd: Set<T>, toRemove: Set<T>, mode: SelectionMode) {
        _state.update { current ->
            // Filter out items already selected from toAdd and items not selected from toRemove.
            val actualAdd = toAdd - current.items
            val actualRemove = toRemove intersect current.items

            // Compute the new set of selected items.
            val nextItems = current.items + actualAdd - actualRemove

            val nextMode =
                if (mode == SelectionMode.Single && nextItems.size > 1) {
                    SelectionMode.Multi
                } else {
                    mode
                }

            // Short-circuit if no items change and the selection mode is unchanged.
            if (
                actualAdd.isEmpty() && actualRemove.isEmpty() && current.selectionMode == nextMode
            ) {
                return@update current
            }

            // Update capability counts for added and removed items.
            val nextCounts = current.capabilityCounts.toMutableMap()
            updateCapabilities(nextCounts, toAdd = actualAdd, toRemove = actualRemove)

            SelectionState(nextItems, nextCounts, nextMode)
        }
    }

    /**
     * Updates [capabilityCounts] by decrementing counts for [toRemove] and incrementing counts for
     * [toAdd], removing entries when their count reaches zero.
     */
    private fun updateCapabilities(
        capabilityCounts: MutableMap<Capability<*>, Int>,
        toAdd: Iterable<T> = emptyList(),
        toRemove: Iterable<T> = emptyList(),
    ) {
        for (item in toRemove) {
            for (capability in item.capabilities.all) {
                val currentCount = capabilityCounts[capability] ?: 0
                val nextCount = currentCount - 1
                if (nextCount > 0) {
                    capabilityCounts[capability] = nextCount
                } else {
                    capabilityCounts.remove(capability)
                }
            }
        }
        for (item in toAdd) {
            for (capability in item.capabilities.all) {
                val currentCount = capabilityCounts[capability] ?: 0
                capabilityCounts[capability] = currentCount + 1
            }
        }
    }

    override fun isSelected(item: T): Boolean = _state.value.items.contains(item)

    override fun clear() {
        _state.update { SelectionState() }
    }
}
