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
     * Explicit activation of the item (e.g., mouse double-click). This always triggers the layout
     * action handler regardless of the current selection state.
     */
    data object Activate : ItemIntent

    /** Toggles selection of this item. */
    data object Toggle : ItemIntent

    /** Selects only this item, replacing any existing selection (e.g. mouse single-click). */
    data object SingleSelect : ItemIntent

    /**
     * Range selection from the anchor (the last item selected via a single or toggle selection) to
     * this item (e.g. Ctrl+Shift+Click). Selects all items in the range without deselecting
     * previously selected items outside the range.
     */
    data object RangeSelect : ItemIntent

    /**
     * Range selection from the anchor (the last item selected via a single or toggle selection) to
     * this item (e.g. Shift+Click). Selects all items in the range, deselecting previously selected
     * items outside the range.
     */
    data object ClearAndRangeSelect : ItemIntent

    /**
     * Sets this newly focused item as the anchor for subsequent range selections without altering
     * the selection state of any item (e.g. when navigating via Ctrl+Arrow).
     */
    data object MoveAnchorWithoutSelecting : ItemIntent
}
