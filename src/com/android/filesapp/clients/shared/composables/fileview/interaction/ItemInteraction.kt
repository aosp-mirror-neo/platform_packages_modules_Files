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

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.focusable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.android.filesapp.clients.shared.input.KeyModifier
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures

/**
 * CompositionLocal holding the key event currently pressed down during keyboard events.
 *
 * In Compose, [onFocusChanged] does not provide the [KeyEvent] that triggered the focus transition.
 * Capturing the active [KeyEvent] in the parent list or grid via [trackDownKey] allows individual
 * items in [itemInteraction] to determine whether focus was acquired via keyboard navigation and
 * inspect active modifier keys (e.g. Shift+Arrow for range selection or Ctrl+Arrow for focus
 * navigation).
 */
val LocalCurrentDownKeyEvent = compositionLocalOf { mutableStateOf<KeyEvent?>(null) }

private val DirectionKeys =
    setOf(Key.DirectionDown, Key.DirectionUp, Key.DirectionLeft, Key.DirectionRight)

private val NavigationKeys = DirectionKeys + Key.Tab

/**
 * Tracks the key event currently held down on the container so descendant items can determine if
 * focus was acquired via keyboard navigation.
 */
fun Modifier.trackDownKey(currentDownKeyEvent: MutableState<KeyEvent?>): Modifier =
    onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown) {
            currentDownKeyEvent.value = it
        } else if (it.type == KeyEventType.KeyUp) {
            currentDownKeyEvent.value = null
        }
        false
    }

/**
 * Shared modifier for item interactions, including focus management, keyboard navigation, and
 * pointer gestures.
 */
fun Modifier.itemInteraction(
    currentDownKeyEvent: MutableState<KeyEvent?>,
    focusRequester: FocusRequester,
    isSelectionActive: () -> Boolean,
    onIntent: (ItemIntent) -> Unit,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) {
        // Disabled items ignore all interactions and are not focusable, preventing them from being
        // selected, activated, or focused during keyboard navigation.
        return this
    }
    return this.onFocusChanged {
            val keyEvent = currentDownKeyEvent.value
            if (it.isFocused && keyEvent != null && keyEvent.key in NavigationKeys) {
                // Only handle navigation intents when focus was acquired via directional keys or
                // Tab. Checking for valid navigation keys ensures mouse clicks, touch interactions,
                // standalone modifier key presses, or programmatic focus shifts do not
                // unintentionally alter selection.
                if (keyEvent.key in DirectionKeys && keyEvent.isShiftPressed) {
                    // Shift+Arrow performs range selection.
                    onIntent(ItemIntent.RangeSelect)
                } else if (keyEvent.key in DirectionKeys && keyEvent.isCtrlPressed) {
                    // Ctrl+Arrow moves the anchor without changing selection.
                    onIntent(ItemIntent.MoveAnchorWithoutSelecting)
                } else {
                    // Directional arrow keys and Tab select the focused item.
                    onIntent(ItemIntent.SingleSelect)
                }
            }
        }
        .focusRequester(focusRequester)
        .focusable()
        .onKeyEvent {
            if (it.type == KeyEventType.KeyDown) {
                when {
                    it.key == Key.Enter -> {
                        onIntent(ItemIntent.Activate)
                        true
                    }
                    it.key == Key.Spacebar && it.isCtrlPressed -> {
                        onIntent(ItemIntent.Toggle)
                        true
                    }
                    else -> false
                }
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
            mouse = itemMouseInputHandler(focusRequester, onIntent, isThumbnail = false),
        )
}

/**
 * Creates a shared [MouseInputHandler] for items and thumbnails, delegating click intent resolution
 * to [resolveClickIntent].
 */
fun itemMouseInputHandler(
    focusRequester: FocusRequester,
    onIntent: (ItemIntent) -> Unit,
    isThumbnail: Boolean = false,
): MouseInputHandler =
    MouseInputHandler(
        onSingleClick = { singleClick ->
            focusRequester.requestFocus()
            onIntent(resolveClickIntent(singleClick.keyModifiers, isThumbnail))
        },
        onDoubleClick = {
            focusRequester.requestFocus()
            onIntent(ItemIntent.Activate)
        },
    )

/** Shared modifier for thumbnail pointer gestures, supporting touches and mouse clicks. */
fun Modifier.thumbnailInteraction(
    focusRequester: FocusRequester,
    onIntent: (ItemIntent) -> Unit,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) {
        // Suppress pointer gestures on disabled item thumbnails.
        return this
    }
    return this.pointerGestures(
        touch = TouchInputHandler(onTap = { onIntent(ItemIntent.Toggle) }),
        mouse = itemMouseInputHandler(focusRequester, onIntent, isThumbnail = true),
    )
}

/**
 * Resolves the appropriate [ItemIntent] for a mouse single-click based on key modifiers and whether
 * the target is an item thumbnail.
 */
@VisibleForTesting
fun resolveClickIntent(keyModifiers: Set<KeyModifier>, isThumbnail: Boolean = false): ItemIntent {
    return when {
        // Ctrl+Shift+Click performs additive range selection.
        KeyModifier.SHIFT in keyModifiers && KeyModifier.CTRL in keyModifiers ->
            ItemIntent.RangeSelect
        // Shift+Click performs range selection, clearing the previous selection first.
        KeyModifier.SHIFT in keyModifiers -> ItemIntent.ClearAndRangeSelect
        // Ctrl+Click on an item, or any click on a thumbnail, toggles item selection.
        KeyModifier.CTRL in keyModifiers || isThumbnail -> ItemIntent.Toggle
        // Normal click single selects the item.
        else -> ItemIntent.SingleSelect
    }
}
