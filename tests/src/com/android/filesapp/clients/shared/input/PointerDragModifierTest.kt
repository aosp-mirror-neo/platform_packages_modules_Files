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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PointerDragModifierTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun touch_tap_doesNotTriggerDrag() {
        var dragStarted = false
        var dragCount = 0
        var dragEnded = false

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, _ -> dragCount++ },
            onDragEnd = { dragEnded = true },
        ) {
            performTouchInput { click() }
        }

        assertThat(dragStarted).isFalse()
        assertThat(dragCount).isEqualTo(0)
        assertThat(dragEnded).isFalse()
    }

    @Test
    fun touch_movementBeforeLongPress_doesNotTriggerDrag() {
        var dragStarted = false
        var dragCount = 0

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, _ -> dragCount++ },
        ) {
            performTouchInput {
                down(Offset(10f, 10f))
                // Move immediately before waiting for the long press timeout.
                moveTo(Offset(50f, 50f))
                up()
            }
        }

        assertThat(dragStarted).isFalse()
        assertThat(dragCount).isEqualTo(0)
    }

    @Test
    fun touch_longPress_triggersDragStartWithIsMouseFalse() {
        var dragStarted = false
        var receivedIsMouse: Boolean? = null
        var startOffset: Offset? = null

        runGestures(
            onDragStart = { offset, isMouse ->
                dragStarted = true
                receivedIsMouse = isMouse
                startOffset = offset
            }
        ) {
            performTouchInput {
                down(Offset(20f, 20f))
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 50)
                up()
            }
        }

        assertThat(dragStarted).isTrue()
        assertThat(receivedIsMouse).isFalse()
        assertThat(startOffset).isEqualTo(Offset(20f, 20f))
    }

    @Test
    fun touch_longPressThenMove_firesDragAndDragEnd() {
        var dragStarted = false
        var totalDragAmount = Offset.Zero
        var dragEnded = false

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, dragAmount -> totalDragAmount += dragAmount },
            onDragEnd = { dragEnded = true },
        ) {
            performTouchInput {
                down(Offset(10f, 10f))
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 50)
                moveTo(Offset(30f, 40f))
                up()
            }
        }

        assertThat(dragStarted).isTrue()
        assertThat(totalDragAmount).isEqualTo(Offset(20f, 30f))
        assertThat(dragEnded).isTrue()
    }

    @Test
    fun touch_dragCancel_whenInterrupted() {
        var dragStarted = false
        var dragCancelled = false
        var dragEnded = false

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDragEnd = { dragEnded = true },
            onDragCancel = { dragCancelled = true },
        ) {
            performTouchInput {
                down(Offset(10f, 10f))
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 50)
                cancel()
            }
        }

        assertThat(dragStarted).isTrue()
        assertThat(dragCancelled).isTrue()
        assertThat(dragEnded).isFalse()
    }

    @Test
    fun mouse_clickWithoutMovement_doesNotTriggerDrag() {
        var dragStarted = false
        var dragCount = 0

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, _ -> dragCount++ },
        ) {
            performMouseInput { click() }
        }

        assertThat(dragStarted).isFalse()
        assertThat(dragCount).isEqualTo(0)
    }

    @Test
    fun mouse_movementWithinSlop_doesNotTriggerDrag() {
        var dragStarted = false
        var dragCount = 0

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, _ -> dragCount++ },
        ) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                // Move by less than mouse touch slop (which is 0.25f of standard touch slop).
                val tinySlop = (viewConfiguration.touchSlop * 0.25f) * 0.5f
                moveTo(Offset(10f + tinySlop, 10f))
                release()
            }
        }

        assertThat(dragStarted).isFalse()
        assertThat(dragCount).isEqualTo(0)
    }

    @Test
    fun mouse_movementExceedingSlop_triggersDragStartWithIsMouseTrue() {
        var dragStarted = false
        var receivedIsMouse: Boolean? = null
        var dragEnded = false

        runGestures(
            onDragStart = { _, isMouse ->
                dragStarted = true
                receivedIsMouse = isMouse
            },
            onDragEnd = { dragEnded = true },
        ) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                // Exceed the mouse touch slop threshold.
                val exceedingSlop = (viewConfiguration.touchSlop * 0.25f) + 5f
                moveTo(Offset(10f + exceedingSlop, 10f))
                release()
            }
        }

        assertThat(dragStarted).isTrue()
        assertThat(receivedIsMouse).isTrue()
        assertThat(dragEnded).isTrue()
    }

    @Test
    fun mouse_continuousDrag_accumulatesDeltaOffsets() {
        var dragStarted = false
        var totalDragAmount = Offset.Zero
        var dragEnded = false

        runGestures(
            onDragStart = { _, _ -> dragStarted = true },
            onDrag = { _, dragAmount -> totalDragAmount += dragAmount },
            onDragEnd = { dragEnded = true },
        ) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                val exceedingSlop = (viewConfiguration.touchSlop * 0.25f) + 5f
                moveTo(Offset(10f + exceedingSlop, 10f))
                moveTo(Offset(10f + exceedingSlop + 15f, 25f))
                release()
            }
        }

        assertThat(dragStarted).isTrue()
        assertThat(totalDragAmount.x).isGreaterThan(0f)
        assertThat(totalDragAmount.y).isEqualTo(15f)
        assertThat(dragEnded).isTrue()
    }

    @Test
    fun shouldConsumeEvents_true_consumesChanges() {
        var lastChange: PointerInputChange? = null

        runGestures(onDrag = { change, _ -> lastChange = change }, shouldConsumeEvents = true) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                val exceedingSlop = (viewConfiguration.touchSlop * 0.25f) + 10f
                moveTo(Offset(10f + exceedingSlop, 10f))
                release()
            }
        }

        assertThat(lastChange).isNotNull()
        assertThat(lastChange!!.isConsumed).isTrue()
    }

    @Test
    fun shouldConsumeEvents_false_leavesChangesUnconsumed() {
        var lastChange: PointerInputChange? = null

        runGestures(onDrag = { change, _ -> lastChange = change }, shouldConsumeEvents = false) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                val exceedingSlop = (viewConfiguration.touchSlop * 0.25f) + 10f
                moveTo(Offset(10f + exceedingSlop, 10f))
                release()
            }
        }

        assertThat(lastChange).isNotNull()
        assertThat(lastChange!!.isConsumed).isFalse()
    }

    @Test
    fun mouse_movementExceedingSlop_dispatchesOverSlopOnFirstDrag() {
        var firstDragAmount: Offset? = null

        runGestures(
            onDrag = { _, dragAmount ->
                if (firstDragAmount == null) {
                    firstDragAmount = dragAmount
                }
            }
        ) {
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                val mouseSlop = viewConfiguration.touchSlop * 0.25f
                val excess = 10f
                moveTo(Offset(10f + mouseSlop + excess, 10f))
                release()
            }
        }

        assertThat(firstDragAmount).isNotNull()
        // Over-slop should be the movement beyond slop (~10f in x direction), not the full
        // displacement (~touchSlop*0.25f + 10f).
        assertThat(firstDragAmount!!.x).isWithin(0.5f).of(10f)
        assertThat(firstDragAmount!!.y).isEqualTo(0f)
    }

    @Test
    fun dynamicCallbackUpdate_updatesHandlerWithoutRestarting() {
        var startCount1 = 0
        var startCount2 = 0
        var currentHandler by mutableStateOf({ _: Offset, _: Boolean -> startCount1++ })

        runGestures(onDragStart = { offset, isMouse -> currentHandler(offset, isMouse) }) {
            // First gesture triggers handler 1.
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                moveTo(Offset(30f, 30f))
                release()
            }

            assertThat(startCount1).isEqualTo(1)
            assertThat(startCount2).isEqualTo(0)

            // Hot-swap handler to handler 2.
            currentHandler = { _, _ -> startCount2++ }
            composeTestRule.waitForIdle()

            // Second gesture triggers handler 2.
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                moveTo(Offset(30f, 30f))
                release()
            }

            assertThat(startCount1).isEqualTo(1)
            assertThat(startCount2).isEqualTo(1)
        }
    }

    @Test
    fun coroutineCancellation_whileDragging_triggersOnDragCancel() {
        var dragCancelled = false
        var showBox by mutableStateOf(true)

        runGestures(isVisible = { showBox }, onDragCancel = { dragCancelled = true }) {
            // Start mouse drag.
            performMouseInput {
                moveTo(Offset(10f, 10f))
                press()
                moveTo(Offset(40f, 40f))
            }

            // Remove from composition while dragging to cause coroutine cancellation.
            showBox = false
            composeTestRule.waitForIdle()

            assertThat(dragCancelled).isTrue()
        }
    }

    private fun runGestures(
        isVisible: () -> Boolean = { true },
        onDragStart: (Offset, Boolean) -> Unit = { _, _ -> },
        onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> },
        onDragEnd: () -> Unit = {},
        onDragCancel: () -> Unit = {},
        shouldConsumeEvents: Boolean = true,
        block: SemanticsNodeInteraction.() -> Unit,
    ) {
        composeTestRule.setContent {
            if (isVisible()) {
                Box(
                    Modifier.testTag("box")
                        .size(100.dp)
                        .pointerDragGestures(
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                            shouldConsumeEvents = shouldConsumeEvents,
                        )
                )
            }
        }
        composeTestRule.onNodeWithTag("box").block()
    }
}
