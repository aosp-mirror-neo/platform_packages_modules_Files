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

import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.composables.adaptablefilelist.RowSelectionState
import com.android.filesapp.clients.shared.composables.adaptablefilelist.interaction.RowIntent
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
        )

    @Test
    fun displayName_isDisplayed() {
        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = {},
            )
        }

        composeTestRule.onNodeWithText("test_file.txt").assertExists()
    }

    @Test
    fun subtitle_isDisplayed() {
        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = {},
            )
        }

        // subtitleText joins sizeBytes, dateModified, mimeType
        composeTestRule.onNodeWithText("1024, 123456789, text/plain").assertExists()
    }

    @Test
    fun touchTapOnThumbnail_triggersRangeToggle() {
        var receivedIntent: RowIntent? = null

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { receivedIntent = it },
            )
        }

        // Thumbnail is identified by its test tag or its container
        composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.RangeToggle)
    }

    @Test
    fun touchTapOnRow_triggersToggleOrActivate() {
        var receivedIntent: RowIntent? = null

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { receivedIntent = it },
            )
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.ToggleOrActivate)
    }

    @Test
    fun touchLongPress_triggersRangeToggle() {
        var receivedIntent: RowIntent? = null

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { receivedIntent = it },
            )
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

        assertThat(receivedIntent).isEqualTo(RowIntent.RangeToggle)
    }

    @Test
    fun mouseClickOnThumbnail_triggersRangeToggle() {
        var receivedIntent: RowIntent? = null

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { receivedIntent = it },
            )
        }

        composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.RangeToggle)
    }

    @Test
    fun mouseClickOnRow_triggersSingleSelect() {
        var receivedIntent: RowIntent? = null

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { receivedIntent = it },
            )
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { click() }

        assertThat(receivedIntent).isEqualTo(RowIntent.SingleSelect)
    }

    @Test
    fun mouseDoubleClick_triggersActivate() {
        var intents = mutableListOf<RowIntent>()

        composeTestRule.setContent {
            CompactRow(
                rowData = testRowData,
                selectionState = RowSelectionState.None,
                onIntent = { intents.add(it) },
            )
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { doubleClick() }

        assertThat(intents).contains(RowIntent.Activate)
    }
}
