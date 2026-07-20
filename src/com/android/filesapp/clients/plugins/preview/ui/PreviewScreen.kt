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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.ui.obtainViewModel
import kotlinx.coroutines.launch

/**
 * A full-screen pager that displays previews of selected files.
 *
 * It constrains the preview to the screen bounds, adapting responsively to different device
 * heights. Renders a [HorizontalPager] and delegates media rendering to [UniversalMediaRenderer].
 * Integrates [PreviewPaginationComponent] to display dot indicators and navigation arrows when
 * multiple files are being previewed.
 *
 * @param viewModel The [PreviewViewModel] managing the state for this screen.
 * @param modifier The [Modifier] to apply to the screen's layout container.
 */
@Composable
fun PreviewScreen(viewModel: PreviewViewModel = obtainViewModel(), modifier: Modifier = Modifier) {
    val items = viewModel.previewItems
    val pagerState = rememberPagerState(pageCount = { items.size })
    val coroutineScope = rememberCoroutineScope()
    val localSelection by viewModel.localSelection.collectAsStateWithLifecycle()

    val currentTitle = items.getOrNull(pagerState.currentPage)?.displayName.orEmpty()

    Scaffold(
        topBar = {
            PreviewTopAppBar(title = currentTitle, onNavigationClick = { viewModel.dismiss() })
        },
        bottomBar = {
            PreviewPaginationComponent(
                pageCount = pagerState.pageCount,
                pageIndex = pagerState.currentPage,
                onPageSelected = { page ->
                    coroutineScope.launch { pagerState.animateScrollToPage(page) }
                },
            )
        },
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) { page ->
            val item = items[page]
            val isChecked = localSelection.contains(item)
            Box(modifier = Modifier.fillMaxSize()) {
                UniversalMediaRenderer(file = item)
                MediaSelectionCheckbox(
                    isChecked = isChecked,
                    onCheckedChange = { viewModel.toggleSelection(item) },
                    modifier =
                        Modifier.align(Alignment.TopStart).padding(MaterialTheme.sizes.extraSmall3),
                )
            }
        }
    }
}
