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

package com.android.filesapp.clients.shared.composables

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class FloatingActionBarTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun primaryText_isDisplayed() {
        val testText = "1 item selected"
        composeTestRule.setContent { FloatingActionBar(primaryText = testText) }

        composeTestRule.onNodeWithText(testText).assertExists()
    }

    @Test
    fun leadingAction_isDisplayedAndTriggersCallback() {
        val onLeadingClick = mock<() -> Unit>()
        val leadingDescription = "Close"
        composeTestRule.setContent {
            FloatingActionBar(
                primaryText = "Test",
                leadingAction = {
                    IconButton(onClick = onLeadingClick) {
                        Icon(Icons.Filled.Close, contentDescription = leadingDescription)
                    }
                },
            )
        }

        composeTestRule.onNodeWithContentDescription(leadingDescription).performClick()

        verify(onLeadingClick).invoke()
    }

    @Test
    fun primaryAndSecondaryActions_areDisplayed() {
        composeTestRule.setContent {
            FloatingActionBar(
                primaryText = "Test",
                primaryAction = { Text("Primary Action") },
                secondaryAction = { Text("Secondary Action") },
            )
        }

        composeTestRule.onNodeWithText("Primary Action").assertExists()
        composeTestRule.onNodeWithText("Secondary Action").assertExists()
    }
}
