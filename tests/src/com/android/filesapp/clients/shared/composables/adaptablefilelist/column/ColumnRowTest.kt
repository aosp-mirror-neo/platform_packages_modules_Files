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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.ROW_DISABLED_ALPHA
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
import com.android.filesapp.tests.extensions.assertDoesNotHaveFocusRing
import com.android.filesapp.tests.extensions.assertHasFocusRing
import com.android.filesapp.tests.extensions.assertItemOpacity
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
import org.mockito.kotlin.verifyNoInteractions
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
        interactionState: State<ItemInteractionState> =
            mutableStateOf(ItemInteractionState.Unselected()),
        onIntentHandler: (ItemIntent) -> Unit = {},
    ): ListItemScope =
        object : ListItemScope {
            override val item: Item = item
            override val interactionState = interactionState
            override val hideBottomDivider = false
            override val onIntent = onIntentHandler
        }

    private fun withColumnRow(
        item: Item = testItem,
        interactionState: ItemInteractionState = ItemInteractionState.Unselected(),
        selectionMode: SelectionMode = SelectionMode.Multi,
        selectedItems: Set<Item> = emptySet(),
        selection: Selection<Item> = mock(),
        isWindowFocused: Boolean = true,
        onIntent: (ItemIntent) -> Unit = mock(),
        block: ((ItemIntent) -> Unit) -> Unit = {},
    ) {
        withColumnRow(
            item = item,
            interactionState = mutableStateOf(interactionState),
            selectionMode = selectionMode,
            selectedItems = selectedItems,
            selection = selection,
            isWindowFocused = isWindowFocused,
            onIntent = onIntent,
            block = block,
        )
    }

    private fun withColumnRow(
        item: Item = testItem,
        interactionState: MutableState<ItemInteractionState>,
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
    fun interactionOnThumbnail_touch_whenNoSelection_triggersActivate() {
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun interactionOnThumbnail_touch_whenSelectionActive_triggersToggle() {
        withColumnRow(selectedItems = setOf(testItem)) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenNoSelection_triggersSingleSelect() {
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenSingleSelectActive_triggersSingleSelect() {
        withColumnRow(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_whenMultiSelectActive_triggersSingleSelect() {
        withColumnRow(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun interactionOnThumbnail_mouseCtrlClick_whenNoSelection_triggersToggle() {
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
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
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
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
            verify(onIntent).invoke(ItemIntent.RangeSelect())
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
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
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
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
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
        withColumnRow(interactionState = ItemInteractionState.Unselected()) { onIntent ->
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

    @Test
    fun row_showsFocusRing_whenInteractionStateHasFocusRing() {
        withColumnRow(interactionState = ItemInteractionState.Unselected(showFocusRing = true)) {
            composeTestRule.assertHasFocusRing(TEST_DISPLAY_NAME)
        }
    }

    @Test
    fun row_doesNotShowFocusRing_whenInteractionStateDoesNotHaveFocusRing() {
        withColumnRow(interactionState = ItemInteractionState.Unselected(showFocusRing = false)) {
            composeTestRule.assertDoesNotHaveFocusRing(TEST_DISPLAY_NAME)
        }
    }

    @Test
    fun interactionState_disabled_hasDisabledOpacity() {
        withColumnRow(interactionState = ItemInteractionState.Disabled) {
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertItemOpacity(ROW_DISABLED_ALPHA)
        }
    }

    @Test
    fun interactionState_disabled_ignoresInteractions() {
        withColumnRow(interactionState = ItemInteractionState.Disabled) { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { longClick() }
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { click() }
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { doubleClick() }
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performKeyInput {
                pressKey(Key.Enter)
                keyDown(Key.CtrlLeft)
                pressKey(Key.Spacebar)
                keyUp(Key.CtrlLeft)
            }
            verifyNoInteractions(onIntent)
        }
    }

    @Test
    fun interactionState_whenReEnabled_acceptsInteractions() {
        val state = mutableStateOf<ItemInteractionState>(ItemInteractionState.Disabled)
        val onIntent: (ItemIntent) -> Unit = mock()

        withColumnRow(interactionState = state, onIntent = onIntent) {
            // While disabled, touch interactions are ignored
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }
            verifyNoInteractions(onIntent)

            // Re-enable item
            state.value = ItemInteractionState.Unselected()
            composeTestRule.waitForIdle()

            // Interactions work after re-enabling
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun interactionState_disabled_isNotFocusable() {
        withColumnRow(interactionState = ItemInteractionState.Disabled) {
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText(TEST_DISPLAY_NAME))))
                .assertDoesNotExist()
        }
    }

    companion object {
        private const val TEST_DISPLAY_NAME = "test_file.txt"
    }
}
