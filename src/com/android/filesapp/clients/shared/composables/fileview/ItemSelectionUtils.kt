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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    getItemsInRange: (start: Item?, end: Item?) -> Set<Item>,
): (Item, ItemIntent) -> Unit {
    // Tracks the anchor of a range selection (the last toggled item).
    val anchor = remember { mutableStateOf<Item?>(null) }
    val activate by rememberUpdatedState(onActivate)
    val getRange by rememberUpdatedState(getItemsInRange)

    return remember(selection) {
        { item, intent ->
            when (intent) {
                ItemIntent.Toggle -> {
                    // Anchor is the last toggled item.
                    anchor.value = item
                    selection.toggle(item, SelectionMode.Multi)
                }
                ItemIntent.Activate -> {
                    activate(item)
                }
                ItemIntent.SingleSelect -> {
                    // Anchor is the last toggled item.
                    anchor.value = item
                    selection.toggle(item, SelectionMode.Single)
                }
                ItemIntent.MoveAnchorWithoutSelecting -> {
                    // Update anchor to newly focused item without altering selection.
                    anchor.value = item
                }
                ItemIntent.ClearAndRangeSelect,
                ItemIntent.RangeSelect -> {
                    val anchorItem = anchor.value
                    // Resolve the items between the anchor and the clicked item, falling back to
                    // the clicked item if no valid range could be computed.
                    var newRange = getRange(anchorItem, item).ifEmpty { setOf(item) }
                    if (anchorItem != null && !selection.isSelected(anchorItem)) {
                        // If the anchor was toggled off, exclude it from the range selection.
                        newRange -= anchorItem
                    }

                    if (anchorItem == null) {
                        // When no anchor exists, set the clicked item as the anchor for subsequent
                        // range selections.
                        anchor.value = item
                    }

                    // Only add items in the new range that are not already selected.
                    val toAdd = newRange - selection.state.value.items
                    val toRemove =
                        if (intent == ItemIntent.ClearAndRangeSelect) {
                            // Clear any previously selected items outside of the new range.
                            selection.state.value.items - newRange
                        } else {
                            // Keep previous selection on ItemIntent.RangeSelect.
                            emptySet()
                        }

                    selection.update(toAdd = toAdd, toRemove = toRemove, mode = SelectionMode.Multi)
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

/**
 * Returns a linear subset of [items] between [start] and [end] inclusive. If [start] is null, the
 * range begins at the first element in [items]. Returns an empty set if [items] is empty or if
 * [end] is null or not found in [items].
 */
fun getLinearRange(items: List<Item>, start: Item?, end: Item?): Set<Item> {
    if (items.isEmpty() || end == null) {
        return emptySet()
    }
    // Default to the first item when start is null.
    val effectiveStart = start ?: items.first()
    var startIndex = -1
    var endIndex = -1

    for (i in items.indices) {
        val id = items[i].id
        if (startIndex == -1 && id == effectiveStart.id) startIndex = i
        if (endIndex == -1 && id == end.id) endIndex = i
        if (startIndex != -1 && endIndex != -1) break
    }

    if (startIndex == -1 || endIndex == -1) {
        // TODO(b/530781003): Handle range selection across pagination boundaries when start or end
        //  is outside the loaded snapshot.
        return emptySet()
    }
    // Support selecting both downwards and upwards in the list.
    val minIndex = minOf(startIndex, endIndex)
    val maxIndex = maxOf(startIndex, endIndex)
    return items.subList(minIndex, maxIndex + 1).toSet()
}
