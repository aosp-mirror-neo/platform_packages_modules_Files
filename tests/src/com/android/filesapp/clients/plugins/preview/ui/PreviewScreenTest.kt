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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.shared.Item
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class PreviewScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val viewModel = mock<PreviewViewModel>()
    private val previewedItemFlow = MutableStateFlow<Item?>(null)

    private fun setupViewModel() {
        whenever(viewModel.previewedItem).thenReturn(previewedItemFlow)
    }

    @Test
    fun previewScreen_rendersFallbackText_whenNoItemSelected() {
        setupViewModel()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fallbackText = context.getString(R.string.no_file_selected)

        composeTestRule.setContent { PreviewScreen(viewModel = viewModel) }

        composeTestRule.onNodeWithText(fallbackText).assertExists()
    }

    @Test
    fun previewScreen_rendersFileName_whenItemSelected() {
        setupViewModel()
        val mockItem = mock<Item>().apply { whenever(displayName).thenReturn("test_image.png") }
        previewedItemFlow.value = mockItem

        composeTestRule.setContent { PreviewScreen(viewModel = viewModel) }

        composeTestRule.onNodeWithText("test_image.png").assertExists()
    }
}
