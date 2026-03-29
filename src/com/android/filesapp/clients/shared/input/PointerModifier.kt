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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement

/**
 * Attaches touch and mouse discrete gesture detection to a Composable. Both primary and secondary
 * mouse buttons are supported, with secondary buttons firing a RightClick gesture.
 */
fun Modifier.pointerGestures(
    touch: TouchInputHandler = TouchInputHandler {},
    mouse: MouseInputHandler = MouseInputHandler {},
): Modifier = this.then(PointerGesturesElement(touch, mouse))

/**
 * A modifier element that handles efficient updates of gesture handlers. By using update() to
 * hot-swap callbacks into the living node, we avoid re-allocating the node and restarting the
 * gesture detection coroutine when handler references change. This ensures that the detection logic
 * remains uninterrupted and always invokes the most current handler at the moment a gesture is
 * completed, regardless of whether those handlers are stable across recompositions.
 */
private data class PointerGesturesElement(
    val touch: TouchInputHandler,
    val mouse: MouseInputHandler,
) : ModifierNodeElement<PointerGesturesNode>() {
    override fun create(): PointerGesturesNode = PointerGesturesNode(touch, mouse)

    override fun update(node: PointerGesturesNode) {
        node.touch = touch
        node.mouse = mouse
    }
}

/**
 * A modifier node that manages the gesture detection lifecycle. It delegates to a suspending
 * pointer input node to process events across different input types while correctly handling
 * platform-specific ambiguities like mouse clicks being reported as touch events.
 */
private class PointerGesturesNode(var touch: TouchInputHandler, var mouse: MouseInputHandler) :
    DelegatingNode() {

    private val pointerInput =
        delegate(
            SuspendingPointerInputModifierNode {
                val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis

                awaitEachGesture {
                    var down = awaitFirstDown()
                    while (true) {
                        if (isMouse(down)) {
                            if (isRightClick(down)) {
                                awaitMouseUp(down)
                                mouse.handle(PointerGesture.Mouse.RightClick)
                                break
                            }

                            val up = awaitMouseUp(down) ?: break

                            // Fire single click immediately so callers can apply visual feedback
                            // before potentially receiving a double click.
                            mouse.handle(PointerGesture.Mouse.SingleClick)

                            val secondDown =
                                withTimeoutOrNull(doubleTapTimeout) { awaitFirstDown() }
                            if (secondDown == null) {
                                break
                            }

                            if (isMouse(secondDown)) {
                                if (isRightClick(secondDown)) {
                                    // A right click arrived instead of a second left click. Handle
                                    // it as a right click and finish.
                                    awaitMouseUp(secondDown)
                                    mouse.handle(PointerGesture.Mouse.RightClick)
                                    break
                                }
                                awaitMouseUp(secondDown)
                                mouse.handle(PointerGesture.Mouse.DoubleClick)
                                break
                            } else {
                                // A second down arrived within the double tap timeout but it is not
                                // a mouse event. Transition to touch logic without losing the
                                // event.
                                down = secondDown
                                continue
                            }
                        } else {
                            // A custom touch handler is used instead of detectTapGestures to
                            // support interleaving mouse and touch events within the same gesture
                            // stream. This allows for immediate single-click feedback and precise
                            // consumption control across pointer types.
                            try {
                                withTimeout(longPressTimeout) {
                                    val up = waitForUpOrCancellation()
                                    // A null result indicates gesture interception by a parent such
                                    // as a scroll container.
                                    if (up != null) {
                                        up.consume()
                                        touch.handle(PointerGesture.Touch.Tap)
                                    }
                                }
                            } catch (e: PointerEventTimeoutCancellationException) {
                                touch.handle(PointerGesture.Touch.LongPress)
                                // Consume the up event to prevent the gesture loop from restarting
                                // while the pointer is still down.
                                waitForUpOrCancellation()?.consume()
                            }
                            break
                        }
                    }
                }
            }
        )

    private fun AwaitPointerEventScope.isMouse(down: PointerInputChange): Boolean =
        currentEvent.buttons.isPrimaryPressed ||
            currentEvent.buttons.isSecondaryPressed ||
            down.type == PointerType.Mouse

    private fun AwaitPointerEventScope.isRightClick(down: PointerInputChange): Boolean =
        currentEvent.buttons.isSecondaryPressed

    private suspend fun AwaitPointerEventScope.awaitMouseUp(
        down: PointerInputChange
    ): PointerInputChange? {
        down.consume()
        val up = waitForUpOrCancellation()
        up?.consume()
        return up
    }
}
