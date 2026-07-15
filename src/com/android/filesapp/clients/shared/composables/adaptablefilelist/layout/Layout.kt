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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.layout

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.shared.Item

/**
 * Layout defines the visual structure and interaction behavior for the
 * [com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList].
 *
 * Implementations of this interface provide slots for rendering the list header and individual item
 * content, as well as handling item activation.
 */
interface Layout {
    /**
     * Renders the header for the list. This is called once and is typically used for column headers
     * or other static top-of-list content.
     */
    fun LazyListScope.Header() {}

    /** Renders the content for a single item. This is called for each item in the list. */
    @Composable fun ListItemScope.ItemContent()

    /** Called when an item is activated (e.g., via tap or double-click). */
    val onActivate: (Item) -> Unit
}
