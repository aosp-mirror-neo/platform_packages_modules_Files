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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.Thumbnail
import com.android.filesapp.clients.shared.composables.fileview.displayMimeType
import com.android.filesapp.clients.shared.composables.fileview.displaySizeBytes
import com.android.filesapp.clients.shared.composables.fileview.formatDate
import com.android.filesapp.clients.shared.composables.fileview.formatSize
import com.android.filesapp.clients.shared.composables.fileview.formatType
import com.android.filesapp.clients.shared.composables.fileview.interaction.LocalCurrentDownKeyEvent
import com.android.filesapp.clients.shared.composables.fileview.interaction.itemInteraction
import com.android.filesapp.clients.shared.composables.fileview.interaction.thumbnailInteraction
import com.android.filesapp.clients.shared.composables.fileview.itemBackground
import com.android.filesapp.clients.shared.composables.fileview.itemOpacity
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.Root

/**
 * CompactRow renders a single item in a dense, compact list.
 *
 * It uses the [ListItemScope] to access the item data and emit interaction intents.
 */
@Composable
fun ListItemScope.CompactRow() {
    val focusRequester = remember { FocusRequester() }
    val selection = LocalSelection.current
    val currentDownKeyEvent = LocalCurrentDownKeyEvent.current

    val currentItem = item
    val mimeType = currentItem.displayMimeType

    val size = formatSize(currentItem.displaySizeBytes)
    val date = formatDate(currentItem.lastModifiedMs)
    val type = formatType(mimeType)
    val emptySize = stringResource(R.string.empty_size)

    val subtitleText =
        listOf(type, size, date)
            .filter { it.isNotBlank() && it != emptySize }
            .joinToString(" • ")
            .ifEmpty { null }

    val isEnabled = interactionState.value !is ItemInteractionState.Disabled

    Column(modifier = Modifier.itemOpacity(interactionState.value)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.fillMaxWidth()
                    .height(56.dp)
                    .clip(RectangleShape)
                    .itemBackground(state = interactionState.value)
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
                interactionState = interactionState.value,
                sourceAttributable =
                    currentItem.capabilities.sourceAttributable.takeIf { currentItem is Root },
                modifier =
                    Modifier.padding(
                            start = MaterialTheme.spacing.small1,
                            end = MaterialTheme.spacing.small4,
                        )
                        .thumbnailInteraction(focusRequester, onIntent, enabled = isEnabled),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                if (subtitleText != null) {
                    Text(
                        text = subtitleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (!hideBottomDivider) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.surfaceContainer)
        }
    }
}
