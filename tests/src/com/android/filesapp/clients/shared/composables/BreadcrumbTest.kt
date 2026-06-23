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

import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestRoot
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BreadcrumbTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val placeholderRoot = createTestRoot(displayName = "Home")

    private val testItems =
        listOf(
            placeholderRoot,
            createTestDirectory(id = "folder1", displayName = "Documents", parent = placeholderRoot),
        )

    @Test
    fun items_areDisplayed() {
        composeTestRule.setContent { Breadcrumb(items = testItems, onItemClick = {}) }

        composeTestRule.onNodeWithText("Home").assertExists()
        composeTestRule.onNodeWithText("Documents").assertExists()
    }

    @Test
    fun itemClick_triggersCallback() {
        var clickedItem: Item? = null
        composeTestRule.setContent {
            Breadcrumb(items = testItems, onItemClick = { clickedItem = it })
        }

        // TODO(b/505227334): Introduce onClick semantics to pointerGestures so performClick works.
        composeTestRule.onNodeWithText("Home").performTouchInput { click() }
        assertThat(clickedItem).isEqualTo(testItems[0])
    }

    @Test
    fun lastItem_isNotClickable() {
        var clickedItem: Item? = null
        composeTestRule.setContent {
            Breadcrumb(items = testItems, onItemClick = { clickedItem = it })
        }

        // TODO(b/505227334): Use assertHasClickAction/assertIsNotEnabled once semantics are added.
        composeTestRule.onNodeWithText("Documents").performTouchInput { click() }

        assertThat(clickedItem).isNull()
    }
}
