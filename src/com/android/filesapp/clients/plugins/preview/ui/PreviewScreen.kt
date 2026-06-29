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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * A full-screen overlay that displays selected media items in a swipeable horizontal pager.
 *
 * It constrains the preview to the screen bounds, adapting responsively to different device heights.
 *
 * @param viewModel the preview state manager.
 * @param modifier the modifier to be applied to the root full-screen layout.
 */
@Composable
fun PreviewScreen(viewModel: PreviewViewModel = obtainViewModel(), modifier: Modifier = Modifier) {
    val items = viewModel.previewItems
    val pagerState = rememberPagerState(pageCount = { items.size })

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        // The pager uses wrapContentSize(Alignment.Center) to center itself within the full-screen
        HorizontalPager(
            state = pagerState,
            modifier =
                Modifier.wrapContentSize(Alignment.Center)
                    .sizeIn(
                        maxWidth = MaterialTheme.sizes.overlayMaxWidth,
                        maxHeight = MaterialTheme.sizes.overlayMaxHeight
                    )
                    .fillMaxSize(),
        ) { page ->
            val item = items[page]
            val fileName = item.displayName
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
