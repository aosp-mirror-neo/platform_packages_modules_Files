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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.Layout
import com.android.filesapp.shared.Item

/**
 * CompactLayout defines how to transform backend items into a dense, compact list. It leverages the
 * slot-based system to render rows while remaining agnostic of the underlying data source.
 */
@Stable
class CompactLayout(override val onActivate: (Item) -> Unit = {}) : Layout {
    @Composable
    override fun ListItemScope.ItemContent() {
        CompactRow()
    }
}
