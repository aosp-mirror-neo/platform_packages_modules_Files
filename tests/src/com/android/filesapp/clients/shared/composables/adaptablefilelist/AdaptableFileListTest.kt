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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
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
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class AdaptableFileListTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testFile =
        createTestFile(
            id = "1",
            displayName = "test_file.txt",
            mimeType = MimeType.File.Type("text", "plain"),
            size = 1024L,
            lastModifiedMs = 123456789L,
        )

    private val testFile2 =
        createTestFile(
            id = "2",
            displayName = "test_file_2.txt",
            mimeType = MimeType.File.Type("text", "plain"),
            size = 2048L,
            lastModifiedMs = 987654321L,
        )

    private val systemClock = Clock.systemDefaultZone()

    private fun withAdaptableFileList(
        layout: Layout,
        items: List<Item> = listOf(testFile, testFile2),
        selection: SelectionImpl<Item> = SelectionImpl(),
        isDesktop: Boolean = false,
        block: (SelectionImpl<Item>) -> Unit,
    ) {
        val state = ItemsState(items = flowOf(PagingData.from(items)))
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = isDesktop) {
                CompositionLocalProvider(
                    LocalSelection provides selection,
                    LocalClock provides systemClock,
                ) {
                    AdaptableFileList(state = state, layout = layout)
                }
            }
        }
        block(selection)
    }

    @Test
    fun rowTap_triggersOnActivate_whenNoSelection() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout) { selection ->
            // Tap row body when nothing is selected (triggers activation)
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

            verify(onActivate).invoke(testFile)
            assertThat(selection.selectedItems).isEmpty()
        }
    }

    @Test
    fun rowTap_togglesSelection_whenSingleSelectActive() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout) { selection ->
            // Single select testFile when nothing is selected
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)

            // Tap testFile2 when single-select is active (toggles selection on, preserving previous
            // selection)
            composeTestRule.onNodeWithText("test_file_2.txt").performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile, testFile2)
        }
    }

    @Test
    fun rowTap_togglesSelection_whenMultiSelectActive() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout) { selection ->
            // Multi select testFile when nothing is selected
            selection.toggle(testFile, mode = SelectionMode.Multi)
            assertThat(selection.selectedItems).containsExactly(testFile)

            // Tap testFile2 when multi-select is active (toggles selection on, preserving previous
            // selection)
            composeTestRule.onNodeWithText("test_file_2.txt").performTouchInput { click() }
            assertThat(selection.selectedItems).containsExactly(testFile, testFile2)

            // Tap testFile when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile2)
        }
    }

    @Test
    fun rowLongPress_togglesSelection_preservesPreviousSelectionOnTransitions() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout) { selection ->
            // Long press testFile when nothing is selected (starts multi-select mode)
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press testFile when single-select is active on same item (toggles selection off
            // and transitions to multi-select mode)
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

            assertThat(selection.selectedItems).isEmpty()
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario for different item
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press testFile2 when single-select is active (preserves previous selection and
            // transitions to multi-select mode)
            composeTestRule.onNodeWithText("test_file_2.txt").performTouchInput { longClick() }

            assertThat(selection.selectedItems).containsExactly(testFile, testFile2)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Long press testFile when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }
            assertThat(selection.selectedItems).containsExactly(testFile2)

            // Long press testFile2 when multi-select is active (toggles selection off)
            composeTestRule.onNodeWithText("test_file_2.txt").performTouchInput { longClick() }
            assertThat(selection.selectedItems).isEmpty()
        }
    }

    @Test
    fun rowCtrlClick_togglesSelection_preservesPreviousSelectionOnTransitions() {
        val layout = CompactLayout()

        withAdaptableFileList(layout = layout) { selection ->
            // Ctrl+Click testFile when nothing is selected (starts multi-select mode)
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).containsExactly(testFile)
            assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)

            // Select single item
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.state.value.items).containsExactly(testFile)
            assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)

            // Ctrl+Click testFile2 (preserves previous selection and transitions to multi-select
            // mode)
            composeTestRule.onNodeWithText("test_file_2.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).containsExactly(testFile, testFile2)
            assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)

            // Ctrl+Click testFile after a delay to ensure double click not activated (toggles
            // selection off)
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.onNodeWithText("test_file.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }
            assertThat(selection.state.value.items).containsExactly(testFile2)

            // Ctrl+Click testFile2 after a delay to ensure double click not activated (toggles
            // selection off)
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.onNodeWithText("test_file_2.txt").performMultiModalInput {
                key { keyDown(Key.CtrlLeft) }
                mouse { click() }
                key { keyUp(Key.CtrlLeft) }
            }

            assertThat(selection.state.value.items).isEmpty()
            assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)
        }
    }

    @Test
    fun row_isFocusable() {
        withAdaptableFileList(layout = CompactLayout()) {
            // Find the focusable row that contains the test file name
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText("test_file.txt"))))
                .assertExists()
        }
    }

    @Test
    fun rowEnterKey_triggersOnActivate() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)

        withAdaptableFileList(layout = layout) {
            val node =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText("test_file.txt")))
                )
            node.requestFocus()
            node.performKeyInput { pressKey(Key.Enter) }

            verify(onActivate).invoke(testFile)
        }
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
            composeTestRule.onNodeWithText("test_file.txt").assertExists()
        }
    }
}

private val Selection<Item>.selectedItems: Set<Item>
    get() = state.value.items

private val Selection<Item>.selectionMode: SelectionMode
    get() = state.value.selectionMode
