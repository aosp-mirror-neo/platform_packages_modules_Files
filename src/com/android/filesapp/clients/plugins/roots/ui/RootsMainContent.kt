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

package com.android.filesapp.clients.plugins.roots.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.roots.RootsViewModel
import com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.rememberResponsiveFileListLayout
import com.android.filesapp.clients.shared.composables.fileview.EmptyDirectoryView
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * A composable that displays the list of available storage roots in the main content area.
 *
 * This component uses [AdaptableFileList] powered by [RootsViewModel] to render the roots list and
 * handles item activation by navigating to the selected root's directory route.
 *
 * Note: this is only used in Mobile layout for now.
 */
@Composable
fun RootsMainContent(modifier: Modifier = Modifier, viewModel: RootsViewModel = obtainViewModel()) {
    val pagingItems = viewModel.itemsState.items.collectAsLazyPagingItems()

    when {
        pagingItems.loadState.refresh is LoadState.Loading && pagingItems.itemCount == 0 -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        pagingItems.loadState.refresh is LoadState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.file_list_failed_loading_files))
            }
        }

        pagingItems.itemCount == 0 -> {
            EmptyDirectoryView(modifier = modifier)
        }

        else -> {
            val layout =
                rememberResponsiveFileListLayout(
                    onActivate = { item -> viewModel.navigateToRoot(item) }
                )
            AdaptableFileList(pagingItems = pagingItems, layout = layout, modifier = modifier)
        }
    }
}
