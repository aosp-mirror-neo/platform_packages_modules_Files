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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.column

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.RowSelectionState
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.Thumbnail
import com.android.filesapp.clients.shared.composables.adaptablefilelist.interaction.RowIntent
import com.android.filesapp.clients.shared.composables.adaptablefilelist.interaction.rowInteraction
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.ui.LocalClock
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * ColumnRow renders a single item as a multi-column row. It supports metadata display with
 * interaction parity to the compact layout.
 */
@Composable
fun ColumnRow(
    rowData: ColumnRowData,
    selectionState: RowSelectionState,
    onIntent: (RowIntent) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current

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
                .rowInteraction(inputModeManager, focusRequester, onIntent)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Thumbnail(
            mimeType = rowData.mimeType,
            selectionState = selectionState,
            modifier =
                Modifier.pointerGestures(
                    touch = TouchInputHandler(onTap = { onIntent(RowIntent.RangeToggle) }),
                    mouse =
                        MouseInputHandler(
                            onSingleClick = {
                                focusRequester.requestFocus()
                                onIntent(RowIntent.RangeToggle)
                            }
                        ),
                ),
        )
        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = rowData.displayName,
            modifier = Modifier.weight(2f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = formatType(rowData.mimeType),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = formatSize(rowData.sizeBytes),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = formatDate(rowData.dateModified),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun formatSize(sizeBytes: Long?): String {
    return if (sizeBytes == null) {
        stringResource(R.string.empty_size)
    } else {
        Formatter.formatShortFileSize(LocalContext.current, sizeBytes)
    }
}

@Composable
private fun formatType(mimeType: String?): String {
    return when (mimeType) {
        MIME_TYPE_DIR -> stringResource(R.string.folder_type)
        null -> ""
        else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: ""
    }
}

@Composable
private fun formatDate(dateModified: Long): String {
    val clock = LocalClock.current
    val lastModifiedTimePattern = stringResource(R.string.last_modified_time)
    val lastModifiedDatePattern = stringResource(R.string.last_modified_date)

    // Avoid redundant date formatting on recomposition as formatting is relatively expensive
    return remember(dateModified, lastModifiedTimePattern, lastModifiedDatePattern) {
        val today = LocalDateTime.now(clock).toLocalDate()
        val targetDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(dateModified), clock.zone)
        val targetDate = targetDateTime.toLocalDate()

        if (targetDate.isEqual(today)) {
            targetDateTime.format(DateTimeFormatter.ofPattern(lastModifiedTimePattern))
        } else {
            targetDateTime.format(DateTimeFormatter.ofPattern(lastModifiedDatePattern))
        }
    }
}
