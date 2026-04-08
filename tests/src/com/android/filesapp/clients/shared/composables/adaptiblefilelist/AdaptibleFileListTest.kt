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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist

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
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.compact.CompactLayout
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class AdaptibleFileListTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    private val testFile =
        File(
            id = ItemId("source", "1", 0),
            displayName = "test_file.txt",
            parent = placeholderRoot,
            mimeType = "text/plain",
            size = 1024L,
            lastModifiedMs = 123456789L,
        )

    @Test
    fun rowTap_whenNoSelection_triggersOnActivate() {
        var activatedItem: Item? = null
        val layout = CompactLayout(onActivate = { activatedItem = it })
        val state =
            FileListState(items = flowOf(PagingData.from(listOf(testFile))), layout = layout)
        val selection = SelectionImpl<Item>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSelection provides selection) {
                AdaptibleFileList(state = state)
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

        assertThat(activatedItem).isEqualTo(testFile)
        assertThat(selection.state.value.items).isEmpty()
    }

    @Test
    fun rowLongPress_startsMultiSelect() {
        var activatedItem: Item? = null
        val layout = CompactLayout(onActivate = { activatedItem = it })
        val state =
            FileListState(items = flowOf(PagingData.from(listOf(testFile))), layout = layout)
        val selection = SelectionImpl<Item>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSelection provides selection) {
                AdaptibleFileList(state = state)
            }
        }

        // Long press on row body to start selection
        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

        assertThat(activatedItem).isNull()
        assertThat(selection.state.value.items).contains(testFile)
    }

    @Test
    fun rowTap_whenMultiSelectActive_togglesSelection_insteadOfActivate() {
        var activatedItem: Item? = null
        val layout = CompactLayout(onActivate = { activatedItem = it })
        val state =
            FileListState(items = flowOf(PagingData.from(listOf(testFile))), layout = layout)
        val selection = SelectionImpl<Item>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSelection provides selection) {
                AdaptibleFileList(state = state)
            }
        }

        // 1. Start multi-select via long press
        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }
        assertThat(selection.state.value.items).contains(testFile)

        // 2. Tap row body - should TOGGLE (remove) since multi-select is active
        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

        assertThat(activatedItem).isNull()
        assertThat(selection.state.value.items).isEmpty()
    }

    @Test
    fun row_isFocusable() {
        val state =
            FileListState(
                items = flowOf(PagingData.from(listOf(testFile))),
                layout = CompactLayout(),
            )
        val selection = SelectionImpl<Item>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSelection provides selection) {
                AdaptibleFileList(state = state)
            }
        }

        // Find the focusable row that contains the test file name
        composeTestRule
            .onNode(isFocusable().and(hasAnyDescendant(hasText("test_file.txt"))))
            .assertExists()
    }

    @Test
    fun rowEnterKey_triggersOnActivate() {
        val onActivate: (Item) -> Unit = mock()
        val layout = CompactLayout(onActivate = onActivate)
        val state =
            FileListState(items = flowOf(PagingData.from(listOf(testFile))), layout = layout)
        val selection = SelectionImpl<Item>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSelection provides selection) {
                AdaptibleFileList(state = state)
            }
        }

        val node =
            composeTestRule.onNode(isFocusable().and(hasAnyDescendant(hasText("test_file.txt"))))
        node.requestFocus()
        node.performKeyInput { pressKey(Key.Enter) }

        verify(onActivate).invoke(testFile)
    }
}
