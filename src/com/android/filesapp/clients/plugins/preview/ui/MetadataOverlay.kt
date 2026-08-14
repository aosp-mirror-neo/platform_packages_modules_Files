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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.formatDate
import com.android.filesapp.clients.shared.composables.fileview.formatSize
import com.android.filesapp.clients.shared.composables.fileview.formatType
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import kotlin.math.max

/**
 * A bottom overlay panel that displays metadata for the currently previewed file.
 */
@Composable
fun MetadataOverlay(
    activeItem: Item,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    val toggleDescription = stringResource(
        if (expanded) R.string.collapse
        else R.string.expand
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(color = MaterialTheme.colorScheme.surface, shape = RectangleShape)
            .padding(horizontal = spacing.small4)
            .animateContentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall6),
            modifier = Modifier.height(MaterialTheme.sizes.medium4)
        ) {
            Box(
                modifier = Modifier
                    .size(MaterialTheme.sizes.medium4)
                    .pointerGestures(
                        touch = TouchInputHandler(onTap = { onExpandedChange(!expanded) }),
                        mouse = MouseInputHandler(onSingleClick = { onExpandedChange(!expanded) }),
                        role = Role.Button
                    )
                    .semantics {
                        contentDescription = toggleDescription
                        onClick {
                            onExpandedChange(!expanded)
                            true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(MaterialTheme.sizes.small3)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(MaterialTheme.sizes.small1)
                    )
                }
            }
            Text(
                text = stringResource(R.string.preview_metadata_header_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(spacing.extraSmall4))

            MetadataLayout(
                modifier = Modifier.padding(vertical = spacing.extraSmall4),
                verticalSpacing = spacing.extraSmall2,
                horizontalSpacing = spacing.small1
            ) {
                MetadataLabel(stringResource(R.string.column_name))
                MetadataValue(activeItem.displayName)

                if (activeItem is File) {
                    MetadataLabel(stringResource(R.string.column_type))
                    MetadataValue(formatType(activeItem.mimeType))
                    MetadataLabel(stringResource(R.string.column_size))
                    MetadataValue(formatSize(activeItem.size))
                }

                activeItem.lastModifiedMs?.let {
                    MetadataLabel(stringResource(R.string.column_modified))
                    MetadataValue(formatDate(it))
                }
            }
        }
    }
}

@Composable
private fun MetadataLabel(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun MetadataValue(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurface
)

@Composable
private fun MetadataLayout(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = MaterialTheme.spacing.small1,
    verticalSpacing: Dp = MaterialTheme.spacing.extraSmall2,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val pairsCount = measurables.size / 2
        val labelMeasurables = List(pairsCount) { i -> measurables[i * 2] }
        val valueMeasurables = List(pairsCount) { i -> measurables[i * 2 + 1] }

        val horizontalSpacingPx = horizontalSpacing.roundToPx()
        val verticalSpacingPx = verticalSpacing.roundToPx()

        val maxLabelWidthLimit = (constraints.maxWidth * 0.4f).toInt()
        val labelConstraints = constraints.copy(
            minWidth = 0,
            maxWidth = maxLabelWidthLimit,
            minHeight = 0
        )
        val labelPlaceables = labelMeasurables.map {
            it.measure(labelConstraints)
        }
        val maxLabelWidth = if (labelPlaceables.isEmpty()) 0 else labelPlaceables.maxOf { it.width }

        val remainingWidth = (constraints.maxWidth - maxLabelWidth - horizontalSpacingPx).coerceAtLeast(0)
        val valuePlaceables = valueMeasurables.map {
            it.measure(constraints.copy(minWidth = 0, maxWidth = remainingWidth, minHeight = 0))
        }

        val rowHeights = List(pairsCount) { i ->
            max(labelPlaceables[i].height, valuePlaceables[i].height)
        }
        val totalHeight = rowHeights.sum() + if (pairsCount > 1) (pairsCount - 1) * verticalSpacingPx else 0

        val width = constraints.constrainWidth(constraints.maxWidth)
        val height = constraints.constrainHeight(totalHeight)
        layout(width, height) {
            var yPosition = 0
            for (i in 0 until pairsCount) {
                val labelPlaceable = labelPlaceables[i]
                val valuePlaceable = valuePlaceables[i]
                val rowHeight = rowHeights[i]

                labelPlaceable.placeRelative(x = 0, y = yPosition)
                valuePlaceable.placeRelative(x = maxLabelWidth + horizontalSpacingPx, y = yPosition)

                yPosition += rowHeight + verticalSpacingPx
            }
        }
    }
}
