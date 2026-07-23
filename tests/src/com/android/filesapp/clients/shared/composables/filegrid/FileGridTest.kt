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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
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
class FileGridTest {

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

    private fun withFileGrid(
        onActivate: (Item) -> Unit,
        items: List<Item> = listOf(testFile, testFile2),
        selection: SelectionImpl<Item> = SelectionImpl(),
        block: (SelectionImpl<Item>) -> Unit,
    ) {
        val state = ItemsState(items = flowOf(PagingData.from(items)))
        composeTestRule.setContent {
            FilesTheme {
                CompositionLocalProvider(
                    LocalSelection provides selection,
                    LocalClock provides systemClock,
                ) {
                    FileGrid(state = state, onActivate)
                }
            }
        }
        block(selection)
    }

    @Test
    fun gridItemTap_triggersOnActivate_whenNoSelection() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) { selection ->
            composeTestRule.onNodeWithText(testFile.displayName).performTouchInput { click() }

            verify(onActivate).invoke(testFile)
            assertThat(selection.selectedItems).isEmpty()
        }
    }

    @Test
    fun gridItemTap_togglesSelection_whenSingleSelectActive() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) { selection ->
            // Single select testFile when nothing is selected.
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)

            composeTestRule.onNodeWithText(testFile2.displayName).performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile2)
        }
    }

    @Test
    fun gridItemTap_togglesSelection_whenMultiSelectActive() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) { selection ->
            // Multi select testFile when nothing is selected.
            selection.toggle(testFile, mode = SelectionMode.Multi)
            assertThat(selection.selectedItems).containsExactly(testFile)

            // Tap testFile2 when multi-select is active (toggles selection on, preserving previous
            // selection).
            composeTestRule.onNodeWithText(testFile2.displayName).performTouchInput { click() }
            assertThat(selection.selectedItems).containsExactly(testFile, testFile2)

            // Tap testFile when multi-select is active (toggles selection off).
            composeTestRule.onNodeWithText(testFile.displayName).performTouchInput { click() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile2)
        }
    }

    @Test
    fun gridItemLongPress_togglesSelection_clearsPreviousSelectionOnTransitions() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) { selection ->
            // Long press testFile when nothing is selected (starts multi-select mode).
            composeTestRule.onNodeWithText(testFile.displayName).performTouchInput { longClick() }

            verifyNoInteractions(onActivate)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario.
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press testFile when single-select is active on same item (remains selected and
            // transitions to multi-select mode).
            composeTestRule.onNodeWithText(testFile.displayName).performTouchInput { longClick() }

            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Reset to Single select active to set up transition scenario for different item.
            selection.toggle(testFile, mode = SelectionMode.Single)
            assertThat(selection.selectedItems).containsExactly(testFile)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Single)

            // Long press testFile2 when single-select is active (clears previous selection and
            // transitions to multi-select mode).
            composeTestRule.onNodeWithText(testFile2.displayName).performTouchInput { longClick() }

            assertThat(selection.selectedItems).containsExactly(testFile2)
            assertThat(selection.selectionMode).isEqualTo(SelectionMode.Multi)

            // Long press testFile when multi-select is active (toggles selection on, preserving
            // previous selection).
            composeTestRule.onNodeWithText(testFile.displayName).performTouchInput { longClick() }
            assertThat(selection.selectedItems).containsExactly(testFile2, testFile)

            // Long press testFile2 when multi-select is active (toggles selection off).
            composeTestRule.onNodeWithText(testFile2.displayName).performTouchInput { longClick() }
            assertThat(selection.selectedItems).containsExactly(testFile)
        }
    }

    @Test
    fun gridItem_isFocusable() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) {
            // Find the focusable row that contains the test file name.
            composeTestRule
                .onNode(isFocusable().and(hasAnyDescendant(hasText(testFile.displayName))))
                .assertExists()
        }
    }

    @Test
    fun gridItemEnterKey_triggersOnActivate() {
        val onActivate: (Item) -> Unit = mock()

        withFileGrid(onActivate) {
            val node =
                composeTestRule.onNode(
                    isFocusable().and(hasAnyDescendant(hasText(testFile.displayName)))
                )
            node.requestFocus()
            node.performKeyInput { pressKey(Key.Enter) }

            verify(onActivate).invoke(testFile)
        }
    }
}

private val Selection<Item>.selectedItems: Set<Item>
    get() = state.value.items

private val Selection<Item>.selectionMode: SelectionMode
    get() = state.value.selectionMode
