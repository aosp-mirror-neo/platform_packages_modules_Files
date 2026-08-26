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

package com.android.filesapp.clients.shared.composables.filegrid

import android.content.Context
import android.text.format.Formatter
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.GRID_DISABLED_ALPHA
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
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
class GridItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zoneId = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-17T10:00:00Z"), zoneId)

    private val testItem =
        File(
            id = ItemId(DataSourceName("source"), "1", 0),
            displayName = TEST_FILE_NAME,
            size = 1024L,
            lastModifiedMs = fixedClock.millis(),
            mimeType = MimeType.File.Type("text", "plain"),
            capabilities = ItemCapabilities.NONE,
        )

    private fun withGridItem(
        item: Item = testItem,
        interactionState: ItemInteractionState = ItemInteractionState.Unselected(),
        selectionMode: SelectionMode = SelectionMode.Multi,
        selectedItems: Set<Item> = emptySet(),
        onIntent: (ItemIntent) -> Unit = mock(),
        block: ((ItemIntent) -> Unit) -> Unit,
    ) {
        withGridItem(
            item = item,
            interactionState = mutableStateOf(interactionState),
            selectionMode = selectionMode,
            selectedItems = selectedItems,
            onIntent = onIntent,
            block = block,
        )
    }

    private fun withGridItem(
        item: Item = testItem,
        interactionState: MutableState<ItemInteractionState>,
        selectionMode: SelectionMode = SelectionMode.Multi,
        selectedItems: Set<Item> = emptySet(),
        onIntent: (ItemIntent) -> Unit = mock(),
        block: ((ItemIntent) -> Unit) -> Unit,
    ) {
        val selection = mock<Selection<Item>>()
        whenever(selection.state)
            .thenReturn(
                MutableStateFlow(
                    SelectionState(items = selectedItems, selectionMode = selectionMode)
                )
            )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalClock provides fixedClock,
                LocalSelection provides selection,
            ) {
                GridItem(item, interactionState, onIntent)
            }
        }
        block(onIntent)
    }

    @Test
    fun displayName_isDisplayed() {
        withGridItem { composeTestRule.onNodeWithText(TEST_FILE_NAME).assertExists() }
    }

    @Test
    fun subtitle_isDisplayed() {
        val timePattern = context.getString(R.string.last_modified_time)
        val expectedTime =
            LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

        val expectedSize = Formatter.formatShortFileSize(context, 1024L)
        val expectedSubtitle = "$expectedSize • $expectedTime"

        withGridItem { composeTestRule.onNodeWithText(expectedSubtitle).assertExists() }
    }

    @Test
    fun subtitle_directory_showsDateOnly() {
        val directoryItem =
            Directory(
                id = ItemId(DataSourceName("source"), "2", 0),
                displayName = TEST_DIR_NAME,
                lastModifiedMs = fixedClock.millis(),
                capabilities = ItemCapabilities.NONE,
            )

        val timePattern = context.getString(R.string.last_modified_time)
        val expectedTime =
            LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

        withGridItem(item = directoryItem) {
            composeTestRule.onNodeWithText(expectedTime).assertExists()
            // Size should be omitted for directories.
            composeTestRule
                .onNodeWithText(context.getString(R.string.empty_size))
                .assertDoesNotExist()
        }
    }

    @Test
    fun touchTapOnItem_whenNoSelection_triggersActivate() {
        withGridItem { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun touchTapOnItem_whenSelectionActive_triggersToggle() {
        withGridItem(selectedItems = setOf(testItem)) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenNoSelection_triggersToggle() {
        withGridItem(interactionState = ItemInteractionState.Unselected()) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { longClick() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenSingleSelectActive_triggersToggle() {
        withGridItem(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { longClick() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenMultiSelectActive_triggersToggle() {
        withGridItem(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { longClick() }
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnItem_triggersSingleSelect() {
        withGridItem { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun mouseCtrlClickOnItem_whenNoSelection_triggersToggle() {
        withGridItem(interactionState = ItemInteractionState.Unselected()) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnItem_whenSingleSelectActive_triggersToggle() {
        withGridItem(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnItem_whenMultiSelectActive_triggersToggle() {
        withGridItem(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseShiftClickOnItem_whenNoSelection_triggersRangeSelect() {
        withGridItem(interactionState = ItemInteractionState.Unselected()) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnItem_whenSingleSelectActive_triggersRangeSelect() {
        withGridItem(selectionMode = SelectionMode.Single) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            // Only 1 select intent should be invoked
            verify(onIntent, never()).invoke(ItemIntent.SingleSelect)
            verify(onIntent).invoke(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnItem_whenMultiSelectActive_triggersRangeSelect() {
        withGridItem(selectionMode = SelectionMode.Multi) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMultiModalInput {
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
        withGridItem { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMouseInput { doubleClick() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun item_showsFocusRing_whenInteractionStateHasFocusRing() {
        withGridItem(interactionState = ItemInteractionState.Unselected(showFocusRing = true)) {
            composeTestRule.assertHasFocusRing(TEST_FILE_NAME)
        }
    }

    @Test
    fun item_doesNotShowFocusRing_whenInteractionStateDoesNotHaveFocusRing() {
        withGridItem(interactionState = ItemInteractionState.Unselected(showFocusRing = false)) {
            composeTestRule.assertDoesNotHaveFocusRing(TEST_FILE_NAME)
        }
    }

    @Test
    fun interactionState_disabled_hasDisabledOpacity() {
        withGridItem(interactionState = ItemInteractionState.Disabled) {
            composeTestRule.onNodeWithText(TEST_FILE_NAME).assertItemOpacity(GRID_DISABLED_ALPHA)
        }
    }

    @Test
    fun interactionState_disabled_ignoresInteractions() {
        withGridItem(interactionState = ItemInteractionState.Disabled) { onIntent ->
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { click() }
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { longClick() }
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMouseInput { click() }
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performMouseInput { doubleClick() }
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performKeyInput {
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

        withGridItem(interactionState = state, onIntent = onIntent) {
            // While disabled, touch interactions are ignored
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { click() }
            verifyNoInteractions(onIntent)

            // Re-enable item
            state.value = ItemInteractionState.Unselected()
            composeTestRule.waitForIdle()

            // Interactions work after re-enabling
            composeTestRule.onNodeWithText(TEST_FILE_NAME).performTouchInput { click() }
            verify(onIntent).invoke(ItemIntent.Activate)
        }
    }

    @Test
    fun interactionState_disabled_isNotFocusable() {
        withGridItem(interactionState = ItemInteractionState.Disabled) {
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText(TEST_FILE_NAME))))
                .assertDoesNotExist()
        }
    }

    companion object {
        private const val TEST_FILE_NAME = "test_file.txt"
        private const val TEST_DIR_NAME = "test_dir"
    }
}
