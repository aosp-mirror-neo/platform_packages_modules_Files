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

package com.android.filesapp.shared.selection

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * A coordinator for tracking a set of chosen items. It provides a reactive [Flow] so the UI can
 * observe changes.
 */
interface Selection<T> {
    /** A [Flow] that emits the set of currently selected items. */
    val selection: StateFlow<Set<T>>

    /**
     * Toggles the selection state of a given item.
     *
     * @param item The item to toggle.
     */
    fun toggle(item: T)

    /**
     * Returns whether the given item is currently selected.
     *
     * @param item The item to check.
     * @return True if selected, false otherwise.
     */
    fun isSelected(item: T): Boolean

    /** Clears all current selections. */
    fun clear()
}

/**
 * Thread-safe implementation of [Selection]. Uses [MutableStateFlow] to ensure that updates
 * (toggling or clearing) are handled safely across different threads.
 */
class SelectionImpl<T> @Inject constructor() : Selection<T> {
    private val _selection = MutableStateFlow<Set<T>>(emptySet())

    override val selection: StateFlow<Set<T>> = _selection.asStateFlow()

    override fun toggle(item: T) {
        _selection.update { current ->
            if (current.contains(item)) {
                current - item
            } else {
                current + item
            }
        }
    }

    override fun isSelected(item: T): Boolean = _selection.value.contains(item)

    override fun clear() {
        _selection.update { emptySet() }
    }
}
