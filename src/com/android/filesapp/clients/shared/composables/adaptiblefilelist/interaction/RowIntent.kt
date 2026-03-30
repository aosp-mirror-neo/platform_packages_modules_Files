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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction

/**
 * Defines domain specific intents that are emitted from rows in the file list. The file list will
 * map raw gesture events to the intent (e.g. a mouse double click will become a RowIntent.Activate)
 * which the wrapper can then simply listen to the RowIntent instead of mapping raw events.
 */
sealed interface RowIntent {
    // Opens a file or navigates into a directory / root.
    data object Activate : RowIntent

    // Add or remove this item from the range (checked) selection.
    data object RangeToggle : RowIntent

    // Deselect all others and select only this item (i.e. no checked selection).
    // This is a mouse only intent.
    data object SingleSelect : RowIntent
}
