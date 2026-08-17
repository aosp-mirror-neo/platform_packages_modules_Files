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

package com.android.filesapp.clients.plugins.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.onEnterActiveRoute
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Manages the state for the media preview screen.
 *
 * Provides a stable snapshot of the selected files to be previewed and handles navigation.
 *
 * @param selection The active selection state provider.
 * @param navigator The navigator to handle back navigation.
 */
@HiltViewModel
class PreviewViewModel
@Inject
constructor(private val selection: Selection<Item>, private val navigator: Navigator) :
    ViewModel() {

    private val _previewItems = MutableStateFlow<List<File>>(emptyList())
    /** Stable snapshot of all selected files for preview. */
    val previewItems: StateFlow<List<File>> = _previewItems.asStateFlow()

    private val _localSelection = MutableStateFlow<Set<Item>>(emptySet())
    /** Local selection state, tracking checkbox toggles dynamically while inside the preview. */
    val activeSelection: StateFlow<Set<Item>> = _localSelection.asStateFlow()

    init {
        // Capture a stable snapshot exactly once when entering the Preview route
        navigator.onEnterActiveRoute(Route.OverlayRoute.Preview::class, scope = viewModelScope) {
            val items = selection.state.value.items
            val files = items.filterIsInstance<File>()

            _previewItems.value = files
            _localSelection.value = files.toSet()
        }
    }

    /** Toggles selection state of an item within the preview session locally. */
    fun toggleSelection(item: Item) {
        _localSelection.update { current ->
            if (item in current) current - item else current + item
        }
    }

    /** Dismisses the preview overlay by navigating up in the backstack. */
    fun dismiss() {
        val originalItems = _previewItems.value.toSet()
        val currentSelected = _localSelection.value

        val itemsToDeselect = originalItems - currentSelected
        val itemsToSelect = currentSelected - originalItems

        selection.update(toAdd = itemsToSelect, toRemove = itemsToDeselect)

        navigator.navigateUp()
    }
}
