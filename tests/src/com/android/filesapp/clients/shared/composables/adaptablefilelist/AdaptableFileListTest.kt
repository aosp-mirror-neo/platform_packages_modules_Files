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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.composables.fileview.ROW_DISABLED_ALPHA
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
import com.android.filesapp.tests.extensions.assertDoesNotHaveFocusRing
import com.android.filesapp.tests.extensions.assertHasFocusRing
import com.android.filesapp.tests.extensions.assertItemOpacity
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.android.filesapp.tests.extensions.performKeyPress
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class AdaptableFileListTest {

    @get:Rule val composeTestRule = createComposeRule()

    private fun createTestFiles(count: Int): List<Item> =
        (0 until count).map {
            createTestFile(
                id = "$it",
                displayName = "test_file_$it.txt",
                mimeType = MimeType.File.Type("text", "plain"),
                size = 1024L * (1L shl it),
                lastModifiedMs = 100000000L * (it + 1),
            )
        }

    private val systemClock = Clock.systemDefaultZone()

    private fun performClick(fileName: String, key: Key) {
        performClick(fileName, listOf(key))
    }

    private fun performClick(fileName: String, keyModifiers: List<Key> = emptyList()) {
        val matcher = isFocusable().and(hasAnyDescendant(hasText(fileName)))
        composeTestRule.onNode(matcher).performMultiModalInput {
            for (key in keyModifiers) {
                key { keyDown(key) }
            }
            mouse { click() }
            for (key in keyModifiers.asReversed()) {
                key { keyUp(key) }
            }
        }
    }

    private fun withAdaptableFileList(
        layout: Layout,
        items: List<Item> = createTestFiles(2),
        selection: SelectionImpl<Item> = SelectionImpl(),
        isDesktop: Boolean = false,
        isItemEnabled: ((Item) -> Boolean)? = null,
        block: (SelectionImpl<Item>) -> Unit,
    ) {
        val state =
            ItemsState(
                items =
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = items.asPagingSourceFactory(),
                        )
                        .flow
            )
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = isDesktop) {
                CompositionLocalProvider(
                    LocalSelection provides selection,
                    LocalClock provides systemClock,
                ) {
                    if (isItemEnabled != null) {
                        AdaptableFileList(
                            state = state,
                            layout = layout,
                            isItemEnabled = isItemEnabled,
                        )
                    } else {
                        AdaptableFileList(state = state, layout = layout)
                    }
                }
            }
        }
        block(selection)
    }

    @Test
    fun rowTap_triggersOnActivate_whenNoSelection() {
        val testFiles = createTestFiles(2)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Tap row body when nothing is selected (triggers activation)
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { click() }

            verify(onActivate).invoke(testFiles[0])
            assertThat(selection.selectedItems).isEmpty()
        }
    }

    @Test
    fun rowTap_togglesSelection_whenSingleSelectActive() {
        val testFiles = createTestFiles(2)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_0 when nothing is selected
            selection.toggle(testFiles[0], mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Tap test_file_1 when single-select is active (toggles selection on, preserving
            // previous selection)
            composeTestRule.onNodeWithText("test_file_1.txt").performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])
        }
    }

    @Test
    fun rowTap_togglesSelection_whenMultiSelectActive() {
        val testFiles = createTestFiles(2)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Multi select test_file_0 when nothing is selected
            selection.toggle(testFiles[0], mode = SelectionMode.Multi)
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Tap test_file_1 when multi-select is active (toggles selection on, preserving
            // previous selection)
            composeTestRule.onNodeWithText("test_file_1.txt").performTouchInput { click() }
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])

            // Tap test_file_0 when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFiles[1])
        }
    }

    @Test
    fun rowLongPress_togglesSelection_preservesPreviousSelectionOnTransitions() {
        val testFiles = createTestFiles(2)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Long press test_file_0 when nothing is selected (starts multi-select mode)
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { longClick() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario
            selection.toggle(testFiles[0], mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press test_file_0 when single-select is active on same item (toggles selection
            // off and transitions to multi-select mode)
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { longClick() }

            assertThat(selection.selectedItems).isEmpty()
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario for different item
            selection.toggle(testFiles[0], mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press test_file_1 when single-select is active (preserves previous selection and
            // transitions to multi-select mode)
            composeTestRule.onNodeWithText("test_file_1.txt").performTouchInput { longClick() }

            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Long press test_file_0 when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { longClick() }
            assertThat(selection.selectedItems).containsExactly(testFiles[1])

            // Long press test_file_1 when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file_1.txt").performTouchInput { longClick() }
            assertThat(selection.selectedItems).isEmpty()
        }
    }

    @Test
    fun rowClick_triggersSelection_whenNoSelection() {
        val testFiles = createTestFiles(2)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Click text_file_0 when nothing is selected (triggers selection)
            performClick("test_file_0.txt")

            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)
        }
    }

    @Test
    fun rowClick_triggersSelection_whenSingleSelectActive() {
        val testFiles = createTestFiles(2)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_1
            selection.toggle(testFiles[1], mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFiles[1])

            // Click text_file_0 (triggers single selection, clearing previous selection)
            performClick("test_file_0.txt")

            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)
        }
    }

    @Test
    fun rowClick_triggersSelection_whenMultiSelectActive() {
        val testFiles = createTestFiles(2)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Multi select test_file_1
            selection.toggle(testFiles[1], mode = SelectionMode.Multi)
            assertThat(selection.selectedItems).containsExactly(testFiles[1])

            // Click text_file_0 (triggers single selection, clearing previous selection)
            performClick("test_file_0.txt")

            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)
        }
    }

    @Test
    fun rowCtrlClick_togglesSelection_preservesPreviousSelectionOnTransitions() {
        val testFiles = createTestFiles(2)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Ctrl+Click test_file_0 when nothing is selected (starts multi-select mode)
            composeTestRule.onNodeWithText("test_file_0.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Select single item
            selection.toggle(testFiles[0], mode = SelectionMode.Single)
            assertThat(selection.state.value.items).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Ctrl+Click test_file_1 (preserves previous selection and transitions to multi-select
            // mode)
            composeTestRule.onNodeWithText("test_file_1.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Ctrl+Click test_file_0 after a delay to ensure double click not activated (toggles
            // selection off)
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.onNodeWithText("test_file_0.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }
            assertThat(selection.state.value.items).containsExactly(testFiles[1])

            // Ctrl+Click test_file_1 after a delay to ensure double click not activated (toggles
            // selection off)
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.onNodeWithText("test_file_1.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).isEmpty()
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_selectsRangeBetweenSingleSelectedItemAndTarget() {
        val testFiles = createTestFiles(3)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles, isDesktop = true) { selection ->
            // Single select test_file_0
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Shift+Click test_file_2
            performClick("test_file_2.txt", Key.ShiftLeft)

            // Range from test_file_0 to test_file_2 is selected in multi-select mode.
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_selectsRangeFromLastToggledOnItem() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Ctrl+Click test_file_0 to toggle it on
            performClick("test_file_0.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Ctrl+Click test_file_2 to toggle it on (anchor becomes 2, lead becomes 2)
            performClick("test_file_2.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[2])

            // Shift+Click test_file_4 selects range from anchor 2 to 4 (2, 3, 4) and deselects 0
            performClick("test_file_4.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[2], testFiles[3], testFiles[4])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_selectsRangeFromLastToggledOffItem_whenNoActiveRange() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Ctrl+Click test_file_0 to toggle it on
            performClick("test_file_0.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Ctrl+Click test_file_2 to toggle it on
            performClick("test_file_2.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[2])

            // Ctrl+Click test_file_0 to toggle it off (no active multi-item range, so anchor
            // becomes
            // 0 and is marked deselected)
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_0.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[2])

            // Shift+Click test_file_4 selects range from anchor 0 to 4 excluding deselected anchor
            // 0: 1, 2, 3, 4
            performClick("test_file_4.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[1], testFiles[2], testFiles[3], testFiles[4])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_withItemToggledOffOutsideRange_updatesAnchorToToggledOffItem() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_0 (anchor = 0, lead = 0)
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Shift+Click test_file_2 -> selects 0..2 (anchor = 0, lead = 2)
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_2.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])

            // Ctrl+Click test_file_4 to toggle it on
            performClick("test_file_4.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2], testFiles[4])

            // Ctrl+Click test_file_4 to toggle it off -> outside range 0..2, so anchor becomes 4
            // and is marked deselected
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_4.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])

            // Shift+Click test_file_1 -> selects range from anchor 4 to 1 excluding deselected
            // anchor 4: 1, 2, 3
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_1.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[1], testFiles[2], testFiles[3])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_withItemToggledOffInsideRange_preservesOriginalAnchor() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_0 (anchor = 0, lead = 0)
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Shift+Click test_file_3 -> selects 0..3 (anchor = 0, lead = 3)
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_3.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2], testFiles[3])

            // Ctrl+Click test_file_2 to deselect it -> inside range 0..3, so anchor remains 0, lead
            // = 2
            performClick("test_file_2.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[3])

            // Shift+Click test_file_4 -> selects range from preserved anchor 0 to 4 (0..4)
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_4.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(
                    testFiles[0],
                    testFiles[1],
                    testFiles[2],
                    testFiles[3],
                    testFiles[4],
                )
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_adjustingRange_deselectsItemsOutsideNewRange() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_0
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Shift+Click test_file_4 -> selects 0..4
            performClick("test_file_4.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(
                    testFiles[0],
                    testFiles[1],
                    testFiles[2],
                    testFiles[3],
                    testFiles[4],
                )

            // Shift+Click test_file_2 -> adjusts range to 0..2
            performClick("test_file_2.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_switchingDirection_deselectsOldRangeAndSelectsNewRange() {
        val testFiles = createTestFiles(5)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Single select test_file_2
            performClick("test_file_2.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[2])

            // Shift+Click test_file_0 -> selects 0, 1, 2
            performClick("test_file_0.txt", Key.ShiftLeft)
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])

            // Shift+Click test_file_4 -> switches direction across anchor 2 to select 2, 3, 4 and
            // deselect 0, 1, 2
            performClick("test_file_4.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[2], testFiles[3], testFiles[4])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_withMultipleSelectedItems_replacesSelectionWithRange() {
        val testFiles = createTestFiles(4)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Ctrl+Click test_file_0 to toggle it on
            performClick("test_file_0.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Ctrl+Click test_file_1 to toggle it on (1 becomes anchor)
            performClick("test_file_1.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[1])

            // Shift+Click test_file_3. Should select 1..3 and deselect 0
            performClick("test_file_3.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[1], testFiles[2], testFiles[3])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_withoutAnchor_selectsRangeFromTopToClickedItemAndSetsAnchor() {
        val testFiles = createTestFiles(4)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Shift+Click test_file_1 directly with no existing anchor -> selects from top (0..1)
            performClick("test_file_1.txt", Key.ShiftLeft)

            // Range from test_file_0 to test_file_1 is selected in multi-select mode.
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Shift+Click test_file_3 -> selects 1..3 (since 1 became the anchor)
            performClick("test_file_3.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[1], testFiles[2], testFiles[3])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowShiftClick_withAnchorNotInList_selectsRangeFromTopToClickedItemAndSetsAnchor() {
        val testFiles = createTestFiles(4)
        val layout = CompactLayout()
        val testFileOutside =
            createTestFile(
                id = "999",
                displayName = "outside.txt",
                mimeType = MimeType.File.Type("text", "plain"),
                size = 100L,
                lastModifiedMs = 100L,
            )

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Simulate an item from a different folder/list being selected
            selection.toggle(testFileOutside, mode = SelectionMode.Single)
            assertThat(selection.state.value.items).containsExactly(testFileOutside)

            // Shift+Click test_file_1 in current list -> selects from top (0..1) and sets anchor
            performClick("test_file_1.txt", Key.ShiftLeft)

            // Range from test_file_0 to test_file_1 is selected in multi-select mode.
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Shift+Click test_file_3 -> selects 1..3 (since 1 became the anchor)
            performClick("test_file_3.txt", Key.ShiftLeft)

            assertThat(selection.state.value.items)
                .containsExactly(testFiles[1], testFiles[2], testFiles[3])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun rowCtrlShiftClick_addsRangeToSelectionWithoutDeselecting() {
        val testFiles = createTestFiles(7)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Select test_file_0
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Ctrl+Click test_file_3
            performClick("test_file_3.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[3])

            // Ctrl+Shift+Click test_file_5 selects range 3, 4, 5 and preserves 0
            performClick("test_file_5.txt", listOf(Key.CtrlLeft, Key.ShiftLeft))
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[3], testFiles[4], testFiles[5])

            // Ctrl+Shift+Click test_file_4 does not shorten the range to 4, 5
            performClick("test_file_4.txt", listOf(Key.CtrlLeft, Key.ShiftLeft))
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[3], testFiles[4], testFiles[5])

            // Ctrl+Shift+Click test_file_1 selects range 1..3 in reverse direction, preserving
            // selection
            performClick("test_file_1.txt", listOf(Key.CtrlLeft, Key.ShiftLeft))

            assertThat(selection.state.value.items)
                .containsExactly(
                    testFiles[0],
                    testFiles[1],
                    testFiles[2],
                    testFiles[3],
                    testFiles[4],
                    testFiles[5],
                )
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun row_isFocusable() {
        withAdaptableFileList(layout = CompactLayout()) {
            // Find the focusable row that contains the test file name
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt"))))
                .assertExists()
        }
    }

    @Test
    fun rowEnterKey_whenSelected_triggersOnActivate() {
        val testFiles = createTestFiles(1)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) {
            // Select test_file_0 and press Enter
            performClick("test_file_0.txt")
            composeTestRule.performKeyPress("test_file_0.txt", listOf(Key.Enter))

            verify(onActivate).invoke(testFiles[0])
        }
    }

    @Test
    fun rowEnterKey_whenFocusedButNotSelected_doesNothing() {
        val testFiles = createTestFiles(1)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) {
            val node =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            node.requestFocus()
            composeTestRule.performKeyPress("test_file_0.txt", listOf(Key.Enter))

            verifyNoInteractions(onActivate)
        }
    }

    @Test
    fun rowEnterKey_withSelectedItems_activatesSelectedItemsInsteadOfFocusedItem() {
        val testFiles = createTestFiles(3)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Select test_file_0
            performClick("test_file_0.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Ctrl+Down to focus test_file_1 without selecting it
            composeTestRule.performKeyPress(
                "test_file_0.txt",
                listOf(Key.CtrlLeft, Key.DirectionDown),
            )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )
            node1.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Press Enter on focused test_file_1 -> activates selected test_file_0
            composeTestRule.performKeyPress("test_file_1.txt", listOf(Key.Enter))

            verify(onActivate).invoke(testFiles[0])
            verify(onActivate, never()).invoke(testFiles[1])
        }
    }

    @Test
    fun rowEnterKey_withMultipleSelectedItems_activatesLastSelectedItem() {
        val testFiles = createTestFiles(3)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            // Select test_file_0, Ctrl+Click test_file_1, Ctrl+Click test_file_2
            performClick("test_file_0.txt")
            performClick("test_file_1.txt", Key.CtrlLeft)
            performClick("test_file_2.txt", Key.CtrlLeft)
            assertThat(selection.selectedItems)
                .containsExactly(testFiles[0], testFiles[1], testFiles[2])

            // Toggle off test_file_2 (the last selected item) -> remaining selection is [0, 1]
            composeTestRule.mainClock.advanceTimeBy(600)
            performClick("test_file_2.txt", Key.CtrlLeft)
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])

            // Press Enter on focused test_file_2 -> activates the new last selected item
            // (test_file_1)
            composeTestRule.performKeyPress("test_file_2.txt", listOf(Key.Enter))

            verify(onActivate).invoke(testFiles[1])
            verify(onActivate, never()).invoke(testFiles[0])
            verify(onActivate, never()).invoke(testFiles[2])
        }
    }

    @Test
    fun ctrlSpace_togglesSelection() {
        val testFiles = createTestFiles(2)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            performClick("test_file_0.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Ctrl+Space toggles selection off
            composeTestRule.performKeyPress("test_file_0.txt", listOf(Key.CtrlLeft, Key.Spacebar))
            assertThat(selection.selectedItems).isEmpty()

            // Ctrl+Space again toggles selection back on
            composeTestRule.performKeyPress("test_file_0.txt", listOf(Key.CtrlLeft, Key.Spacebar))
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
        }
    }

    @Test
    fun arrowKeys_navigatesAndSingleSelects() {
        val testFiles = createTestFiles(2)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )

            // Select zeroth row first and press Down arrow to navigate to first row
            performClick("test_file_0.txt")
            node0.performKeyInput { pressKey(Key.DirectionDown) }
            // First row should gain the focus and get selected.
            node0.assertIsNotFocused()
            node1.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Press Up arrow on first row to navigate back to zeroth row
            node1.performKeyInput { pressKey(Key.DirectionUp) }
            // Zeroth row should gain back the focus and get selected
            node0.assertIsFocused()
            node1.assertIsNotFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)
        }
    }

    @Test
    fun shiftArrow_withDeselectedAnchor_excludesAnchorFromRangeSelection() {
        val testFiles = createTestFiles(3)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node2 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_2.txt")))
                )

            // Select item 1, then deselect it via Ctrl+Space (anchor becomes 1, but 1 is
            // deselected)
            performClick("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[1])

            composeTestRule.performKeyPress("test_file_1.txt", listOf(Key.CtrlLeft, Key.Spacebar))
            assertThat(selection.selectedItems).isEmpty()

            // Shift+Down to item 2 -> only item 2 is selected as deselected anchor 1 is excluded
            composeTestRule.performKeyPress(
                "test_file_1.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node2.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[2])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Shift+Up to item 0 -> item 0 is selected while preserving item 2 and excluding
            // deselected anchor 1
            composeTestRule.performKeyPress(
                "test_file_2.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            composeTestRule.performKeyPress(
                "test_file_1.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            node0.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[2])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun shiftArrow_preservesPreviousSelectionAndDoesNotDeselectOnRangeAdjustment() {
        val testFiles = createTestFiles(7)
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout, items = testFiles) { selection ->
            val node4 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_4.txt")))
                )
            val node5 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_5.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )

            // Select test_file_0
            performClick("test_file_0.txt")
            assertThat(selection.state.value.items).containsExactly(testFiles[0])

            // Ctrl+Click test_file_3
            performClick("test_file_3.txt", Key.CtrlLeft)
            assertThat(selection.state.value.items).containsExactly(testFiles[0], testFiles[3])

            // Shift+Down to test_file_4, then test_file_5 selects range 3, 4, 5 and preserves 0
            composeTestRule.performKeyPress(
                "test_file_3.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            composeTestRule.performKeyPress(
                "test_file_4.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node5.assertIsFocused()
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[3], testFiles[4], testFiles[5])

            // Shift+Up to test_file_4 does not shorten the range to 3, 4 (additive range)
            composeTestRule.performKeyPress(
                "test_file_5.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            node4.assertIsFocused()
            assertThat(selection.state.value.items)
                .containsExactly(testFiles[0], testFiles[3], testFiles[4], testFiles[5])

            // Shift+Up across anchor 3 to test_file_2, then test_file_1 selects range 1..3 in
            // reverse direction, preserving prior selection
            composeTestRule.performKeyPress(
                "test_file_4.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            composeTestRule.performKeyPress(
                "test_file_3.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            composeTestRule.performKeyPress(
                "test_file_2.txt",
                listOf(Key.ShiftLeft, Key.DirectionUp),
            )
            node1.assertIsFocused()
            assertThat(selection.state.value.items)
                .containsExactly(
                    testFiles[0],
                    testFiles[1],
                    testFiles[2],
                    testFiles[3],
                    testFiles[4],
                    testFiles[5],
                )
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun ctrlArrow_updatesAnchorAndShiftArrowPreservesPreviousSelection() {
        val testFiles = createTestFiles(4)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            val node2 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_2.txt")))
                )
            val node3 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_3.txt")))
                )

            // Select item 0
            performClick("test_file_0.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Ctrl+Down past item 1 to item 2 updates anchor to 2 without altering selection
            composeTestRule.performKeyPress(
                "test_file_0.txt",
                listOf(Key.CtrlLeft, Key.DirectionDown),
            )
            composeTestRule.performKeyPress(
                "test_file_1.txt",
                listOf(Key.CtrlLeft, Key.DirectionDown),
            )
            node2.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Shift+Down from item 2 to item 3 performs range selection from anchor 2,
            // preserving prior selection on item 0 and skipping item 1
            composeTestRule.performKeyPress(
                "test_file_2.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node3.assertIsFocused()
            assertThat(selection.selectedItems)
                .containsExactly(testFiles[0], testFiles[2], testFiles[3])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun tabAndShiftTab_navigatesAndSingleSelects() {
        val testFiles = createTestFiles(2)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )

            // Select zeroth row first and press Tab to navigate to first row
            performClick("test_file_0.txt")
            node0.performKeyInput { pressKey(Key.Tab) }
            // First row should gain the focus and get selected.
            node0.assertIsNotFocused()
            node1.assertIsFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[1])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Press Shift+Tab on first row to navigate back to zeroth row
            node1.performMultiModalInput {
                key { keyDown(Key.ShiftLeft) }
                key { keyDown(Key.Tab) }
                key { keyUp(Key.Tab) }
                key { keyUp(Key.ShiftLeft) }
            }
            // Zeroth row should gain back the focus and get selected
            node0.assertIsFocused()
            node1.assertIsNotFocused()
            assertThat(selection.selectedItems).containsExactly(testFiles[0])
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)
        }
    }

    @Test
    fun arrowKey_onlyNavigatesAndSelectsOnCurrentList() {
        val files1 =
            listOf<Item>(
                createTestFile(id = "1_0", displayName = "list1_file0.txt"),
                createTestFile(id = "1_1", displayName = "list1_file1.txt"),
            )
        val files2 =
            listOf<Item>(
                createTestFile(id = "2_0", displayName = "list2_file0.txt"),
                createTestFile(id = "2_1", displayName = "list2_file1.txt"),
            )
        val selection1 = SelectionImpl<Item>()
        val selection2 = SelectionImpl<Item>()

        val state1 =
            ItemsState(
                items =
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = files1.asPagingSourceFactory(),
                        )
                        .flow
            )
        val state2 =
            ItemsState(
                items =
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = files2.asPagingSourceFactory(),
                        )
                        .flow
            )

        composeTestRule.setContent {
            FilesTheme {
                Row {
                    CompositionLocalProvider(
                        LocalSelection provides selection1,
                        LocalClock provides systemClock,
                    ) {
                        AdaptableFileList(
                            state = state1,
                            layout = CompactLayout(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CompositionLocalProvider(
                        LocalSelection provides selection2,
                        LocalClock provides systemClock,
                    ) {
                        AdaptableFileList(
                            state = state2,
                            layout = CompactLayout(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        val nodeA0 =
            composeTestRule.onNode(isFocusable().and(hasAnyDescendant(hasText("list1_file0.txt"))))
        val nodeA1 =
            composeTestRule.onNode(isFocusable().and(hasAnyDescendant(hasText("list1_file1.txt"))))
        val nodeB0 =
            composeTestRule.onNode(isFocusable().and(hasAnyDescendant(hasText("list2_file0.txt"))))
        val nodeB1 =
            composeTestRule.onNode(isFocusable().and(hasAnyDescendant(hasText("list2_file1.txt"))))

        // Select zeroth item in List 1 and navigate down
        performClick("list1_file0.txt")
        nodeA0.performKeyInput { pressKey(Key.DirectionDown) }

        // First item in List 1 should gain focus and get selected
        nodeA1.assertIsFocused()
        assertThat(selection1.selectedItems).containsExactly(files1[1])

        // List 2 should be unaffected
        nodeB0.assertIsNotFocused()
        nodeB1.assertIsNotFocused()
        assertThat(selection2.selectedItems).isEmpty()
    }

    @Test
    fun columnLayout_rendersHeaderAndRows() {
        val onColumnHeaderClicked: (Column) -> Unit = mock()
        val layout = ColumnLayout(onColumnHeaderClicked = onColumnHeaderClicked)

        withAdaptableFileList(layout = layout) {
            // Verify header is present
            composeTestRule.onNodeWithStringResId(R.string.column_name).assertExists()
            composeTestRule.onNodeWithStringResId(R.string.column_name).performTouchInput {
                click()
            }
            verify(onColumnHeaderClicked).invoke(Column.NAME)

            // Verify row is present
            composeTestRule.onNodeWithText("test_file_0.txt").assertExists()
        }
    }

    @Test
    fun adaptableFileList_withIsItemEnabledPredicate_disablesNonMatchingItems() {
        val testFiles = createTestFiles(3)
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(
            layout = layout,
            items = testFiles,
            isItemEnabled = { it.displayName != "test_file_1.txt" },
        ) { selection ->
            // Disabled item has disabled opacity
            composeTestRule.onNodeWithText("test_file_1.txt").assertItemOpacity(ROW_DISABLED_ALPHA)

            // Enabled items have full opacity
            composeTestRule.onNodeWithText("test_file_0.txt").assertItemOpacity(1f)
            composeTestRule.onNodeWithText("test_file_2.txt").assertItemOpacity(1f)

            // Disabled item cannot be clicked/selected
            composeTestRule.onNodeWithText("test_file_1.txt").performTouchInput { click() }
            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).isEmpty()

            // Disabled item is not focusable
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt"))))
                .assertDoesNotExist()

            // Enabled items are interactive
            composeTestRule.onNodeWithText("test_file_0.txt").performTouchInput { click() }
            verify(onActivate).invoke(testFiles[0])
        }
    }

    @Test
    fun shiftArrow_showsFocusRing_untilFocusLost() {
        val onActivate: (Item) -> Unit = mock()
        val testFiles = createTestFiles(3)
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles, isDesktop = true) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )
            val node2 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_2.txt")))
                )

            // Focus item 0 via click without showing focus ring
            performClick("test_file_0.txt")
            node0.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")

            // Shift+Down to item 1 gains focus, shows focus ring, and range selects 0..1
            composeTestRule.performKeyPress(
                "test_file_0.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node0.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")
            node1.assertIsFocused()
            composeTestRule.assertHasFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])

            // Click on already-focused item 1 single-selects it and clears focus ring
            performClick("test_file_1.txt")
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[1])

            // Shift+Down from item 1 to item 2 gains focus, shows focus ring, and range selects
            // from anchor 1 to 2 (selecting 1, 2)
            composeTestRule.performKeyPress(
                "test_file_1.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node1.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            node2.assertIsFocused()
            composeTestRule.assertHasFocusRing("test_file_2.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[1], testFiles[2])

            // Focus moved by clicking item 0 clears focus ring on item 2
            performClick("test_file_0.txt")
            node2.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_2.txt")
            node0.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")

            // Regain focus on item 1 via click does not show focus ring
            performClick("test_file_1.txt")
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
        }
    }

    @Test
    fun ctrlArrow_showsFocusRing_untilFocusLost() {
        val onActivate: (Item) -> Unit = mock()
        val testFiles = createTestFiles(3)
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout, items = testFiles, isDesktop = true) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )
            val node2 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_2.txt")))
                )

            // Focus item 0 via click without showing focus ring
            performClick("test_file_0.txt")
            node0.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")

            // Ctrl+Down to item 1 gains focus, shows focus ring, without altering selection
            composeTestRule.performKeyPress(
                "test_file_0.txt",
                listOf(Key.CtrlLeft, Key.DirectionDown),
            )
            node0.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")
            node1.assertIsFocused()
            composeTestRule.assertHasFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Ctrl+Click on already-focused item 1 toggles selection and clears focus ring
            performClick("test_file_1.txt", listOf(Key.CtrlLeft))
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])

            // Ctrl+Down from item 1 to item 2 gains focus and shows focus ring
            composeTestRule.performKeyPress(
                "test_file_1.txt",
                listOf(Key.CtrlLeft, Key.DirectionDown),
            )
            node1.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            node2.assertIsFocused()
            composeTestRule.assertHasFocusRing("test_file_2.txt")

            // Focus moved by clicking item 0 clears focus ring on item 2
            performClick("test_file_0.txt")
            node2.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_2.txt")
            node0.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")

            // Regain focus on item 1 via click does not show focus ring
            performClick("test_file_1.txt")
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
        }
    }

    @Test
    fun clickAndDown_getsFocus_doesNotShowFocusRing() {
        val testFiles = createTestFiles(2)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles) { selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )

            // Click item 0 gains focus and single selects without focus ring
            performClick("test_file_0.txt")
            node0.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0])

            // Down arrow to item 1 gains focus and single selects without focus ring
            node0.performKeyInput { pressKey(Key.DirectionDown) }
            node0.assertIsNotFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_0.txt")
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[1])
        }
    }

    @Test
    fun shiftArrow_whenNotDesktop_doesNotShowFocusRing() {
        val testFiles = createTestFiles(2)
        withAdaptableFileList(layout = CompactLayout(), items = testFiles, isDesktop = false) {
            selection ->
            val node0 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_0.txt")))
                )
            val node1 =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file_1.txt")))
                )

            performClick("test_file_0.txt")
            node0.assertIsFocused()

            // Shift+Down to item 1 range selects but does not show focus ring on non-desktop
            composeTestRule.performKeyPress(
                "test_file_0.txt",
                listOf(Key.ShiftLeft, Key.DirectionDown),
            )
            node1.assertIsFocused()
            composeTestRule.assertDoesNotHaveFocusRing("test_file_1.txt")
            assertThat(selection.selectedItems).containsExactly(testFiles[0], testFiles[1])
        }
    }
}

private val Selection<Item>.selectedItems: Set<Item>
    get() = state.value.items

private val Selection<Item>.selectionMode: SelectionMode
    get() = state.value.selectionMode
