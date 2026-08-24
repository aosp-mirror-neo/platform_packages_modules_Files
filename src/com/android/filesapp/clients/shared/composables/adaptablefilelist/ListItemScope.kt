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
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.shared.Item

/**
 * ListItemScope provides the necessary context and actions for rendering a single item within the
 * [AdaptableFileList].
 *
 * This scope abstracts away the complex selection and interaction logic, providing the item itself,
 * its current visual interaction state, and a way to emit high-level [ItemIntent] signals.
 */
@Stable
interface ListItemScope {
    /** The item being rendered. */
    val item: Item

    /** The current visual interaction state for this item. */
    val interactionState: State<ItemInteractionState>

    /** True if we need to hide the bottom divider for this item. */
    val hideBottomDivider: Boolean

    /** Emits a [ItemIntent] signal from this item. */
    val onIntent: (ItemIntent) -> Unit
}
