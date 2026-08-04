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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel
import kotlinx.coroutines.launch

/**
 * Renders a full-bleed [PreviewMediaPager] overlaid with a top app bar ([DesktopPreviewTopAppBar])
 * containing back navigation, current file title, page navigation controls, and action buttons.
 *
 * @param viewModel The [PreviewViewModel] managing preview state and navigation.
 * @param modifier Optional [Modifier] for the container layout.
 * @param onOpenInNewClick Callback invoked when the open in new window action is triggered.
 * @param onInfoClick Callback invoked when the file info action is triggered.
 */
@Composable
fun DesktopPreviewScreen(
    viewModel: PreviewViewModel = obtainViewModel(),
    modifier: Modifier = Modifier,
    onOpenInNewClick: () -> Unit = {},
    onInfoClick: () -> Unit = {},
) {
    val items by viewModel.previewItems.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()

    val currentTitle = items.getOrNull(pagerState.currentPage)?.displayName.orEmpty()
    val isPreviousEnabled = pagerState.currentPage > 0
    val isNextEnabled = pagerState.currentPage < items.size - 1

    Box(modifier = modifier.fillMaxSize()) {
        PreviewMediaPager(items = items, pagerState = pagerState)

        DesktopPreviewTopAppBar(
            title = currentTitle,
            onNavigationClick = viewModel::dismiss,
            onPreviousClick = {
                if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                }
            },
            onNextClick = {
                if (pagerState.currentPage < items.size - 1) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            isPreviousEnabled = isPreviousEnabled,
            isNextEnabled = isNextEnabled,
            onOpenInNewClick = onOpenInNewClick,
            onInfoClick = onInfoClick,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
