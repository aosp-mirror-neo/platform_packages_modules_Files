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
                for (capability in item.capabilities.all) {
                    nextCounts[capability] = 1
                }
                return@update SelectionState(setOf(item), nextCounts, mode)
            }

            val isTransitioningToMulti =
                current.selectionMode == SelectionMode.Single && mode == SelectionMode.Multi
            val isRemoving = item in current.items

            val nextItems =
                if (isTransitioningToMulti) {
                    // When transitioning to Multi mode, reset the selection. Since single selection
                    // items lack a checkbox indicating they are part of a multi-select set, keeping
                    // them during the transition is confusing as the user hasn't explicitly toggled
                    // them into the new Multi group.
                    setOf(item)
                } else if (isRemoving) {
                    // Deselect the item if it is already selected.
                    current.items - item
                } else {
                    // Select the item while preserving existing multi-selection items.
                    current.items + item
                }

            val nextCounts =
                if (isTransitioningToMulti) {
                    mutableMapOf<Capability<*>, Int>().apply {
                        for (capability in item.capabilities.all) {
                            put(capability, 1)
                        }
                    }
                } else {
                    current.capabilityCounts.toMutableMap().apply {
                        for (capability in item.capabilities.all) {
                            val currentCount = get(capability) ?: 0
                            val nextCount = if (isRemoving) currentCount - 1 else currentCount + 1

                            if (nextCount > 0) {
                                put(capability, nextCount)
                            } else {
                                remove(capability)
                            }
                        }
                    }
                }

            SelectionState(nextItems, nextCounts, mode)
        }
    }

    override fun isSelected(item: T): Boolean = _state.value.items.contains(item)

    override fun clear() {
        _state.update { SelectionState() }
    }
}
