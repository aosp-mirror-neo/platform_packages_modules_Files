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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing

/**
 * Top app bar component for the desktop media preview overlay.
 *
 * Displays back navigation, file title text, item pagination controls (previous/next), and action
 * buttons (open in new window, file info). All colors adhere strictly to
 * [MaterialTheme.colorScheme] tokens.
 *
 * @param title The file display name to show in the bar.
 * @param onNavigationClick Callback invoked when the back navigation button is clicked.
 * @param onPreviousClick Callback invoked to navigate to the previous media item.
 * @param onNextClick Callback invoked to navigate to the next media item.
 * @param isPreviousEnabled Whether the previous item button is enabled.
 * @param isNextEnabled Whether the next item button is enabled.
 * @param modifier Optional [Modifier] for the app bar layout container.
 * @param onOpenInNewClick Callback invoked when the open in new window button is clicked.
 * @param onInfoClick Callback invoked when the file info button is clicked.
 */
@Composable
fun DesktopPreviewTopAppBar(
    title: String,
    onNavigationClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    isPreviousEnabled: Boolean,
    isNextEnabled: Boolean,
    modifier: Modifier = Modifier,
    onOpenInNewClick: () -> Unit = {},
    onInfoClick: () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(MaterialTheme.sizes.large2)
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                .padding(
                    start = MaterialTheme.spacing.extraSmall4,
                    end = MaterialTheme.spacing.extraSmall4,
                    bottom = MaterialTheme.spacing.extraSmall4,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall2),
    ) {
        // Title block: Back button + Title text
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall6),
        ) {
            IconButton(
                onClick = onNavigationClick,
                modifier = Modifier.size(MaterialTheme.sizes.medium4),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(MaterialTheme.sizes.small3),
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Action Buttons: Previous, Next, Open in New, Info
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall2),
        ) {
            // Previous button
            IconButton(
                onClick = onPreviousClick,
                enabled = isPreviousEnabled,
                modifier = Modifier.size(MaterialTheme.sizes.medium4),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.preview_previous),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(MaterialTheme.sizes.small3),
                )
            }

            // Next button
            IconButton(
                onClick = onNextClick,
                enabled = isNextEnabled,
                modifier = Modifier.size(MaterialTheme.sizes.medium4),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.preview_next),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(MaterialTheme.sizes.small3),
                )
            }

            // Open in new window (Standard)
            IconButton(
                onClick = onOpenInNewClick,
                modifier = Modifier.size(MaterialTheme.sizes.medium4),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.preview_open_in_new),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(MaterialTheme.sizes.small3),
                )
            }

            // Info (Standard)
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier.size(MaterialTheme.sizes.medium4),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.preview_info),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(MaterialTheme.sizes.small3),
                )
            }
        }
    }
}
