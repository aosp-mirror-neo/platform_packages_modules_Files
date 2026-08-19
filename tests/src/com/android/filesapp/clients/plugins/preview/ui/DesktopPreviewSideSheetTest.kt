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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import java.time.Clock
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Instrumented tests for [DesktopPreviewSideSheet]. */
@RunWith(AndroidJUnit4::class)
class DesktopPreviewSideSheetTest {

    @get:Rule val composeTestRule = createComposeRule()

    private fun createTestItemId(id: String) = ItemId(DataSourceName("test_source"), id, 0)

    private fun createMockFile(id: String, type: MimeType.File = MimeType.File.Unknown): File {
        return mock<File>().apply {
            whenever(this.id).thenReturn(createTestItemId(id))
            whenever(this.displayName).thenReturn(id)
            whenever(this.mimeType).thenReturn(type)
            whenever(this.size).thenReturn(1024L)
            whenever(this.lastModifiedMs).thenReturn(1687353000000L)
        }
    }

    @Test
    fun desktopPreviewSideSheet_rendersAllInfo_whenItemIsPdf() {
        val mockItem = createMockFile("test_document.pdf")

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides Clock.systemUTC()) {
                DesktopPreviewSideSheet(item = mockItem, onClose = {})
            }
        }

        // Header
        composeTestRule
            .onNodeWithStringResId(R.string.preview_details_title)
            .assertIsDisplayed()

        // General Info section should display
        composeTestRule
            .onNodeWithStringResId(R.string.preview_general_info)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithStringResId(R.string.column_description)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("test_document.pdf").assertIsDisplayed()

        // Metadata section (currently titled Image Info) SHOULD display for all files
        composeTestRule
            .onNodeWithStringResId(R.string.preview_image_info)
            .assertIsDisplayed()
    }

    @Test
    fun desktopPreviewSideSheet_rendersImageInfo_whenItemIsImage() {
        val mockImage = createMockFile("image.jpg", MimeType.File.Type("image", "jpeg"))

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides Clock.systemUTC()) {
                DesktopPreviewSideSheet(item = mockImage, onClose = {})
            }
        }

        // Header
        composeTestRule
            .onNodeWithStringResId(R.string.preview_details_title)
            .assertIsDisplayed()

        // General Info section should display
        composeTestRule
            .onNodeWithStringResId(R.string.preview_general_info)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithStringResId(R.string.column_description)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("image.jpg").assertIsDisplayed()

        // Image Info section SHOULD display for Image
        composeTestRule
            .onNodeWithStringResId(R.string.preview_image_info)
            .assertIsDisplayed()
    }

    @Test
    fun desktopPreviewSideSheet_doesNotRenderInfo_whenItemIsNull() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides Clock.systemUTC()) {
                DesktopPreviewSideSheet(item = null, onClose = {})
            }
        }

        // Header should not render because composing returns early for null items
        composeTestRule
            .onNodeWithStringResId(R.string.preview_details_title)
            .assertDoesNotExist()

        // General Info does not render because item is null
        composeTestRule
            .onNodeWithStringResId(R.string.preview_general_info)
            .assertDoesNotExist()
    }

    @Test
    fun desktopPreviewSideSheet_invokesOnCloseCallback_whenCloseButtonClicked() {
        val mockItem = createMockFile("test_document.pdf")
        var closeClicked = false

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides Clock.systemUTC()) {
                DesktopPreviewSideSheet(item = mockItem, onClose = { closeClicked = true })
            }
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.preview_close).performClick()

        assertTrue(closeClicked)
    }
}
