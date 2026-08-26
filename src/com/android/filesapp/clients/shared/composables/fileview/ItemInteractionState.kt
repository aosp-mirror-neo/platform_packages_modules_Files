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

/**
 * Defines the interaction and presentation state for a single row in the file list or a single item
 * in the file grid.
 *
 * This sealed hierarchy controls both visual styling (such as selection highlights, reduced
 * opacity, checkbox visibility, and focus ring rendering) and how the item responds to user
 * interactions (such as clicks, gestures, focus traversal, and keyboard shortcuts).
 */
sealed interface ItemInteractionState {
    val showFocusRing: Boolean

    /** The item is not currently selected. */
    data class Unselected(override val showFocusRing: Boolean = false) : ItemInteractionState

    /** The item is currently selected. */
    data class Selected(
        val showCheckbox: Boolean = false,
        override val showFocusRing: Boolean = false,
    ) : ItemInteractionState

    /**
     * The item is disabled.
     *
     * It is rendered with reduced opacity and cannot be selected or activated. Disabled items do
     * not gain focus, allowing keyboard navigation to skip directly past them to the next enabled
     * item.
     */
    data object Disabled : ItemInteractionState {
        override val showFocusRing: Boolean = false
    }
}
