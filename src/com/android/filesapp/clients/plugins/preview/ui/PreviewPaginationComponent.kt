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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A bottom pagination layout for navigating between file preview items (images, videos, audio,
 * PDFs).
 *
 * Displays chevron navigation arrows flanking animated page dot indicators rendered via
 * [PreviewPaginationDot]. If [pageCount] is 1 or less, this layout automatically hides itself.
 *
 * @param pageCount The total number of files being previewed. If 1 or less, the component hides.
 * @param pageIndex The zero-based index of the currently active file.
 * @param onPageSelected Callback invoked when a page dot or navigation arrow is selected.
 * @param modifier Optional [Modifier] for adjusting the pagination container layout.
 * @param isPreviousEnabled Whether the previous page arrow is enabled. Defaults to `pageIndex > 0`.
 * @param isNextEnabled Whether the next page arrow is enabled. Defaults to `pageIndex < pageCount -
 *   1`.
 */
@Composable
fun PreviewPaginationComponent(
    pageCount: Int,
    pageIndex: Int,
    onPageSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isPreviousEnabled: Boolean = pageIndex > 0,
    isNextEnabled: Boolean = pageIndex < pageCount - 1,
) {
    if (pageCount <= 1) return

    val isPrevActive = isPreviousEnabled && pageIndex > 0
    val isNextActive = isNextEnabled && pageIndex < pageCount - 1

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(MaterialTheme.sizes.medium4)
                .padding(horizontal = MaterialTheme.spacing.small4),
    ) {
        IconButton(onClick = { onPageSelected(pageIndex - 1) }, enabled = isPrevActive) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                contentDescription = stringResource(R.string.previous_page),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until pageCount) {
                PreviewPaginationDot(isActive = i == pageIndex, onClick = { onPageSelected(i) })
            }
        }

        IconButton(onClick = { onPageSelected(pageIndex + 1) }, enabled = isNextActive) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                contentDescription = stringResource(R.string.next_page),
            )
        }
    }
}
