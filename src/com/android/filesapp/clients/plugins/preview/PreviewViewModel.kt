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
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    /** Stable snapshot of all selected files. */
    val previewItems: List<File> = selection.state.value.items.filterIsInstance<File>()
    private val _localSelection = MutableStateFlow<Set<Item>>(previewItems.toSet())
    val localSelection: StateFlow<Set<Item>> = _localSelection.asStateFlow()

    fun toggleSelection(item: Item) {
        val currentSet = _localSelection.value
        if (currentSet.contains(item)) {
            _localSelection.value = currentSet - item
        } else {
            _localSelection.value = currentSet + item
        }
    }

    /** Dismisses the preview overlay by navigating up in the backstack. */
    fun dismiss() {
        val originalSet = previewItems.toSet()
        val finalSet = _localSelection.value
        val itemsToDeselect = originalSet - finalSet
        val itemsToSelect = finalSet - originalSet

        itemsToDeselect.forEach { item -> if (selection.isSelected(item)) selection.toggle(item) }
        itemsToSelect.forEach { item -> if (!selection.isSelected(item)) selection.toggle(item) }

        navigator.navigateUp()
    }
}
