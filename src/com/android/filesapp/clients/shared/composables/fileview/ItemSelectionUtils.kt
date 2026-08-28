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
import androidx.compose.runtime.MutableState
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
 * Creates and remembers an intent handler that maps [ItemIntent]s to either [Selection] state
 * updates or layout action callbacks, while updating the [NavigationState].
 */
@Composable
fun rememberItemIntentHandler(
    selection: Selection<Item>,
    navigationState: MutableState<NavigationState>,
    onActivate: (Item) -> Unit,
    items: List<Item> = emptyList(),
): (Item, ItemIntent) -> Unit {
    val activate by rememberUpdatedState(onActivate)
    val currentItems by rememberUpdatedState(items)

    return remember(selection, navigationState) {
        { item, intent ->
            when (intent) {
                ItemIntent.ClearFocusRing -> {
                    // Clearing the focus ring does not alter selection or change the active lead or
                    // anchor.
                    navigationState.value = navigationState.value.copy(showLeadFocusRing = false)
                }
                ItemIntent.Toggle -> {
                    selection.toggle(item, SelectionMode.Multi)
                    val currentState = navigationState.value
                    // An active multi-item range selection exists when anchor != lead. An item is
                    // inside the range if it lies between the bookends and is not the anchor
                    // itself.
                    val isInsideRange =
                        currentState.anchor != currentState.lead &&
                            item.id != currentState.anchor &&
                            isItemInRange(
                                currentItems,
                                currentState.anchor,
                                currentState.lead,
                                item.id,
                            )
                    if (isInsideRange) {
                        // Preserve the existing anchor and its deselection state when toggling a
                        // different item inside the active multi-item range selection.
                        navigationState.value =
                            currentState.copy(lead = item.id, showLeadFocusRing = false)
                    } else {
                        // Toggling the anchor or an item outside the range sets this item as the
                        // new anchor and marks it deselected if it was toggled off.
                        navigationState.value =
                            NavigationState(
                                lead = item.id,
                                anchor = item.id,
                                isAnchorDeselected = !selection.isSelected(item),
                                showLeadFocusRing = false,
                            )
                    }
                }
                ItemIntent.Activate -> {
                    activate(item)
                }
                ItemIntent.ActivateSelection -> {
                    // Activate the most recently selected item in the active selection, or do
                    // nothing if no items are selected.
                    selection.state.value.items.lastOrNull()?.let { activate(it) }
                }
                ItemIntent.SingleSelect -> {
                    selection.toggle(item, SelectionMode.Single)
                    navigationState.value =
                        NavigationState(lead = item.id, anchor = item.id, showLeadFocusRing = false)
                }
                ItemIntent.MoveAnchorWithoutSelecting -> {
                    navigationState.value =
                        NavigationState(lead = item.id, anchor = item.id, showLeadFocusRing = true)
                }
                ItemIntent.ClearAndRangeSelect,
                is ItemIntent.RangeSelect -> {
                    val currentState = navigationState.value
                    // Resolve the items between the anchor and this item, falling back to this item
                    // if no valid range could be computed.
                    var newRange =
                        getLinearRange(currentItems, currentState.anchor, item.id).ifEmpty {
                            setOf(item)
                        }
                    currentState.anchor?.let { anchorId ->
                        if (currentState.isAnchorDeselected) {
                            // If the anchor was toggled off, exclude it from the range selection.
                            newRange = newRange.filterNot { it.id == anchorId }.toSet()
                        }
                    }

                    val newAnchor = currentState.anchor ?: item.id
                    val showFocusRing = intent is ItemIntent.RangeSelect && intent.withFocusRing
                    navigationState.value =
                        currentState.copy(
                            lead = item.id,
                            anchor = newAnchor,
                            showLeadFocusRing = showFocusRing,
                        )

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
 * Connects an item to the selection and navigation state while preventing unnecessary rerenders.
 *
 * Because global selection or navigation updates trigger state changes, derive the specific visual
 * interaction status for an item (including selection highlighting and focus ring visibility) and
 * block unchanged emissions. Observing [NavigationState.lead] and
 * [NavigationState.showLeadFocusRing] ensures Compose only recomposes and redraws the specific
 * items whose selection or focus ring visibility actually changes.
 */
@Composable
fun rememberItemInteractionState(
    itemId: ItemId,
    selection: Selection<Item>,
    navigationState: State<NavigationState>,
    isDesktop: Boolean = LocalAdaptiveProperties.current.isDesktop,
    isEnabled: Boolean = true,
): State<ItemInteractionState> {
    if (!isEnabled) {
        return remember(itemId) { mutableStateOf(ItemInteractionState.Disabled) }
    }
    // Only show a focus ring in desktop mode on the lead item if focus ring visibility is enabled.
    // Changes to NavigationState lead or showLeadFocusRing automatically trigger recomposition and
    // redraw for the affected item(s).
    val showFocusRing =
        isDesktop && navigationState.value.showLeadFocusRing && navigationState.value.lead == itemId
    return remember(itemId, selection, showFocusRing, isDesktop) {
            selection.state
                .map { state ->
                    val isSelected = state.items.any { it.id == itemId }
                    if (isSelected) {
                        ItemInteractionState.Selected(
                            showCheckbox = state.selectionMode == SelectionMode.Multi && !isDesktop,
                            showFocusRing = showFocusRing,
                        )
                    } else {
                        ItemInteractionState.Unselected(showFocusRing = showFocusRing)
                    }
                }
                .distinctUntilChanged()
        }
        .collectAsState(ItemInteractionState.Unselected(showFocusRing = showFocusRing))
}

/**
 * Checks whether [target] is located between [start] and [end] inclusive in [items]. Returns false
 * if [items] is empty or any of [start], [end], or [target] is null or not found in [items].
 */
fun isItemInRange(items: List<Item>, start: ItemId?, end: ItemId?, target: ItemId?): Boolean {
    if (items.isEmpty() || start == null || end == null || target == null) {
        return false
    }
    var startIndex = -1
    var endIndex = -1
    var targetIndex = -1

    // Locate indices in a single pass, exiting early once all required items are found.
    for (i in items.indices) {
        val id = items[i].id
        if (startIndex == -1 && id == start) startIndex = i
        if (endIndex == -1 && id == end) endIndex = i
        if (targetIndex == -1 && id == target) targetIndex = i
        if (startIndex != -1 && endIndex != -1 && targetIndex != -1) break
    }

    if (startIndex == -1 || endIndex == -1 || targetIndex == -1) {
        return false
    }
    return targetIndex in minOf(startIndex, endIndex)..maxOf(startIndex, endIndex)
}

/**
 * Returns a linear subset of [items] between [start] and [end] inclusive. If [start] is null, the
 * range begins at the first element in [items]. Returns an empty set if [items] is empty or if
 * [end] is null or not found in [items].
 */
fun getLinearRange(items: List<Item>, start: ItemId?, end: ItemId?): Set<Item> {
    if (items.isEmpty() || end == null) {
        return emptySet()
    }
    // Default to the first item when start is null.
    val effectiveStart = start ?: items.first().id
    var startIndex = -1
    var endIndex = -1

    for (i in items.indices) {
        val id = items[i].id
        if (startIndex == -1 && id == effectiveStart) startIndex = i
        if (endIndex == -1 && id == end) endIndex = i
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
