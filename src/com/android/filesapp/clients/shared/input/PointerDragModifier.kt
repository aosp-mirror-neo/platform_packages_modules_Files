/*
 * Copyright (C) 2026 The Android Open Source Project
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
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.util.fastFirstOrNull
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException

/**
 * Applies a drag gesture modifier that adapts based on the pointer type.
 *
 * Mouse interactions trigger dragging immediately once past reduced slop, whereas touch
 * interactions wait for a long press.
 *
 * @param onDragStart Invoked when a drag begins with the initial pointer offset and a boolean
 *   indicating whether the input was from a mouse.
 * @param onDrag Invoked continuously with pointer changes and relative displacement offsets.
 * @param onDragEnd Invoked when the drag gesture completes successfully upon pointer release.
 * @param onDragCancel Invoked when the drag gesture is interrupted or consumed by another handler.
 * @param shouldConsumeEvents Whether drag pointer change events should be consumed.
 */
fun Modifier.pointerDragGestures(
    onDragStart: (Offset, Boolean) -> Unit,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    shouldConsumeEvents: Boolean = true,
): Modifier =
    this.then(
        PointerDragGesturesElement(
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            shouldConsumeEvents = shouldConsumeEvents,
        )
    )

/**
 * Modifier element that manages the lifecycle and callback updates of [PointerDragGesturesNode].
 *
 * Using update() to hot-swap callbacks into the living node avoids re-allocating the node and
 * restarting the gesture detection coroutine when handler references change.
 */
private data class PointerDragGesturesElement(
    val onDragStart: (Offset, Boolean) -> Unit,
    val onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val shouldConsumeEvents: Boolean,
) : ModifierNodeElement<PointerDragGesturesNode>() {
    override fun create(): PointerDragGesturesNode =
        PointerDragGesturesNode(
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            shouldConsumeEvents = shouldConsumeEvents,
        )

    override fun update(node: PointerDragGesturesNode) {
        node.update(onDragStart, onDrag, onDragEnd, onDragCancel, shouldConsumeEvents)
    }
}

/** Modifier node that delegates drag detection to a [SuspendingPointerInputModifierNode]. */
private class PointerDragGesturesNode(
    var onDragStart: (Offset, Boolean) -> Unit,
    var onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    var onDragEnd: () -> Unit,
    var onDragCancel: () -> Unit,
    var shouldConsumeEvents: Boolean,
) : DelegatingNode() {

    private val pointerInputNode =
        delegate(
            SuspendingPointerInputModifierNode {
                detectPointerDragGestures(
                    onDragStart = { offset, isMouse -> onDragStart(offset, isMouse) },
                    onDrag = { change, amount -> onDrag(change, amount) },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragCancel() },
                    shouldConsumeEvents = shouldConsumeEvents,
                )
            }
        )

    fun update(
        onDragStart: (Offset, Boolean) -> Unit,
        onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
        onDragEnd: () -> Unit,
        onDragCancel: () -> Unit,
        shouldConsumeEvents: Boolean,
    ) {
        this.onDragStart = onDragStart
        this.onDrag = onDrag
        this.onDragEnd = onDragEnd
        this.onDragCancel = onDragCancel

        if (this.shouldConsumeEvents != shouldConsumeEvents) {
            this.shouldConsumeEvents = shouldConsumeEvents
            // Reset pointer handler if the consumption policy changes.
            pointerInputNode.resetPointerInputHandler()
        }
    }
}

/**
 * A gesture detector that branches its drag behavior based on the pointer type.
 * - For [PointerType.Mouse]: Initiates drag immediately once mouse touch slop is passed.
 * - For [PointerType.Touch]: Waits for long press before initiating drag.
 */
suspend fun PointerInputScope.detectPointerDragGestures(
    onDragStart: (Offset, Boolean) -> Unit,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    shouldConsumeEvents: Boolean = true,
) {
    var isDragging = false
    try {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            isDragging = false

            if (down.type == PointerType.Mouse) {
                // Reduce mouse touch slop so dragging feels responsive on desktop.
                val mouseSlop = viewConfiguration.touchSlop * 0.25f
                val mouseSlopSquared = mouseSlop * mouseSlop

                // Note: Tracking is pinned to the initial pointer ID (down.id). Multi-touch
                // gesture hand-off (e.g. transferring active drag from one finger to another)
                // is intentionally not supported.
                while (true) {
                    val event = awaitPointerEvent()
                    val drag = event.changes.fastFirstOrNull { it.id == down.id }

                    // If pointer was removed or consumed by another gesture detector, cancel.
                    if (drag == null || drag.isConsumed) {
                        break
                    }

                    // Pointer was released before exceeding slop threshold; normal click lifecycle.
                    if (!drag.pressed) {
                        break
                    }

                    val distanceSquared = (drag.position - down.position).getDistanceSquared()
                    if (distanceSquared > mouseSlopSquared) {
                        val distance = sqrt(distanceSquared)
                        // Only drag by the distance moved past the slop threshold so movement
                        // starts smoothly.
                        val overSlop = (drag.position - down.position) * (1f - mouseSlop / distance)
                        isDragging = true
                        onDragStart(drag.position, true)
                        onDrag(drag, overSlop)
                        if (shouldConsumeEvents) {
                            drag.consume()
                        }
                        break
                    }
                }

                if (isDragging) {
                    val completed =
                        trackDrag(
                            pointerId = down.id,
                            onDrag = onDrag,
                            shouldConsumeEvents = shouldConsumeEvents,
                        )
                    if (completed) onDragEnd() else onDragCancel()
                    isDragging = false
                }
            } else {
                // Touch/Stylus: Wait for a long press before initiating drag.
                val longPress = awaitLongPressOrCancellation(down.id) != null
                if (longPress) {
                    onDragStart(down.position, false)
                    isDragging = true

                    val completed =
                        trackDrag(
                            pointerId = down.id,
                            onDrag = onDrag,
                            shouldConsumeEvents = shouldConsumeEvents,
                        )
                    if (completed) onDragEnd() else onDragCancel()
                    isDragging = false
                }
            }
        }
    } catch (e: CancellationException) {
        if (isDragging) {
            onDragCancel()
        }
        throw e
    }
}

/**
 * Continually tracks drag movement for [pointerId] until release or cancellation.
 *
 * @return `true` if the drag gesture completed normally upon pointer release, or `false` if it was
 *   cancelled (e.g., consumed by an external gesture or pointer abruptly removed).
 */
private suspend fun AwaitPointerEventScope.trackDrag(
    pointerId: PointerId,
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    shouldConsumeEvents: Boolean,
): Boolean {
    while (true) {
        val event = awaitPointerEvent()
        val drag = event.changes.fastFirstOrNull { it.id == pointerId }

        // If the pointer is no longer in the event stream or was consumed externally, cancel drag.
        if (drag == null || drag.isConsumed) {
            return false
        }

        // Pointer release indicates the user finished the drag gesture naturally.
        if (!drag.pressed) {
            return true
        }

        val change = drag.positionChange()
        if (change != Offset.Zero) {
            onDrag(drag, change)
        }

        if (shouldConsumeEvents) {
            // Consuming the change prevents concurrent tap/scroll listeners from processing this
            // motion.
            drag.consume()
        }
    }
}
