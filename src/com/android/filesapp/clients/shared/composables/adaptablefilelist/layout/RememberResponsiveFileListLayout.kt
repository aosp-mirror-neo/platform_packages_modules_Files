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

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactLayout
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Item

/**
 * Remembers and returns a [Layout] based on the current window size class.
 *
 * This factory function centralizes the logic for choosing between [ColumnLayout] (for expanded
 * screens) and [CompactLayout] (for smaller screens), ensuring consistent layout behavior across
 * different screens.
 */
@Composable
fun rememberResponsiveFileListLayout(
    onActivate: (Item) -> Unit,
    onColumnHeaderClicked: (Column) -> Unit = {},
): Layout {
    val windowSizeClass = LocalAdaptiveProperties.current.windowSizeClass
    val currentOnActivate by rememberUpdatedState(onActivate)
    val currentOnColumnHeaderClicked by rememberUpdatedState(onColumnHeaderClicked)

    val widthSizeClass = windowSizeClass.widthSizeClass
    return remember(widthSizeClass) {
        if (widthSizeClass == WindowWidthSizeClass.Expanded) {
            ColumnLayout(
                onActivate = { currentOnActivate(it) },
                onColumnHeaderClicked = { currentOnColumnHeaderClicked(it) },
            )
        } else {
            CompactLayout(onActivate = { currentOnActivate(it) })
        }
    }
}
