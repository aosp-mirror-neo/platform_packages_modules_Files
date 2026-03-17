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

package com.android.filesapp.clients.shared.composables

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.files.ViewMode

/** ViewModeIcon shows a toggleable ViewMode icon. [onViewModeChanged] should toggle [viewMode]. */
@Composable
fun ViewModeIcon(viewMode: ViewMode, onViewModeChanged: (ViewMode) -> Unit) {
    IconButton(
        onClick = {
            onViewModeChanged(
                when (viewMode) {
                    ViewMode.List -> ViewMode.Grid
                    ViewMode.Grid -> ViewMode.List
                }
            )
        }
    ) {
        val icon =
            when (viewMode) {
                ViewMode.List -> Icons.Outlined.GridView
                ViewMode.Grid -> Icons.AutoMirrored.Outlined.ViewList
            }
        val contentDescription =
            stringResource(
                when (viewMode) {
                    ViewMode.List -> R.string.switch_to_grid_view
                    ViewMode.Grid -> R.string.switch_to_list_view
                }
            )
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}
