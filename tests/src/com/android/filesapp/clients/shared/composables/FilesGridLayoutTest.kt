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

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FilesGridLayoutTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testItems =
        listOf(
            createTestDirectory(
                id = "1",
                displayName = "Documents",
                lastModifiedMs = System.currentTimeMillis(),
            ),
            createTestFile(
                id = "2",
                displayName = "report.pdf",
                mimeType = MimeType.File.Type("application", "pdf"),
                size = 1500 * 1024,
                lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24,
            ),
        )

    @Test
    fun items_areDisplayed() {
        composeTestRule.setContent { FilesGridLayout(items = testItems, onItemClick = {}) }

        composeTestRule.onNodeWithText("Documents").assertExists()
        composeTestRule.onNodeWithText("report.pdf").assertExists()
    }

    @Test
    fun itemClick_triggersCallback() {
        var clickedItem: Item? = null
        composeTestRule.setContent {
            FilesGridLayout(items = testItems, onItemClick = { clickedItem = it })
        }

        composeTestRule.onNodeWithText("Documents").performClick()
        assertThat(clickedItem).isEqualTo(testItems[0])
    }
}
