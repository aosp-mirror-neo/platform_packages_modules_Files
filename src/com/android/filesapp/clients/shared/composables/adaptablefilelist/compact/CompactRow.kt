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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.fileview.ItemSelectionState
import com.android.filesapp.clients.shared.composables.fileview.Thumbnail
import com.android.filesapp.clients.shared.composables.fileview.displayMimeType
import com.android.filesapp.clients.shared.composables.fileview.displaySizeBytes
import com.android.filesapp.clients.shared.composables.fileview.formatDate
import com.android.filesapp.clients.shared.composables.fileview.formatSize
import com.android.filesapp.clients.shared.composables.fileview.formatType
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.composables.fileview.interaction.itemInteraction
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.shared.Root

/**
 * CompactRow renders a single item in a dense, compact list.
 *
 * It uses the [ListItemScope] to access the item data and emit interaction intents.
 */
@Composable
fun ListItemScope.CompactRow() {
    val focusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    val selection = LocalSelection.current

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

    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val backgroundColor =
        when (selectionState.value) {
            ItemSelectionState.Highlighted,
            ItemSelectionState.CheckSelect ->
                if (isWindowFocused) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
                }
            ItemSelectionState.None -> MaterialTheme.colorScheme.surfaceBright
        }

    // TODO(b/505228163): Lift these hardcoded sizes to the theme.
    val cornerShape =
        when {
            isFirst && isLast -> RoundedCornerShape(MaterialTheme.radii.large2)
            isFirst ->
                RoundedCornerShape(
                    topStart = MaterialTheme.radii.large2,
                    topEnd = MaterialTheme.radii.large2,
                    bottomStart = MaterialTheme.radii.extraSmall2,
                    bottomEnd = MaterialTheme.radii.extraSmall2,
                )
            isLast ->
                RoundedCornerShape(
                    topStart = MaterialTheme.radii.extraSmall2,
                    topEnd = MaterialTheme.radii.extraSmall2,
                    bottomStart = MaterialTheme.radii.large2,
                    bottomEnd = MaterialTheme.radii.large2,
                )
            else -> RoundedCornerShape(MaterialTheme.radii.extraSmall2)
        }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 1.dp)
                .clip(cornerShape)
                .background(backgroundColor)
                .itemInteraction(
                    inputModeManager,
                    focusRequester,
                    isSelectionActive = { selection.state.value.items.isNotEmpty() },
                    onIntent,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Thumbnail(
            mimeType = mimeType,
            selectionState = selectionState.value,
            sourceAttributable =
                currentItem.capabilities.sourceAttributable.takeIf { currentItem is Root },
            modifier =
                Modifier.pointerGestures(
                    touch = TouchInputHandler(onTap = { onIntent(ItemIntent.Toggle) }),
                    mouse =
                        MouseInputHandler(
                            onSingleClick = {
                                focusRequester.requestFocus()
                                onIntent(ItemIntent.Toggle)
                            },
                            onDoubleClick = {
                                focusRequester.requestFocus()
                                onIntent(ItemIntent.Activate)
                            },
                        ),
                ),
        )
        Spacer(modifier = Modifier.width(8.dp))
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
}
