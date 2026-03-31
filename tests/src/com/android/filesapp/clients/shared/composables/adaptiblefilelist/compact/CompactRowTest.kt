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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.compact

import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.RowSelectionState
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction.RowIntent
import com.android.filesapp.shared.ItemId
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompactRowTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testRowData =
        CompactRowData(
            itemId = ItemId("source", "1", 0),
            displayName = "test_file.txt",
            sizeBytes = 1024L,
            dateModified = 123456789L,
            mimeType = "text/plain",
            onIntent = {},
        )

    @Test
    fun displayName_isDisplayed() {
        composeTestRule.setContent {
            CompactRow(rowData = testRowData, selectionState = RowSelectionState.None)
        }

        composeTestRule.onNodeWithText("test_file.txt").assertExists()
    }

    @Test
    fun subtitle_isDisplayed() {
        composeTestRule.setContent {
            CompactRow(rowData = testRowData, selectionState = RowSelectionState.None)
        }

        // subtitleText joins sizeBytes, dateModified, mimeType
        composeTestRule.onNodeWithText("1024, 123456789, text/plain").assertExists()
    }

    @Test
    fun touchTap_triggersActivate() {
        var receivedIntent: RowIntent? = null
        val rowData = testRowData.copy(onIntent = { receivedIntent = it })

        composeTestRule.setContent {
            CompactRow(rowData = rowData, selectionState = RowSelectionState.None)
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.Activate)
    }

    @Test
    fun touchLongPress_triggersRangeToggle() {
        var receivedIntent: RowIntent? = null
        val rowData = testRowData.copy(onIntent = { receivedIntent = it })

        composeTestRule.setContent {
            CompactRow(rowData = rowData, selectionState = RowSelectionState.None)
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

        assertThat(receivedIntent).isEqualTo(RowIntent.RangeToggle)
    }

    @Test
    fun mouseClick_triggersSingleSelect() {
        var receivedIntent: RowIntent? = null
        val rowData = testRowData.copy(onIntent = { receivedIntent = it })

        composeTestRule.setContent {
            CompactRow(rowData = rowData, selectionState = RowSelectionState.None)
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.SingleSelect)
    }

    @Test
    fun mouseDoubleClick_triggersActivate() {
        var intents = mutableListOf<RowIntent>()
        val rowData = testRowData.copy(onIntent = { intents.add(it) })

        composeTestRule.setContent {
            CompactRow(rowData = rowData, selectionState = RowSelectionState.None)
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { doubleClick() }

        // Double click often fires single click first in these handlers
        assertThat(intents).contains(RowIntent.Activate)
    }
}
