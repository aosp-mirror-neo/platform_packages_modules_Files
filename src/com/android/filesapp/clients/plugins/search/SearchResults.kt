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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.rememberResponsiveFileListLayout
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * The main content screen for Route.Search. Displays filters and search results below the
 * TopAppBar.
 */
@Composable
fun SearchResults(viewModel: SearchViewModel = obtainViewModel()) {
    val showFilters by viewModel.showFilters.collectAsStateWithLifecycle()
    val spacing = MaterialTheme.spacing

    Column(modifier = Modifier.fillMaxSize()) {
        if (showFilters) {
            SearchFilterChips(
                onLocationClick = { /* TODO(b/530869796): Implement location dropdown. */ },
                onTypeClick = { /* TODO(b/530869796): Implement type dropdown. */ },
                onModifiedClick = { /* TODO(b/530869796): Implement modified dropdown. */ },
                modifier = Modifier.padding(vertical = spacing.extraSmall4),
            )
        }

        val layout =
            rememberResponsiveFileListLayout(
                onActivate = { /* TODO(b/530869956): Respond to activation. */ }
            )
        AdaptableFileList(
            state = ItemsState(viewModel.searchResults),
            layout = layout,
            modifier = Modifier.weight(1f),
        )
    }
}
