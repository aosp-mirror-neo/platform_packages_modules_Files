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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel
/**
 * A full-screen pager that displays previews of selected files.
 *
 * Renders a [HorizontalPager] and delegates media rendering to [UniversalMediaRenderer].
 *
 * @param viewModel The [PreviewViewModel] managing the state for this screen.
 * @param modifier The [Modifier] to apply to the screen's layout container.
 */
@Composable
fun PreviewScreen(
    viewModel: PreviewViewModel = obtainViewModel(),
    modifier: Modifier = Modifier,
) {
    val items = viewModel.previewItems
    val pagerState = rememberPagerState(pageCount = { items.size })

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            UniversalMediaRenderer(
                file = item,
            )
        }
    }
}
