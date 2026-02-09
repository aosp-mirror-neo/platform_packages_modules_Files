/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.tests

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.plugins.selectiontitle.SelectionTitleContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectionTitleContentTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun showsAppLabel_whenCountIsZero() {
        composeTestRule.setContent { SelectionTitleContent(count = 0) }

        composeTestRule.onNodeWithText("FilesApp").assertExists()
    }

    @Test
    fun showsSingleItemSelected_whenCountIsOne() {
        composeTestRule.setContent { SelectionTitleContent(count = 1) }

        composeTestRule.onNodeWithText("1 item selected").assertExists()
    }

    @Test
    fun showsMultipleItemsSelected_whenCountIsGreaterThanOne() {
        composeTestRule.setContent { SelectionTitleContent(count = 5) }

        composeTestRule.onNodeWithText("5 items selected").assertExists()
    }
}
