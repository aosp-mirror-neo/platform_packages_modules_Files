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
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.composables.adaptablefilelist.RowSelectionState
import com.android.filesapp.clients.shared.composables.adaptablefilelist.interaction.RowIntent
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures

/**
 * CompactRow renders a single file or directory in a dense, compact list. It maps actual gestures
 * to internal [RowIntent] signals which are then translated by the list coordinator.
 */
@Composable
fun CompactRow(
    rowData: CompactRowData,
    selectionState: RowSelectionState,
    onIntent: (RowIntent) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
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
                .onFocusChanged {
                    // Only trigger selection updates if focus was acquired via keyboard navigation.
                    // InputMode is stateful and tracks the last interaction type within the window;
                    // checking for Keyboard ensures programmatic focus shifts from touch or mouse
                    // don't unintentionally update the highlight.
                    if (it.isFocused && inputModeManager.inputMode == InputMode.Keyboard) {
                        onIntent(RowIntent.SingleSelect)
                    }
                }
                .focusRequester(focusRequester)
                .focusable()
                .onKeyEvent {
                    if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) {
                        onIntent(RowIntent.Activate)
                        true
                    } else {
                        // Return false to allow the event to propagate up to parent components.
                        false
                    }
                }
                .pointerGestures(
                    touch =
                        TouchInputHandler(
                            onTap = { onIntent(RowIntent.ToggleOrActivate) },
                            onLongPress = { onIntent(RowIntent.RangeToggle) },
                        ),
                    mouse =
                        MouseInputHandler(
                            onSingleClick = {
                                focusRequester.requestFocus()
                                onIntent(RowIntent.SingleSelect)
                            },
                            onDoubleClick = {
                                focusRequester.requestFocus()
                                onIntent(RowIntent.Activate)
                            },
                        ),
                )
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
        Column(modifier = Modifier.weight(1f)) {
            Text(text = rowData.displayName)
            if (subtitleText != null) {
                Text(text = subtitleText)
            }
        }
    }
}
