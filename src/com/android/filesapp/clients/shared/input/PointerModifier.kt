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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.role
import androidx.compose.ui.util.fastFirstOrNull
import kotlinx.coroutines.launch

/**
 * Attaches touch and mouse discrete gesture detection to a Composable. Both primary and secondary
 * mouse buttons are supported, with secondary buttons firing a RightClick gesture.
 *
 * @param touch The handler for touch-based gestures.
 * @param mouse The handler for mouse-based gestures.
 * @param interactionSource An optional [MutableInteractionSource] to emit [PressInteraction]s.
 * @param role An optional [Role] to expose for accessibility.
 */
fun Modifier.pointerGestures(
    touch: TouchInputHandler = TouchInputHandler {},
    mouse: MouseInputHandler = MouseInputHandler {},
    interactionSource: MutableInteractionSource? = null,
    role: Role? = null,
): Modifier = this.then(PointerGesturesElement(touch, mouse, interactionSource, role))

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
    val interactionSource: MutableInteractionSource?,
    val role: Role?,
) : ModifierNodeElement<PointerGesturesNode>() {
    override fun create(): PointerGesturesNode =
        PointerGesturesNode(touch, mouse, interactionSource, role)

    override fun update(node: PointerGesturesNode) {
        node.touch = touch
        node.mouse = mouse
        node.interactionSource = interactionSource
        if (node.role != role) {
            node.role = role
            node.invalidateSemantics()
        }
    }
}

/**
 * A modifier node that manages the gesture detection lifecycle. It delegates to a suspending
 * pointer input node to process events across different input types while correctly handling
 * platform-specific ambiguities like mouse clicks being reported as touch events.
 */
private class PointerGesturesNode(
    var touch: TouchInputHandler,
    var mouse: MouseInputHandler,
    var interactionSource: MutableInteractionSource?,
    var role: Role?,
) : DelegatingNode(), SemanticsModifierNode {

    private var pressInteraction: PressInteraction.Press? = null

    private val pointerInput =
        delegate(
            SuspendingPointerInputModifierNode {
                val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis

                awaitEachGesture {
                    var down = awaitFirstDown()
                    handlePress(down)

                    while (true) {
                        if (isMouse(down)) {
                            if (isRightClick(down)) {
                                awaitMouseUp(down)
                                handleRelease()
                                mouse.handle(PointerGesture.Mouse.RightClick)
                                break
                            }

                            val up = awaitMouseUp(down)
                            if (up == null) {
                                handleCancel()
                                break
                            }

                            // Fire single click immediately so callers can apply visual feedback
                            // before potentially receiving a double click.
                            val keyModifiers = buildSet {
                                if (currentEvent.keyboardModifiers.isCtrlPressed) {
                                    add(KeyModifier.CTRL)
                                }
                                if (currentEvent.keyboardModifiers.isShiftPressed) {
                                    add(KeyModifier.SHIFT)
                                }
                            }
                            mouse.handle(PointerGesture.Mouse.SingleClick(keyModifiers))

                            val secondDown =
                                withTimeoutOrNull(doubleTapTimeout) { awaitFirstDown() }
                            if (secondDown == null) {
                                handleRelease()
                                break
                            }

                            handleRelease() // Release previous press before second down
                            handlePress(secondDown)

                            if (isMouse(secondDown)) {
                                if (isRightClick(secondDown)) {
                                    // A right click arrived instead of a second left click. Handle
                                    // it as a right click and finish.
                                    awaitMouseUp(secondDown)
                                    handleRelease()
                                    mouse.handle(PointerGesture.Mouse.RightClick)
                                    break
                                }
                                if (
                                    (secondDown.position - up.position).getDistance() <
                                        viewConfiguration.touchSlop
                                ) {
                                    // The second click arrived within the double tap timeout and
                                    // touch slop distance of the first click. Dispatch double
                                    // click.
                                    awaitMouseUp(secondDown)
                                    handleRelease()
                                    mouse.handle(PointerGesture.Mouse.DoubleClick)
                                    break
                                }
                            }

                            // The second down was not consumed as a double click (e.g. outside
                            // touch slop or non-mouse event). Transition to a new gesture without
                            // losing the event.
                            down = secondDown
                            continue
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
                                        handleRelease()
                                        touch.handle(PointerGesture.Touch.Tap)
                                    } else {
                                        handleCancel()
                                    }
                                }
                            } catch (e: PointerEventTimeoutCancellationException) {
                                touch.handle(PointerGesture.Touch.LongPress)
                                // Consume the up event to prevent the gesture loop from restarting
                                // while the pointer is still down.
                                val up = waitForUpOrCancellation()
                                up?.consume()
                                if (up != null) handleRelease() else handleCancel()
                            }
                            break
                        }
                    }
                }
            }
        )

    override fun SemanticsPropertyReceiver.applySemantics() {
        this@PointerGesturesNode.role?.let { this.role = it }
    }

    private fun handlePress(down: PointerInputChange) {
        val press = PressInteraction.Press(down.position)
        interactionSource?.let { coroutineScope.launch { it.emit(press) } }
        pressInteraction = press
    }

    private fun handleRelease() {
        pressInteraction?.let { press ->
            interactionSource?.let {
                coroutineScope.launch { it.emit(PressInteraction.Release(press)) }
            }
        }
        pressInteraction = null
    }

    private fun handleCancel() {
        pressInteraction?.let { press ->
            interactionSource?.let {
                coroutineScope.launch { it.emit(PressInteraction.Cancel(press)) }
            }
        }
        pressInteraction = null
    }

    private fun AwaitPointerEventScope.isMouse(down: PointerInputChange): Boolean =
        currentEvent.buttons.isPrimaryPressed ||
            currentEvent.buttons.isSecondaryPressed ||
            down.type == PointerType.Mouse

    private fun AwaitPointerEventScope.isRightClick(down: PointerInputChange): Boolean =
        currentEvent.buttons.isSecondaryPressed

    /**
     * Awaits pointer release for mouse interactions while actively checking for gesture
     * cancellation.
     *
     * If a concurrent drag gesture detector (such as pointerDragGestures) initiates a drag, it
     * consumes the pointer change events. Detecting `change.isConsumed` allows this handler to
     * immediately abort pending click gestures, ensuring that dragging an item does not also fire a
     * single-click or double-click selection intent upon release.
     */
    private suspend fun AwaitPointerEventScope.awaitMouseUp(
        down: PointerInputChange
    ): PointerInputChange? {
        down.consume()
        var up: PointerInputChange? = null
        var isCancelled = false

        while (up == null && !isCancelled) {
            val event = awaitPointerEvent()
            val change = event.changes.fastFirstOrNull { it.id == down.id }

            // If the targeted pointer is missing from the stream or was consumed by a concurrent
            // drag gesture detector, abort the click gesture immediately.
            if (change == null || change.isConsumed) {
                isCancelled = true
                break
            }

            // A release event (!change.pressed) indicates the mouse button was released normally.
            if (!change.pressed) {
                up = change
            }
        }

        if (isCancelled) return null

        up?.consume()
        return up
    }
}
