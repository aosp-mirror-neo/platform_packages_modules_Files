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

package com.android.filesapp.clients.shared.composables.filegrid

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.GRID_DISABLED_ALPHA
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.Thumbnail
import com.android.filesapp.clients.shared.composables.fileview.displayMimeType
import com.android.filesapp.clients.shared.composables.fileview.displaySizeBytes
import com.android.filesapp.clients.shared.composables.fileview.formatDate
import com.android.filesapp.clients.shared.composables.fileview.formatSize
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.composables.fileview.interaction.LocalCurrentDownKeyEvent
import com.android.filesapp.clients.shared.composables.fileview.interaction.itemInteraction
import com.android.filesapp.clients.shared.composables.fileview.itemBackground
import com.android.filesapp.clients.shared.composables.fileview.itemOpacity
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.Item

/** GridItem renders a single item in [FileGrid]. */
@Composable
fun GridItem(
    item: Item,
    interactionState: State<ItemInteractionState>,
    onIntent: (ItemIntent) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val selection = LocalSelection.current
    val currentDownKeyEvent = LocalCurrentDownKeyEvent.current

    val mimeType = item.displayMimeType
    val sizeBytes = item.displaySizeBytes
    val isEnabled = interactionState.value !is ItemInteractionState.Disabled

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier.fillMaxWidth()
                .padding(MaterialTheme.spacing.small4)
                .itemOpacity(interactionState.value, disabledAlpha = GRID_DISABLED_ALPHA)
                .itemInteraction(
                    currentDownKeyEvent,
                    focusRequester,
                    isSelectionActive = { selection.state.value.items.isNotEmpty() },
                    onIntent,
                    enabled = isEnabled,
                ),
    ) {
        Thumbnail(
            mimeType = mimeType,
            size = Thumbnail.Size.Large,
            // Thumbnail itself doesn't change in selected state.
            interactionState = ItemInteractionState.Unselected,
            modifier =
                // This is the corner radius for the selected ring around the Thumbnail.
                Modifier.clip(RoundedCornerShape(MaterialTheme.radii.large2))
                    .itemBackground(
                        state = interactionState.value,
                        selectedInactiveColor = MaterialTheme.colorScheme.surfaceDim,
                        unselectedColor = Color.Transparent,
                        backgroundCornerRadius = MaterialTheme.radii.large2,
                    )
                    .padding(MaterialTheme.spacing.extraSmall4),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier.padding(top = MaterialTheme.spacing.extraSmall2)
                    .clip(RoundedCornerShape(MaterialTheme.radii.small))
                    .itemBackground(
                        state = interactionState.value,
                        selectedInactiveColor = MaterialTheme.colorScheme.surfaceDim,
                        unselectedColor = Color.Transparent,
                        backgroundCornerRadius = MaterialTheme.radii.small,
                    )
                    .padding(MaterialTheme.spacing.extraSmall2)
                    .fillMaxWidth(),
        ) {
            Text(
                text = item.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val dateStr = formatDate(item.lastModifiedMs)
            val sizeStr = formatSize(sizeBytes)
            val secondaryText =
                if (sizeStr != stringResource(R.string.empty_size)) "$sizeStr • $dateStr"
                else dateStr

            Text(
                text = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
