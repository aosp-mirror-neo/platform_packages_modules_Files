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

import androidx.compose.runtime.CompositionLocalProvider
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
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.ItemId
import java.time.Clock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ColumnRowTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val fixedClock = Clock.systemDefaultZone()

    private val testRowData =
        ColumnRowData(
            itemId = ItemId("source", "1", 0),
            displayName = TEST_DISPLAY_NAME,
            sizeBytes = 1024L,
            dateModified = 123456789L,
            mimeType = "text/plain",
        )

    private fun withColumnRow(
        selectionState: RowSelectionState = RowSelectionState.None,
        onIntent: (RowIntent) -> Unit = mock(),
        block: ((RowIntent) -> Unit) -> Unit,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                ColumnRow(
                    rowData = testRowData,
                    selectionState = selectionState,
                    onIntent = onIntent,
                )
            }
        }
        block(onIntent)
    }

    @Test
    fun displayName_isDisplayed() {
        withColumnRow { composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).assertExists() }
    }

    @Test
    fun interactionOnThumbnail_touch_triggersRangeToggle() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }
            verify(onIntent).invoke(RowIntent.RangeToggle)
        }
    }

    @Test
    fun interactionOnThumbnail_mouse_triggersRangeToggle() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }
            verify(onIntent).invoke(RowIntent.RangeToggle)
        }
    }

    @Test
    fun touchClickOnRow_triggersToggleOrActivate() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { click() }

            verify(onIntent).invoke(RowIntent.ToggleOrActivate)
        }
    }

    @Test
    fun touchLongClick_triggersRangeToggle() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performTouchInput { longClick() }

            verify(onIntent).invoke(RowIntent.RangeToggle)
        }
    }

    @Test
    fun mouseClickOnRow_triggersSingleSelect() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { click() }

            verify(onIntent).invoke(RowIntent.SingleSelect)
        }
    }

    @Test
    fun mouseDoubleClick_triggersActivate() {
        withColumnRow { onIntent ->
            composeTestRule.onNodeWithText(TEST_DISPLAY_NAME).performMouseInput { doubleClick() }

            verify(onIntent).invoke(RowIntent.Activate)
        }
    }

    companion object {
        private const val TEST_DISPLAY_NAME = "test_file.txt"
    }
}
