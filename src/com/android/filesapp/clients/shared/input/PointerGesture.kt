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

package com.android.filesapp.clients.shared.input

/** Keyboard modifier keys present during pointer interactions. */
enum class KeyModifier {
    CTRL,
    SHIFT,
}

sealed interface PointerGesture {

    /** Gestures originating from a touch screen. */
    sealed interface Touch : PointerGesture {
        data object Tap : Touch

        data object LongPress : Touch
    }

    /**
     * Gestures originating from a mouse or touchpad. A SingleClick is emitted immediately on the
     * first UP followed by a DoubleClick if a second click arrives within the timeout. This allows
     * callers to provide immediate visual feedback like selection highlights before the terminal
     * action fires.
     */
    sealed interface Mouse : PointerGesture {
        /**
         * Emitted on mouse click. Key modifier combinations (e.g. Ctrl+Shift+Click) are passed via
         * [keyModifiers].
         */
        data class SingleClick(val keyModifiers: Set<KeyModifier> = emptySet()) : Mouse

        data object DoubleClick : Mouse

        data object RightClick : Mouse
    }
}

fun interface TouchInputHandler {
    fun handle(gesture: PointerGesture.Touch)
}

/** A factory method that routes touch gestures to named callbacks. */
fun TouchInputHandler(onTap: () -> Unit = {}, onLongPress: () -> Unit = {}): TouchInputHandler =
    TouchInputHandler { gesture ->
        when (gesture) {
            PointerGesture.Touch.Tap -> onTap()
            PointerGesture.Touch.LongPress -> onLongPress()
        }
    }

fun interface MouseInputHandler {
    fun handle(gesture: PointerGesture.Mouse)

    fun interface SingleClickCallback {
        operator fun invoke(singleClick: PointerGesture.Mouse.SingleClick)
    }
}

/** A factory method that routes mouse gestures to named callbacks. */
fun MouseInputHandler(
    onSingleClick: MouseInputHandler.SingleClickCallback = MouseInputHandler.SingleClickCallback {},
    onDoubleClick: () -> Unit = {},
    onRightClick: () -> Unit = {},
): MouseInputHandler = MouseInputHandler { gesture ->
    when (gesture) {
        is PointerGesture.Mouse.SingleClick -> onSingleClick(gesture)
        PointerGesture.Mouse.DoubleClick -> onDoubleClick()
        PointerGesture.Mouse.RightClick -> onRightClick()
    }
}

/** Overload that accepts a zero-argument single-click callback. */
fun MouseInputHandler(
    onSingleClick: () -> Unit,
    onDoubleClick: () -> Unit = {},
    onRightClick: () -> Unit = {},
): MouseInputHandler =
    MouseInputHandler(
        onSingleClick = MouseInputHandler.SingleClickCallback { onSingleClick() },
        onDoubleClick = onDoubleClick,
        onRightClick = onRightClick,
    )
