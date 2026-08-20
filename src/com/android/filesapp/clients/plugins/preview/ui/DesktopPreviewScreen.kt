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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * Renders the top-level desktop preview overlay.
 *
 * @param viewModel The [PreviewViewModel] managing preview state and navigation.
 * @param modifier Optional [Modifier] for the container layout.
 * @param onInfoClick Callback invoked when the file info action is triggered.
 */
@Composable
fun DesktopPreviewScreen(
    viewModel: PreviewViewModel = obtainViewModel(),
    modifier: Modifier = Modifier,
    onInfoClick: () -> Unit = {},
) {
    val items by viewModel.previewItems.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { items.size })
    var isSideSheetOpen by rememberSaveable { mutableStateOf(false) }

    val currentItem = items.getOrNull(pagerState.currentPage)
    val currentTitle = currentItem?.displayName.orEmpty()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(MaterialTheme.radii.large3)
                )
    ) {
        DesktopPreviewTopAppBar(
            title = currentTitle,
            onNavigationClick = viewModel::dismiss,
            onInfoClick = {
                isSideSheetOpen = !isSideSheetOpen
                onInfoClick()
            },
        )

        Row(modifier = Modifier.weight(1f)) {
            PreviewMediaPager(
                items = items,
                pagerState = pagerState,
                modifier = Modifier.weight(1f),
            )

            AnimatedVisibility(
                visible = isSideSheetOpen,
                enter =
                    slideInHorizontally { it } +
                        fadeIn() +
                        expandHorizontally(expandFrom = Alignment.End),
                exit =
                    slideOutHorizontally { it } +
                        fadeOut() +
                        shrinkHorizontally(shrinkTowards = Alignment.End),
            ) {
                DesktopPreviewSideSheet(item = currentItem, onClose = { isSideSheetOpen = false })
            }
        }
    }
}
