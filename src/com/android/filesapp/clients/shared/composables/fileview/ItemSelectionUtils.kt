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

package com.android.filesapp.clients.shared.composables.fileview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Creates and remembers an intent handler that maps [ItemIntent]s to either selection state updates
 * or layout action callbacks.
 */
@Composable
fun rememberItemIntentHandler(
    selection: Selection<Item>,
    onActivate: (Item) -> Unit,
): (Item, ItemIntent) -> Unit {
    return remember(selection, onActivate) {
        { item, intent ->
            when (intent) {
                ItemIntent.Toggle -> {
                    if (selection.state.value.selectionMode == SelectionMode.Single) {
                        // Clear single selection when transitioning to multi-select mode.
                        selection.clear()
                    }
                    selection.toggle(item, SelectionMode.Multi)
                }
                ItemIntent.Activate -> {
                    onActivate(item)
                }
                ItemIntent.SingleSelect -> {
                    selection.toggle(item, SelectionMode.Single)
                }
            }
        }
    }
}

/**
 * Connect an item to the global selection state while preventing unnecessary rerenders. Because
 * unrelated selection updates trigger a global state change, derive the specific highlight status
 * for an item and block unchanged emissions. This ensures Compose only redraws the item when its
 * actual status changes. Cache this pipeline to avoid rebuilding it until the actual Item changes.
 */
@Composable
fun rememberItemSelectionState(
    itemId: ItemId,
    selection: Selection<Item>,
    isDesktop: Boolean = LocalAdaptiveProperties.current.isDesktop,
): State<ItemSelectionState> {
    return remember(itemId, selection, isDesktop) {
            selection.state
                .map { state ->
                    if (state.items.any { it.id == itemId }) {
                        when (state.selectionMode) {
                            SelectionMode.Multi ->
                                if (isDesktop) ItemSelectionState.Highlighted
                                else ItemSelectionState.CheckSelect
                            SelectionMode.Single -> ItemSelectionState.Highlighted
                        }
                    } else {
                        ItemSelectionState.None
                    }
                }
                .distinctUntilChanged()
        }
        .collectAsState(ItemSelectionState.None)
}
