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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import com.android.filesapp.clients.shared.composables.fileview.ItemSelectionState
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.shared.Item

/**
 * ListItemScope provides the necessary context and actions for rendering a single item within the
 * [AdaptableFileList].
 *
 * This scope abstracts away the complex selection and interaction logic, providing the item itself,
 * its current selection state, and a way to emit high-level [ItemIntent] signals.
 */
@Stable
interface ListItemScope {
    /** The item being rendered. */
    val item: Item

    /** The current selection visual state for this item. */
    val selectionState: State<ItemSelectionState>

    /** True if this is the first item in the list. */
    val isFirst: Boolean

    /** True if this is the last item in the list. */
    val isLast: Boolean

    /** Emits a [ItemIntent] signal from this item. */
    val onIntent: (ItemIntent) -> Unit
}
