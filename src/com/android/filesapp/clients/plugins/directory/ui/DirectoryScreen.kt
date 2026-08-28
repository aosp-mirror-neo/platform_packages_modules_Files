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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.rememberResponsiveFileListLayout
import com.android.filesapp.clients.shared.composables.filegrid.FileGrid
import com.android.filesapp.clients.shared.composables.fileview.EmptyDirectoryView
import com.android.filesapp.clients.shared.composables.fileview.isItemEnabledForMimeTypes
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.shared.ViewMode.Grid

/**
 * DirectoryScreen renders files and directories using the [AdaptableFileList] or [FileGrid]
 * depending on the view mode. [DirectoryViewModel] is responsible for loading the items to be
 * displayed.
 */
@Composable
fun DirectoryScreen(viewModel: DirectoryViewModel = obtainViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDesktop = LocalAdaptiveProperties.current.isDesktop
    val pagingItems = uiState.itemsState.items.collectAsLazyPagingItems()
    val mimeTypes = LocalRuntimeConfiguration.current.mimeTypes

    Column {
        // On Desktop breadcrumb sits at the bottom, we need `weight=1f` for the list to fill the
        // remaining vertical space above the breadcrumb. On Mobile, breadcrumb is not displayed,
        // we just need the list to wrap its content.
        val boxModifier = if (isDesktop) Modifier.weight(1f) else Modifier
        Box(modifier = boxModifier) {
            when {
                pagingItems.loadState.refresh is LoadState.Loading &&
                    pagingItems.itemCount == 0 -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                pagingItems.loadState.refresh is LoadState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.file_list_failed_loading_files))
                    }
                }

                pagingItems.itemCount == 0 -> {
                    EmptyDirectoryView()
                }

                uiState.viewMode == Grid && isDesktop -> {
                    FileGrid(
                        pagingItems = pagingItems,
                        onActivate = viewModel::onActivate,
                        isItemEnabled = { item -> item.isItemEnabledForMimeTypes(mimeTypes) },
                    )
                }

                else -> {
                    // Fall back to List layout if it's either in List mode or not desktop.
                    val listLayout =
                        rememberResponsiveFileListLayout(
                            onActivate = viewModel::onActivate,
                            onColumnHeaderClicked = viewModel::updateSort,
                        )
                    AdaptableFileList(
                        pagingItems = pagingItems,
                        layout = listLayout,
                        isItemEnabled = { item -> item.isItemEnabledForMimeTypes(mimeTypes) },
                    )
                }
            }
        }
        if (isDesktop) {
            DirectoryBreadcrumb()
        }
    }
}
