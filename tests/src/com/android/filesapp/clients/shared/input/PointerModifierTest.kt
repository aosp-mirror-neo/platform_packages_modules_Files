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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PointerModifierTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun touch_tap_firesCallback() {
        var tapCount = 0
        runGestures(touch = TouchInputHandler(onTap = { tapCount++ })) {
            performTouchInput { click() }
        }

        assertThat(tapCount).isEqualTo(1)
    }

    @Test
    fun touch_longPress_firesCallback() {
        var longPressCount = 0
        runGestures(touch = TouchInputHandler(onLongPress = { longPressCount++ })) {
            performTouchInput { longClick() }
        }

        assertThat(longPressCount).isEqualTo(1)
    }

    @Test
    fun mouse_singleClick_firesCallback() {
        var clickCount = 0
        runGestures(mouse = MouseInputHandler(onSingleClick = { clickCount++ })) {
            performMouseInput { click() }
        }

        assertThat(clickCount).isEqualTo(1)
    }

    @Test
    fun mouse_doubleClick_firesBothCallbacks() {
        var singleClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClickCount++ },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            performMouseInput { doubleClick() }
        }

        assertThat(singleClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(1)
    }

    @Test
    fun mouse_twoClicksWithinTouchSlop_firesSingleClickAndDoubleClick() {
        var singleClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClickCount++ },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            performMouseInput {
                click(position = Offset(10f, 10f))
                click(position = Offset(12f, 12f))
            }
        }

        assertThat(singleClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(1)
    }

    @Test
    fun mouse_twoClicksFarApart_firesTwoSingleClicks() {
        var singleClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClickCount++ },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            performMouseInput {
                click(position = Offset(10f, 10f))
                val farApart = viewConfiguration.touchSlop + 50f
                click(position = Offset(farApart, farApart))
            }
        }

        assertThat(singleClickCount).isEqualTo(2)
        assertThat(doubleClickCount).isEqualTo(0)
    }

    @Test
    fun mouse_followedByTouch_firesBothCallbacks() {
        var singleClickCount = 0
        var tapCount = 0
        runGestures(
            touch = TouchInputHandler(onTap = { tapCount++ }),
            mouse = MouseInputHandler(onSingleClick = { singleClickCount++ }),
        ) {
            performMouseInput { click() }
            performTouchInput { click() }
        }

        assertThat(singleClickCount).isEqualTo(1)
        assertThat(tapCount).isEqualTo(1)
    }

    @Test
    fun mouse_rightClick_firesCallback() {
        var rightClickCount = 0
        runGestures(mouse = MouseInputHandler(onRightClick = { rightClickCount++ })) {
            performMouseInput { rightClick() }
        }

        assertThat(rightClickCount).isEqualTo(1)
    }

    @Test
    fun mouse_leftFollowedByRight_firesSingleAndRightClick() {
        var singleClickCount = 0
        var rightClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClickCount++ },
                    onRightClick = { rightClickCount++ },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            performMouseInput {
                click() // Left click
                rightClick() // Right click
            }
        }

        assertThat(singleClickCount).isEqualTo(1)
        assertThat(rightClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(0)
    }

    @Test
    fun mouse_leftRightLeft_firesTwoSingleClicksAndRightClick() {
        var singleClickCount = 0
        var rightClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClickCount++ },
                    onRightClick = { rightClickCount++ },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            performMouseInput {
                click()
                rightClick()
                click()
            }
        }

        assertThat(singleClickCount).isEqualTo(2)
        assertThat(rightClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(0)
    }

    @Test
    fun mouse_ctrlClick_containsCtrlModifier() {
        var receivedModifiers: Set<KeyModifier>? = null
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClick -> receivedModifiers = singleClick.keyModifiers }
                )
        ) {
            performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
        }

        assertThat(receivedModifiers).containsExactly(KeyModifier.CTRL)
    }

    @Test
    fun mouse_twoCtrlClicks_firesCtrlClickAndDoubleClick() {
        var ctrlClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClick ->
                        if (KeyModifier.CTRL in singleClick.keyModifiers) {
                            ctrlClickCount++
                        }
                    },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            // The first click with Ctrl pressed dispatches SingleClick with CTRL modifier, and a
            // second click arriving within the double tap timeout dispatches DoubleClick.
            performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse {
                    click()
                    click()
                }
            }
        }

        assertThat(ctrlClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(1)
    }

    @Test
    fun mouse_shiftClick_containsShiftModifier() {
        var receivedModifiers: Set<KeyModifier>? = null
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClick -> receivedModifiers = singleClick.keyModifiers }
                )
        ) {
            performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
        }

        assertThat(receivedModifiers).containsExactly(KeyModifier.SHIFT)
    }

    @Test
    fun mouse_ctrlShiftClick_containsBothModifiers() {
        var receivedModifiers: Set<KeyModifier>? = null
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClick -> receivedModifiers = singleClick.keyModifiers }
                )
        ) {
            performMultiModalInput {
                key {
                    keyDown(Key.CtrlLeft)
                    keyDown(Key.ShiftLeft)
                }
                mouse { click() }
            }
        }

        assertThat(receivedModifiers).containsExactly(KeyModifier.CTRL, KeyModifier.SHIFT)
    }

    @Test
    fun mouse_twoShiftClicks_firesShiftClickAndDoubleClick() {
        var shiftClickCount = 0
        var doubleClickCount = 0
        runGestures(
            mouse =
                MouseInputHandler(
                    onSingleClick = { singleClick ->
                        if (KeyModifier.SHIFT in singleClick.keyModifiers) {
                            shiftClickCount++
                        }
                    },
                    onDoubleClick = { doubleClickCount++ },
                )
        ) {
            // The first click with Shift pressed dispatches SingleClick with SHIFT modifier, and a
            // second click arriving within the double tap timeout dispatches DoubleClick.
            performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse {
                    click()
                    click()
                }
            }
        }

        assertThat(shiftClickCount).isEqualTo(1)
        assertThat(doubleClickCount).isEqualTo(1)
    }

    private fun runGestures(
        touch: TouchInputHandler = TouchInputHandler {},
        mouse: MouseInputHandler = MouseInputHandler {},
        block: SemanticsNodeInteraction.() -> Unit,
    ) {
        composeTestRule.setContent {
            Box(Modifier.testTag("box").size(100.dp).pointerGestures(touch, mouse))
        }
        composeTestRule.onNodeWithTag("box").block()
    }
}
