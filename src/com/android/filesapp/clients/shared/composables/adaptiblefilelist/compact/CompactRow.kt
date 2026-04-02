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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.compact

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.RowSelectionState
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction.RowIntent
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures

/**
 * CompactRow renders a single file or directory in a dense, compact list. It maps actual gestures
 * to high level [RowIntent] to pass back up the compose tree for action.
 */
@Composable
fun CompactRow(rowData: CompactRowData, selectionState: RowSelectionState) {
    val subtitleText =
        remember(rowData.itemId) {
                listOfNotNull(rowData.sizeBytes, rowData.dateModified, rowData.mimeType)
            }
            .joinToString()
            .ifEmpty { null }

    val backgroundColor =
        when (selectionState) {
            RowSelectionState.Highlighted,
            RowSelectionState.CheckSelect -> MaterialTheme.colorScheme.secondaryContainer
            RowSelectionState.None -> Color.Transparent
        }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.fillMaxWidth()
                .background(backgroundColor)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Thumbnail(mimeType = rowData.mimeType)
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier =
                Modifier.weight(1f)
                    .pointerGestures(
                        touch =
                            TouchInputHandler(
                                onTap = { rowData.onIntent(RowIntent.Activate) },
                                onLongPress = { rowData.onIntent(RowIntent.RangeToggle) },
                            ),
                        mouse =
                            MouseInputHandler(
                                onSingleClick = { rowData.onIntent(RowIntent.SingleSelect) },
                                onDoubleClick = { rowData.onIntent(RowIntent.Activate) },
                            ),
                    )
        ) {
            Text(text = rowData.displayName)
            if (subtitleText != null) {
                Text(text = subtitleText)
            }
        }
    }
}
