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
 * Defines the selection rendering state for a single row in the file list or a single item in the
 * file grid.
 *
 * This enum allows the UI to distinguish between different types of selection visuals (e.g. a
 * checkbox vs a background highlight) while remaining agnostic of the underlying multi-select logic
 * and selection modes.
 */
enum class ItemSelectionState {
    /**
     * The item is selected and should be rendered with a background highlight. This typically
     * corresponds to passive selection (e.g. mouse single click).
     */
    Highlighted,

    /**
     * The item is selected and should be rendered with a checked state (e.g. a visible checkbox).
     * This typically corresponds to active multi-select mode.
     */
    CheckSelect,

    /** The item is not currently selected. */
    None,
}
