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

package com.android.filesapp.clients.plugins.directory.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.rememberResponsiveFileListLayout
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.shared.ViewMode.List
import com.android.filesapp.shared.ViewMode.Grid
import androidx.compose.material3.Text

/**
 * DirectoryScreen renders files and directories using the [AdaptableFileList]. [DirectoryViewModel]
 * is responsible for loading the items to be displayed.
 */
@Composable
fun DirectoryScreen(viewModel: DirectoryViewModel = obtainViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout =
        rememberResponsiveFileListLayout(
            onActivate = viewModel::onActivate,
            onColumnHeaderClicked = viewModel::updateSort,
        )
    when (uiState.viewMode) {
        List -> AdaptableFileList(state = uiState.itemsState, layout = layout)
        Grid -> Text("Grid mode")
    }
}
