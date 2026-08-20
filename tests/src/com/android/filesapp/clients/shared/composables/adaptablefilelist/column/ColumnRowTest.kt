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

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class ColumnRowTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val zoneId = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-17T10:00:00Z"), zoneId)

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val testItem =
        File(
            id = ItemId(DataSourceName("source"), "1", 0),
            displayName = TEST_DISPLAY_NAME,
            size = 1024L,
            lastModifiedMs = fixedClock.millis(),
            mimeType = MimeType.File.Type("text", "plain"),
            capabilities = ItemCapabilities.NONE,
        )

    private fun createTestScope(
        item: Item = testItem,
        interactionState: ItemInteractionState = ItemInteractionState.Unselected,
        onIntentHandler: (ItemIntent) -> Unit = {},
    ): ListItemScope =
        object : ListItemScope {
            override val item: Item = item
            override val interactionState = mutableStateOf(interactionState)
            override val hideBottomDivider = false
            override val onIntent = onIntentHandler
        }

    /**
     * Helper to render ColumnRow inside a test composition with mocked dependencies
     *
     * @param interactionState The visual interaction state of the row under test
     * @param selectionMode The active mode of the mock selection manager
     */
    private fun withColumnRow(
        item: Item = testItem,
        interactionState: ItemInteractionState = ItemInteractionState.Unselected,
        selectionMode: SelectionMode = SelectionMode.Multi,
        selectedItems: Set<Item> = emptySet(),
        selection: Selection<Item> = mock(),
        isWindowFocused: Boolean = true,
        onIntent: (ItemIntent) -> Unit = mock(),
        block: ((ItemIntent) -> Unit) -> Unit = {},
    ) {
        val scope =
            createTestScope(
                item = item,
                interactionState = interactionState,
                onIntentHandler = onIntent,
            )
        whenever(selection.state)
            .thenReturn(
                MutableStateFlow(
                    SelectionState(items = selectedItems, selectionMode = selectionMode)
                )
            )
        composeTestRule.setContent {
            val defaultWindowInfo = LocalWindowInfo.current
            val customWindowInfo =
                object : WindowInfo {
                    override val isWindowFocused: Boolean = isWindowFocused
                    override val containerSize = defaultWindowInfo.containerSize
                }
            CompositionLocalProvider(
                LocalClock provides fixedClock,
                LocalSelection provides selection,
                LocalWindowInfo provides customWindowInfo,
            ) {
                with(scope) { ColumnRow() }
            }
        }
        block(onIntent)
    }

    @Test
    fun displayName_isDisplayed() {
        withColumnRow { composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists() }
    }

    @Test
    fun date_isToday_showsTime() {
        // TODO(b/505228163): Switch to a locale specific pattern instead of strings.
        val timePattern = context.getString(R.string.last_modified_time)
        val todayTime = LocalDateTime.now(fixedClock)
        val expectedTime = todayTime.format(DateTimeFormatter.ofPattern(timePattern))

        withColumnRow(item = testItem.copy(lastModifiedMs = fixedClock.millis())) {
            composeTestRule.onNodeWithText(expectedTime).assertExists()
        }
    }

    @Test
    fun date_isNotToday_showsDate() {
        // TODO(b/505228163): Switch to a locale specific pattern instead of strings.
        val datePattern = context.getString(R.string.last_modified_date)
        val lastYear = LocalDateTime.now(fixedClock).minusYears(1)
        val lastYearMs = lastYear.atZone(zoneId).toInstant().toEpochMilli()
        val expectedDate = lastYear.format(DateTimeFormatter.ofPattern(datePattern))

        withColumnRow(item = testItem.copy(lastModifiedMs = lastYearMs)) {
            composeTestRule.onNodeWithText(expectedDate).assertExists()
        }
    }

    @Test
    fun interactionOnThumbnail_touch_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_touch_whenSingleSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_touch_whenMultiSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenSingleSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenMultiSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseCtrlClick_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseCtrlClick_whenSingleSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseCtrlClick_whenMultiSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseShiftClick_whenNoSelection_triggersRangeSelect() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseShiftClick_whenSingleSelectActive_triggersRangeSelect() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseShiftClick_whenMultiSelectActive_triggersRangeSelect() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseCtrlShiftClick_triggersRangeSelect() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key {
                    keyDown(Key.CtrlLeft)
                    keyDown(Key.ShiftLeft)
                }
                mouse { click() }
            }
            verify(onIntent).invoke(ItemIntent.RangeSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseDoubleClick_triggersActivate() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { doubleClick() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun tap_whenNoSelection_triggersActivate() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }

            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun tap_whenSelectionActive_triggersToggle() {
        withColumnRow(selectedItems = setOf(testItem)) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }

            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongClick_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { longClick() }

            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongClick_whenSingleSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { longClick() }

            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongClick_whenMultiSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { longClick() }

            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnRow_triggersSingleSelect() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { click() }

            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun mouseCtrlClickOnRow_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnRow_whenSingleSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnRow_whenMultiSelectActive_triggersToggle() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseShiftClickOnRow_whenNoSelection_triggersRangeSelect() {
        withColumnRow(interactionState = ItemInteractionState.Unselected) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnRow_whenSingleSelectActive_triggersRangeSelect() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnRow_whenMultiSelectActive_triggersRangeSelect() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseDoubleClick_triggersActivate() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { doubleClick() }

            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun selectionState_highlighted_whenWindowFocused_rendersRow() {
        withColumnRow(
            interactionState = ItemInteractionState.Selected(showCheckbox = false),
            isWindowFocused = true,
        ) {
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists()
        }
    }

    @Test
    fun selectionState_highlighted_whenWindowNotFocused_rendersRow() {
        withColumnRow(
            interactionState = ItemInteractionState.Selected(showCheckbox = false),
            isWindowFocused = false,
        ) {
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists()
        }
    }

    @Test
    fun selectionState_checkSelect_whenWindowFocused_rendersRow() {
        withColumnRow(
            interactionState = ItemInteractionState.Selected(showCheckbox = true),
            isWindowFocused = true,
        ) {
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists()
        }
    }

    @Test
    fun selectionState_checkSelect_whenWindowNotFocused_rendersRow() {
        withColumnRow(
            interactionState = ItemInteractionState.Selected(showCheckbox = true),
            isWindowFocused = false,
        ) {
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists()
        }
    }

    companion object {
        private const val TEST_DISPLAY_NAME = "test_file.txt"
    }
}
