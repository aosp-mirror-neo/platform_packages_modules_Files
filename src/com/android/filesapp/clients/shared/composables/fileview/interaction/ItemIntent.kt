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
 * file grid.
 *
 * These intents are an internal implementation detail and are NOT to be leaked outside the list or
 * grid component. They allow rows or grid items to emit high-level signals (e.g.,
 * [ToggleOrActivate]) which the
 * [com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList] or file
 * grid then translates into either internal selection updates or external layout action handlers.
 */
sealed interface ItemIntent {
    /**
     * Primary action for the item (e.g., tap). This is conditionally mapped by the list to either
     * selection toggle or layout action handlers.
     */
    data object ToggleOrActivate : ItemIntent

    /**
     * Explicit activation of the item (e.g., mouse double-click). This always triggers the layout
     * action handler regardless of the current selection state.
     */
    data object Activate : ItemIntent

    /** Add or remove this item from the range (checked) selection. */
    data object RangeToggle : ItemIntent

    /**
     * Deselect all others and select only this item (i.e., mouse single-click). This is a
     * mouse-only intent.
     */
    data object SingleSelect : ItemIntent
}
