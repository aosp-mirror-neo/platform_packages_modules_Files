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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.ItemSelectionState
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
import com.android.filesapp.shared.capability.ParentQueryable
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
            capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
        )

    private fun withGridItem(
        item: Item = testItem,
        selectionState: ItemSelectionState = ItemSelectionState.None,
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
                val state = remember { mutableStateOf(selectionState) }
                GridItem(item, state, onIntent)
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
                capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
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
        withGridItem(selectionState = ItemSelectionState.None) { onIntent ->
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
        withGridItem(selectionState = ItemSelectionState.None) { onIntent ->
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
        withGridItem(selectionState = ItemSelectionState.None) { onIntent ->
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

    companion object {
        private const val TEST_FILE_NAME = "test_file.txt"
        private const val TEST_DIR_NAME = "test_dir"
    }
}
