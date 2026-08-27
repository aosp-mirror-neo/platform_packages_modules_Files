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

package com.android.filesapp.clients.plugins.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.rememberResponsiveFileListLayout
import com.android.filesapp.clients.shared.composables.fileview.EmptyDirectoryView
import com.android.filesapp.clients.shared.composables.fileview.isItemEnabledForMimeTypes
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * The main content screen for Route.Search. Displays filters and search results below the
 * TopAppBar.
 */
@Composable
fun SearchResults(viewModel: SearchViewModel = obtainViewModel()) {
    val showFilters by viewModel.showFilters.collectAsStateWithLifecycle()
    val isDesktop = LocalAdaptiveProperties.current.isDesktop
    val spacing = MaterialTheme.spacing
    val pagingItems = viewModel.searchResults.collectAsLazyPagingItems()
    val mimeTypes = LocalRuntimeConfiguration.current.mimeTypes

    val columnModifier = if (isDesktop) Modifier.fillMaxSize() else Modifier
    Column(modifier = columnModifier) {
        if (showFilters) {
            SearchFilterChips(
                onLocationClick = { /* TODO(b/530869796): Implement location dropdown. */ },
                onTypeClick = { /* TODO(b/530869796): Implement type dropdown. */ },
                onModifiedClick = { /* TODO(b/530869796): Implement modified dropdown. */ },
                modifier = Modifier.padding(vertical = spacing.extraSmall4),
            )
        }

        val listModifier = if (isDesktop) Modifier.weight(1f) else Modifier
        when {
            pagingItems.loadState.refresh is LoadState.Loading && pagingItems.itemCount == 0 -> {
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

            else -> {
                val layout = rememberResponsiveFileListLayout(onActivate = viewModel::onActivate)
                AdaptableFileList(
                    pagingItems = pagingItems,
                    layout = layout,
                    modifier = listModifier,
                    isItemEnabled = { item -> item.isItemEnabledForMimeTypes(mimeTypes) },
                )
            }
        }
    }
}
