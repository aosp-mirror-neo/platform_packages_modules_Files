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

package com.android.filesapp.clients.shared.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.composables.ExpansionPanel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpansionPanelTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun rendersCorrectly() {
        composeTestRule.setContent {
            var expanded by remember { mutableStateOf(true) }
            ExpansionPanel(
                title = "Test Title",
                expanded = expanded,
                onExpandedChange = { expanded = it },
            ) {
                Text("Test Content")
            }
        }

        composeTestRule.onNodeWithText("Test Title").assertIsDisplayed()

        // Initially expanded
        composeTestRule.onNodeWithText("Test Content").assertIsDisplayed()

        // Collapse
        composeTestRule.onNodeWithContentDescription("Collapse").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Test Content").assertDoesNotExist()

        // Expand
        composeTestRule.onNodeWithContentDescription("Expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Test Content").assertIsDisplayed()
    }
}
