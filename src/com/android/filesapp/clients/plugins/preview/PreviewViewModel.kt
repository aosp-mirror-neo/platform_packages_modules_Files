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
import com.android.filesapp.shared.Item
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages the state and lifecycle of the full-screen Preview overlay.
 *
 * This ViewModel captures a stable snapshot of the active selection at initialization to prevent UI
 * inconsistencies if the background selection state changes during a preview.
 */
@HiltViewModel
class PreviewViewModel
@Inject
constructor(private val selection: Selection<Item>, private val navigator: Navigator) :
    ViewModel() {

    // Stable snapshot of all selected items.
    val previewItems: List<Item> = selection.state.value.items.toList()

    // Exposes only the first item.
    private val _previewedItem = MutableStateFlow(previewItems.firstOrNull())
    val previewedItem: StateFlow<Item?> = _previewedItem.asStateFlow()

    /** Dismisses the preview overlay by navigating up in the backstack. */
    fun dismiss() {
        navigator.navigateUp()
    }
}
