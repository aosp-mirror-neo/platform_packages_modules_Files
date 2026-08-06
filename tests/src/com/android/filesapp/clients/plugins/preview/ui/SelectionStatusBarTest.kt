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

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented unit tests for [SelectionStatusBar]. */
@RunWith(AndroidJUnit4::class)
class SelectionStatusBarTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val statusBarTag = "SelectionStatusBar"
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun selectionStatusBar_rendersText() {
        val sampleText = "5 files selected"

        composeTestRule.setContent {
            SelectionStatusBar(text = sampleText, modifier = Modifier.testTag(statusBarTag))
        }

        composeTestRule.onNodeWithTag(statusBarTag).assertIsDisplayed()
        composeTestRule.onNodeWithText(sampleText).assertIsDisplayed()
    }

    @Test
    fun reactiveSelectionStatusBar_rendersFormattedTextWhenCountsProvided() {
        composeTestRule.setContent {
            ReactiveSelectionStatusBar(
                selectedCount = 4,
                totalCount = 5,
                modifier = Modifier.testTag(statusBarTag),
            )
        }

        val pattern = context.getString(R.string.preview_selection_status_format)
        val expectedText =
            android.icu.text
                .MessageFormat(pattern, context.resources.configuration.locales[0])
                .format(mapOf("selected" to 4, "total" to 5))
        composeTestRule.onNodeWithText(expectedText).assertIsDisplayed()
    }

    @Test
    fun reactiveSelectionStatusBar_rendersNoFileSelectedWhenSelectedCountIsZero() {
        composeTestRule.setContent {
            ReactiveSelectionStatusBar(
                selectedCount = 0,
                totalCount = 5,
                modifier = Modifier.testTag(statusBarTag),
            )
        }

        val expectedText = context.getString(R.string.preview_no_file_selected)
        composeTestRule.onNodeWithText(expectedText).assertIsDisplayed()
    }
}
