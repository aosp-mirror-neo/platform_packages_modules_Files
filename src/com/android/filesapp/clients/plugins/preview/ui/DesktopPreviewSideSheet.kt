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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.formatDate
import com.android.filesapp.clients.shared.composables.fileview.formatSize
import com.android.filesapp.clients.shared.composables.fileview.formatType
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item

private val MEASUREMENT_PREVIEW_SIDE_SHEET_WIDTH = 360.dp

/**
 * A right-side information panel displaying metadata for the currently previewed file layout.
 *
 * It displays essential metadata (such as size, type, and modification date) inside themed
 * rounded containers.
 *
 * @param item The active preview [Item] to display details for.
 * @param onClose Callback invoked when the user dismisses the side sheet.
 * @param modifier Optional [Modifier] for the container layout.
 */
@Composable
fun DesktopPreviewSideSheet(item: Item?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    if (item == null) return
    val currentItem = item

    val outerSheetShape = RoundedCornerShape(MaterialTheme.radii.large1)

    Box(
        modifier =
            modifier
                .width(MEASUREMENT_PREVIEW_SIDE_SHEET_WIDTH)
                .fillMaxHeight()
                .padding(MaterialTheme.spacing.extraSmall4)
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .fillMaxHeight()
                    .clip(outerSheetShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            PreviewHeader(onClose)

            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.small1),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small2),
            ) {
                                item {
                    val typeFormatted =
                        if (currentItem is File) formatType(currentItem.mimeType) else ""
                    val sizeFormatted =
                        if (currentItem is File) formatSize(currentItem.size) else ""
                    val modFormatted = currentItem.lastModifiedMs?.let { formatDate(it) } ?: ""

                    // Cache the parsed item properties to prevent list reallocation
                    val genericInfoItems =
                        remember(currentItem, typeFormatted, sizeFormatted, modFormatted) {
                            buildList {
                                add(InfoRow(R.string.column_description, currentItem.displayName))
                                if (currentItem is File) {
                                    add(InfoRow(R.string.column_type, typeFormatted))
                                    add(InfoRow(R.string.column_size, sizeFormatted))
                                }
                                if (modFormatted.isNotEmpty()) {
                                    add(InfoRow(R.string.column_modified, modFormatted))
                                }
                            }
                        }

                    InfoSection(
                        title = stringResource(R.string.preview_general_info),
                        rows = genericInfoItems,
                    )
                }

                                item {
                    val imageInfoItems = emptyList<InfoRow>()

                    InfoSection(
                        title = stringResource(R.string.preview_image_info),
                        rows = imageInfoItems,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(onClose: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(MaterialTheme.sizes.large1)
                .padding(horizontal = MaterialTheme.spacing.small1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.preview_details_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.preview_close),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A block rendering a subtitle header followed by a list of styled key-value pairs. */
@Composable
private fun InfoSection(title: String, rows: List<InfoRow>) {
    val innerSectionShape = RoundedCornerShape(MaterialTheme.radii.large1)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier.padding(
                    start = MaterialTheme.spacing.extraSmall4,
                    end = MaterialTheme.spacing.extraSmall4,
                    bottom = MaterialTheme.spacing.extraSmall4,
                ),
        )
        Column(
            modifier = Modifier.fillMaxWidth().clip(innerSectionShape),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall1),
        ) {
            rows.forEach { infoRow ->
                Column(
                    modifier =
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceBright)
                            .padding(
                                horizontal = MaterialTheme.spacing.small1,
                                vertical = MaterialTheme.spacing.extraSmall6,
                            )
                ) {
                    Text(
                        text = stringResource(infoRow.label),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = infoRow.value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
