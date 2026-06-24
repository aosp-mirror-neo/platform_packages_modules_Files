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

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.shared.Item
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Instrumented tests for [PreviewScreen] verifying layout rendering and scroll gestures. */
@RunWith(AndroidJUnit4::class)
class PreviewScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val viewModel = mock<PreviewViewModel>()
    private val previewItemsList = mutableListOf<Item>()

    @Before
    fun setup() {
        whenever(viewModel.previewItems).thenReturn(previewItemsList)
    }

    @Test
    fun previewScreen_rendersFileName_whenSingleItemSelected() {
        val mockItem = mock<Item>().apply { whenever(displayName).thenReturn("test_image.png") }
        previewItemsList.clear()
        previewItemsList.add(mockItem)

        composeTestRule.setContent { PreviewScreen(viewModel = viewModel) }

        composeTestRule.onNodeWithText("test_image.png").assertExists()
    }

    @Test
    fun previewScreen_rendersMultipleFileNames_whenSwiped() {
        val mockItem1 = mock<Item>().apply { whenever(displayName).thenReturn("file1.png") }
        val mockItem2 = mock<Item>().apply { whenever(displayName).thenReturn("file2.png") }
        previewItemsList.clear()
        previewItemsList.addAll(listOf(mockItem1, mockItem2))

        composeTestRule.setContent { PreviewScreen(viewModel = viewModel) }

        composeTestRule.onNodeWithText("file1.png").assertExists()
        composeTestRule.onNodeWithText("file1.png").performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithText("file2.png").assertExists()
    }
}
