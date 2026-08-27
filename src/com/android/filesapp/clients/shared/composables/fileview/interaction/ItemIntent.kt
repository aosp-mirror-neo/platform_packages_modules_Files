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

package com.android.filesapp.clients.shared.composables.fileview.interaction

/**
 * Defines internal intents that are emitted from rows or grid items within the
 * [com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList] or
 * [com.android.filesapp.clients.shared.composables.filegrid.FileGrid].
 *
 * These intents are an internal implementation detail and are NOT to be leaked outside the list or
 * grid component. They allow rows or grid items to emit high-level signals (e.g., [Activate]) which
 * the [com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList] or
 * [com.android.filesapp.clients.shared.composables.filegrid.FileGrid] then translates into either
 * internal selection updates or external layout action handlers.
 */
sealed interface ItemIntent {
    /**
     * Explicit activation of an item (e.g., touch tap when no selection is active, or mouse
     * double-click).
     */
    data object Activate : ItemIntent

    /**
     * Activation of the active selection (e.g., Enter key press). Activates the last selected item
     * in the active selection, or does nothing if no items are selected.
     */
    data object ActivateSelection : ItemIntent

    /**
     * Toggles the selection state of this item between selected and unselected (e.g. Ctrl+Click or
     * checkbox tap). Updates the lead to this item and establishes it as the new anchor, unless
     * toggling a different item inside an active multi-item range selection where the existing
     * anchor is preserved.
     */
    data object Toggle : ItemIntent

    /**
     * Selects only this item, replacing any existing selection (e.g. mouse single-click or plain
     * Arrow navigation). Updates both the anchor and lead to this item.
     */
    data object SingleSelect : ItemIntent

    /**
     * Range selects from the anchor to this item (e.g. Shift+Arrow or Ctrl+Shift+Click), preserving
     * any existing selection outside the range. If the anchor was set by a toggle off, it is
     * excluded from the range selection. Updates the lead to this item.
     *
     * @param withFocusRing Whether the lead item should display an active focus ring (e.g.
     *   Shift+Arrow).
     */
    data class RangeSelect(val withFocusRing: Boolean = false) : ItemIntent

    /**
     * Range selects from the anchor to this item (e.g. Shift+Click), replacing any existing
     * selection outside the range. If the anchor was set by a toggle off, it is excluded from the
     * range selection. Updates the lead to this item.
     */
    data object ClearAndRangeSelect : ItemIntent

    /**
     * Sets this newly focused item as the anchor and lead for subsequent range selections without
     * altering the selection state of any item (e.g. Ctrl+Arrow). Always shows a focus ring on the
     * lead item.
     */
    data object MoveAnchorWithoutSelecting : ItemIntent

    /**
     * Clears the active focus ring when the item loses focus (e.g. focus moves to another part of
     * the app).
     */
    data object ClearFocusRing : ItemIntent
}
