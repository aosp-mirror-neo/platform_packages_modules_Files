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

package com.android.filesapp.clients.shared.composables.fileview.interaction

import androidx.compose.foundation.focusable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.android.filesapp.clients.shared.input.KeyModifier
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures

/**
 * Shared modifier for item interactions, including focus management, keyboard navigation, and
 * pointer gestures.
 */
fun Modifier.itemInteraction(
    inputModeManager: InputModeManager,
    focusRequester: FocusRequester,
    isSelectionActive: () -> Boolean,
    onIntent: (ItemIntent) -> Unit,
): Modifier {
    return this.onFocusChanged {
            // Only trigger selection updates if focus was acquired via keyboard navigation.
            // InputMode is stateful and tracks the last interaction type within the window;
            // checking for Keyboard ensures programmatic focus shifts from touch or mouse
            // don't unintentionally update the highlight.
            if (it.isFocused && inputModeManager.inputMode == InputMode.Keyboard) {
                onIntent(ItemIntent.SingleSelect)
            }
        }
        .focusRequester(focusRequester)
        .focusable()
        .onKeyEvent {
            if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) {
                onIntent(ItemIntent.Activate)
                true
            } else {
                // Return false to allow the event to propagate up to parent components.
                false
            }
        }
        .pointerGestures(
            touch =
                TouchInputHandler(
                    // Touch interactions handle toggle/activation directly without requesting focus
                    // to avoid showing focus rings and unnecessary focus state transitions.
                    onTap = {
                        if (isSelectionActive()) {
                            onIntent(ItemIntent.Toggle)
                        } else {
                            onIntent(ItemIntent.Activate)
                        }
                    },
                    onLongPress = { onIntent(ItemIntent.Toggle) },
                ),
            mouse =
                MouseInputHandler(
                    // Mouse clicks explicitly request focus to support standard desktop
                    // selection behavior and enable subsequent keyboard interaction.
                    onSingleClick = { singleClick ->
                        focusRequester.requestFocus()
                        if (KeyModifier.SHIFT in singleClick.keyModifiers) {
                            if (KeyModifier.CTRL in singleClick.keyModifiers) {
                                // Ctrl+Shift+Click performs range selection.
                                onIntent(ItemIntent.RangeSelect)
                            } else {
                                // Shift+Click performs range selection, clearing the previous
                                // selection first.
                                onIntent(ItemIntent.ClearAndRangeSelect)
                            }
                        } else if (KeyModifier.CTRL in singleClick.keyModifiers) {
                            // Ctrl+Click toggles item selection.
                            onIntent(ItemIntent.Toggle)
                        } else {
                            // Normal click single selects the item.
                            onIntent(ItemIntent.SingleSelect)
                        }
                    },
                    onDoubleClick = {
                        focusRequester.requestFocus()
                        onIntent(ItemIntent.Activate)
                    },
                ),
        )
}
