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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.icuMessageResource

/**
 * A bar displaying current file selection status (e.g., "4 out of 5 files selected" or "No file
 * selected").
 *
 * @param text The formatted status message to display.
 * @param modifier The [Modifier] applied to the layout container.
 */
@Composable
fun SelectionStatusBar(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(MaterialTheme.sizes.medium3)
                .background(MaterialTheme.colorScheme.surface)
                .padding(
                    horizontal = MaterialTheme.spacing.small4,
                    vertical = MaterialTheme.spacing.extraSmall2,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Displays the preview selection status bar reactively based on [selectedCount] and [totalCount].
 *
 * Formats and shows the item count message ("X out of Y files selected"), or "No file selected"
 * when [selectedCount] is zero.
 *
 * @param selectedCount The number of items currently selected.
 * @param totalCount The total number of items available in preview.
 * @param modifier The [Modifier] applied to the layout container.
 */
@Composable
fun ReactiveSelectionStatusBar(selectedCount: Int, totalCount: Int, modifier: Modifier = Modifier) {
    val text =
        if (selectedCount == 0) {
            stringResource(R.string.preview_no_file_selected)
        } else {
            icuMessageResource(
                R.string.preview_selection_status_format,
                mapOf("selected" to selectedCount, "total" to totalCount),
            )
        }

    SelectionStatusBar(text = text, modifier = modifier)
}
