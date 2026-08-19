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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.ui.obtainViewModel
import kotlinx.coroutines.launch

/**
 * A full-screen preview screen for viewing and selecting files.
 *
 * Provides interactive media swipe navigation, page dot indicators, and real-time selection status.
 *
 * @param viewModel The [PreviewViewModel] managing preview items and selection state.
 * @param modifier The [Modifier] applied to the root layout container.
 */
@Composable
fun PreviewScreen(viewModel: PreviewViewModel = obtainViewModel(), modifier: Modifier = Modifier) {
    val items by viewModel.previewItems.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { items.size })
    val coroutineScope = rememberCoroutineScope()
    val activeSelection by viewModel.activeSelection.collectAsStateWithLifecycle()
    val activeItem = items.getOrNull(pagerState.currentPage)
    val currentTitle = activeItem?.displayName.orEmpty()
    var metadataExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            PreviewTopAppBar(title = currentTitle, onNavigationClick = { viewModel.dismiss() })
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                PreviewPaginationComponent(
                    pageCount = pagerState.pageCount,
                    pageIndex = pagerState.currentPage,
                    onPageSelected = { page ->
                        coroutineScope.launch { pagerState.animateScrollToPage(page) }
                    },
                )
                ReactiveSelectionStatusBar(
                    selectedCount = activeSelection.size,
                    totalCount = items.size,
                )
            }
        },
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PreviewMediaPager(
                items = items,
                pagerState = pagerState,
                itemOverlay = { item ->
                    MediaSelectionCheckbox(
                        isChecked = activeSelection.contains(item),
                        onCheckedChange = { viewModel.toggleSelection(item) },
                        modifier =
                            Modifier.align(Alignment.TopStart)
                                .padding(MaterialTheme.sizes.extraSmall3),
                    )
                },
            )
            if (activeItem != null) {
                MetadataOverlay(
                    activeItem = activeItem,
                    expanded = metadataExpanded,
                    onExpandedChange = { metadataExpanded = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
