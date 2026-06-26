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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaSelectionCheckboxTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val checkboxTag = "MediaSelectionCheckbox"

    @Test
    fun checkbox_uncheckedState_rendersCorrectly() {
        composeTestRule.setContent {
            MediaSelectionCheckbox(
                isChecked = false,
                onCheckedChange = {},
                modifier = Modifier.testTag(checkboxTag),
            )
        }

        // Verify it exists, is toggleable, and is currently turned off (unchecked)
        composeTestRule.onNodeWithTag(checkboxTag).assertExists().assertIsToggleable().assertIsOff()
    }

    @Test
    fun checkbox_checkedState_rendersCorrectly() {
        composeTestRule.setContent {
            MediaSelectionCheckbox(
                isChecked = true,
                onCheckedChange = {},
                modifier = Modifier.testTag(checkboxTag),
            )
        }

        // Verify it exists, is toggleable, and is currently turned on (checked)
        composeTestRule.onNodeWithTag(checkboxTag).assertExists().assertIsToggleable().assertIsOn()
    }

    @Test
    fun checkbox_onClick_triggersCallbackWithInvertedValue() {
        var callbackResult: Boolean? = null

        composeTestRule.setContent {
            MediaSelectionCheckbox(
                isChecked = false,
                onCheckedChange = { isChecked -> callbackResult = isChecked },
                modifier = Modifier.testTag(checkboxTag),
            )
        }

        // Perform a click on the checkbox
        composeTestRule.onNodeWithTag(checkboxTag).performClick()

        // Verify that the callback was triggered and asked to change to `true`
        assertEquals(true, callbackResult)
    }
}
