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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.composables.FilesGridLayout
import com.android.filesapp.clients.shared.composables.FilesListLayout
import com.android.filesapp.clients.shared.files.ViewMode

/**
 * DirectoryScreen renders files and directories. Depending on the [ViewMode], it uses
 * [FilesListLayout] or [FilesGridLayout] to display the files. [DirectoryViewModel] is responsible
 * for loading [Item]s to be displayed and syncing [ViewMode] state between [DirectoryScreen] and
 * [ViewModeAction].
 */
@Composable
fun DirectoryScreen(viewModel: DirectoryViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.viewMode == ViewMode.Grid) {
        FilesGridLayout(items = uiState.items, onItemClick = { /* Handle click */ })
    } else {
        FilesListLayout(
            items = uiState.items,
            onItemClick = { /* Handle click */ },
            sortColumn = uiState.sortColumn,
            sortDirection = uiState.sortDirection,
            onHeaderClicked = viewModel::updateSort,
        )
    }
}
