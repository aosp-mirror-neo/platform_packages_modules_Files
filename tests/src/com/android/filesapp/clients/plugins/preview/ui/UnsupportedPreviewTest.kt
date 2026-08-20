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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.shared.File
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class UnsupportedPreviewTest {

    @get:Rule val composeTestRule = createComposeRule()

    private fun createMockFile(
        displayName: String,
        mimeType: MimeType.File,
        sourceAttributable: SourceAttributable? = null,
    ): File {
        val mockCapabilities =
            mock<ItemCapabilities> { on { this.sourceAttributable } doReturn sourceAttributable }
        return mock<File> {
            on { this.displayName } doReturn displayName
            on { this.mimeType } doReturn mimeType
            on { this.capabilities } doReturn mockCapabilities
        }
    }

    @Test
    fun unsupportedPreview_displaysNoPreviewMessage() {
        val file = createMockFile("document.pdf", MimeType.File("application/pdf"))

        composeTestRule.setContent { UnsupportedPreview(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }

    @Test
    fun unsupportedPreview_displaysFallback_forUnknownMimeType() {
        val file = createMockFile("unknown_file", MimeType.File.Unknown)

        composeTestRule.setContent { UnsupportedPreview(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }

    @Test
    fun unsupportedPreview_rendersSuccessfully_whenSourceAttributableCapabilityPresent() {
        val mockSourceAttributable = mock<SourceAttributable>()
        val file =
            createMockFile(
                "app_file",
                MimeType.File.Unknown,
                sourceAttributable = mockSourceAttributable,
            )

        composeTestRule.setContent { UnsupportedPreview(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }

    @Test
    fun unsupportedPreview_rendersSuccessfully_forImageMimeType() {
        val file = createMockFile("test.png", MimeType.File("image/png"))

        composeTestRule.setContent { UnsupportedPreview(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }
}
