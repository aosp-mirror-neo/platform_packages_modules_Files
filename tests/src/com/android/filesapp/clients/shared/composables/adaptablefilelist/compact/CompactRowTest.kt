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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import android.content.Context
import android.text.format.Formatter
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
import com.google.common.truth.Truth.assertThat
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
class CompactRowTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zoneId = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-17T10:00:00Z"), zoneId)

    private val testItem =
        File(
            id = ItemId(DataSourceName("source"), "1", 0),
            displayName = "test_file.txt",
            mimeType = MimeType.File.Type("text", "plain"),
            size = 1024L,
            lastModifiedMs = fixedClock.millis(),
            capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
        )

    private fun createTestScope(
        item: Item = testItem,
        selectionState: ItemSelectionState = ItemSelectionState.None,
        isFirst: Boolean = false,
        isLast: Boolean = false,
        onIntentHandler: (ItemIntent) -> Unit = mock(),
    ): ListItemScope =
        object : ListItemScope {
            override val item: Item = item
            override val selectionState = mutableStateOf(selectionState)
            override val isFirst: Boolean = isFirst
            override val isLast: Boolean = isLast
            override val onIntent = onIntentHandler
        }

    /**
     * Helper to render CompactRow inside a test composition with mocked dependencies
     *
     * @param selectionState The visual select state of the row under test
     * @param selectionMode The active mode of the mock selection manager
     */
    private fun withCompactRow(
        item: Item = testItem,
        selectionState: ItemSelectionState = ItemSelectionState.None,
        selectionMode: SelectionMode = SelectionMode.Multi,
        selectedItems: Set<Item> = emptySet(),
        selection: Selection<Item> = mock(),
        isFirst: Boolean = false,
        isLast: Boolean = false,
        isWindowFocused: Boolean = true,
        onIntent: (ItemIntent) -> Unit = mock(),
        block: () -> Unit = {},
    ) {
        val scope =
            createTestScope(
                item = item,
                selectionState = selectionState,
                isFirst = isFirst,
                isLast = isLast,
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
                with(scope) { CompactRow() }
            }
        }
        block()
    }

    @Test
    fun displayName_isDisplayed() {
        withCompactRow { composeTestRule.onNodeWithText("test_file.txt").assertExists() }
    }

    @Test
    fun subtitle_isDisplayed() {
        val timePattern = context.getString(R.string.last_modified_time)
        val expectedTime =
            LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

        // We check for "txt" and the formatted size and the date, targeting the specific subtitle
        // pattern.
        val expectedSize = Formatter.formatShortFileSize(context, 1024L)
        val expectedSubtitle = "txt • $expectedSize • $expectedTime"

        withCompactRow { composeTestRule.onNodeWithText(expectedSubtitle).assertExists() }
    }

    @Test
    fun subtitle_directory_showsFolderAndDate() {
        val directoryItem =
            Directory(
                id = ItemId(DataSourceName("source"), "2", 0),
                displayName = "test_dir",
                lastModifiedMs = fixedClock.millis(),
                capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
            )

        withCompactRow(item = directoryItem) {
            val folderText = context.getString(R.string.folder_type)
            val timePattern = context.getString(R.string.last_modified_time)
            val expectedTime =
                LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

            composeTestRule.onNodeWithText(folderText, substring = true).assertExists()
            composeTestRule.onNodeWithText(expectedTime, substring = true).assertExists()
            // Size should be omitted for directories
            composeTestRule
                .onNodeWithText(context.getString(R.string.empty_size))
                .assertDoesNotExist()
        }
    }

    @Test
    fun touchTapOnThumbnail_whenSingleSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchTapOnThumbnail_whenMultiSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchTapOnRow_whenNoSelection_triggersActivate() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Activate)
        }
    }

    @Test
    fun touchTapOnRow_whenSelectionActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectedItems = setOf(testItem), onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenNoSelection_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(
            selectionState = ItemSelectionState.None,
            onIntent = { receivedIntent = it },
        ) {
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenSingleSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun touchLongPress_whenMultiSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnThumbnail_whenNoSelection_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(
            selectionState = ItemSelectionState.None,
            onIntent = { receivedIntent = it },
        ) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnThumbnail_whenSingleSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnThumbnail_whenMultiSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseShiftClickOnThumbnail_whenNoSelection_triggersRangeSelect() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(
            selectionState = ItemSelectionState.None,
            onIntent = { receivedIntent = it },
        ) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnThumbnail_whenSingleSelectActive_triggersRangeSelect() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseShiftClickOnThumbnail_whenMultiSelectActive_triggersRangeSelect() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.ClearAndRangeSelect)
        }
    }

    @Test
    fun mouseCtrlShiftClickOnThumbnail_triggersRangeSelect() {
        // Verifies that Ctrl + Shift + Mouse Click on thumbnail issues a RangeSelect
        // intent without clearing previous selections.
        var receivedIntent: ItemIntent? = null

        withCompactRow(
            selectionState = ItemSelectionState.None,
            onIntent = { receivedIntent = it },
        ) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key {
                    keyDown(Key.CtrlLeft)
                    keyDown(Key.ShiftLeft)
                }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.RangeSelect)
        }
    }

    @Test
    fun mouseDoubleClickOnThumbnail_triggersActivate() {
        val intents = mutableListOf<ItemIntent>()

        withCompactRow(onIntent = { intents.add(it) }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { doubleClick() }
            assertThat(intents).contains(ItemIntent.Activate)
        }
    }

    @Test
    fun mouseCtrlClickOnThumbnail_whenNoSelection_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(
            selectionState = ItemSelectionState.None,
            onIntent = { receivedIntent = it },
        ) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnThumbnail_whenSingleSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseCtrlClickOnThumbnail_whenMultiSelectActive_triggersToggle() {
        var receivedIntent: ItemIntent? = null

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = { receivedIntent = it }) {
            composeTestRule.onNodeWithTag("thumbnail_image").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
            }
            assertThat(receivedIntent).isEqualTo(ItemIntent.Toggle)
        }
    }

    @Test
    fun mouseClickOnRow_triggersSingleSelect() {
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMouseInput { click() }
            verify(onIntent).invoke(ItemIntent.SingleSelect)
        }
    }

    @Test
    fun mouseCtrlClickOnRow_whenNoSelection_triggersToggle() {
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionState = ItemSelectionState.None, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionState = ItemSelectionState.None, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionMode = SelectionMode.Single, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val onIntent: (ItemIntent) -> Unit = mock()

        withCompactRow(selectionMode = SelectionMode.Multi, onIntent = onIntent) {
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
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
        val intents = mutableListOf<ItemIntent>()

        withCompactRow(onIntent = { intents.add(it) }) {
            composeTestRule.onNodeWithText("test_file.txt").performMouseInput { doubleClick() }
            assertThat(intents).contains(ItemIntent.Activate)
        }
    }

    @Test
    fun selectionState_highlighted_whenWindowFocused_rendersRow() {
        withCompactRow(selectionState = ItemSelectionState.Highlighted, isWindowFocused = true) {
            composeTestRule.onNodeWithText("test_file.txt").assertExists()
        }
    }

    @Test
    fun selectionState_highlighted_whenWindowNotFocused_rendersRow() {
        withCompactRow(selectionState = ItemSelectionState.Highlighted, isWindowFocused = false) {
            composeTestRule.onNodeWithText("test_file.txt").assertExists()
        }
    }

    @Test
    fun selectionState_checkSelect_whenWindowFocused_rendersRow() {
        withCompactRow(selectionState = ItemSelectionState.CheckSelect, isWindowFocused = true) {
            composeTestRule.onNodeWithText("test_file.txt").assertExists()
        }
    }

    @Test
    fun selectionState_checkSelect_whenWindowNotFocused_rendersRow() {
        withCompactRow(selectionState = ItemSelectionState.CheckSelect, isWindowFocused = false) {
            composeTestRule.onNodeWithText("test_file.txt").assertExists()
        }
    }
}
