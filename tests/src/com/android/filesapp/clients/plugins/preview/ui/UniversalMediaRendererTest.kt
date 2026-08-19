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

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.glide.OpenableFileLoader
import com.android.filesapp.shared.File
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.bumptech.glide.Glide
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class UniversalMediaRendererTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() {
        // Manually register OpenableFileLoader for the test environment to avoid Glide errors in
        // logs
        Glide.get(context)
            .registry
            .prepend(
                File::class.java,
                ParcelFileDescriptor::class.java,
                OpenableFileLoader.Factory(),
            )
    }

    private fun createMockFile(
        displayName: String,
        mimeType: MimeType.File,
        openable: Openable? = null,
    ): File {
        val mockCapabilities = mock<ItemCapabilities> { on { this.openable } doReturn openable }
        return mock<File> {
            on { this.displayName } doReturn displayName
            on { this.mimeType } doReturn mimeType
            on { this.capabilities } doReturn mockCapabilities
        }
    }

    @Test
    fun universalMediaRenderer_routesImageMimeType_toImagePreview() {
        // We pass a mock openable that fails to trigger the error state in ImagePreview
        val mockOpenable =
            mock<Openable> {
                onBlocking { open() } doReturn Result.failure(Exception("Trigger error UI"))
            }
        val file = createMockFile("test.png", MimeType.File("image/png"), mockOpenable)

        composeTestRule.setContent { UniversalMediaRenderer(file = file) }

        // Wait for ImagePreview to render the error state
        composeTestRule.waitUntil(5000) {
            composeTestRule
                .onAllNodes(hasContentDescription(context.getString(R.string.error_loading_image)))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.error_loading_image)
            .assertIsDisplayed()
    }

    @Test
    fun universalMediaRenderer_doesNotRouteNonImageMimeType_toImagePreview() {
        val file = createMockFile("test.txt", MimeType.File("text/plain"))

        composeTestRule.setContent { UniversalMediaRenderer(file = file) }

        // Verify that the ImagePreview error icon is not displayed
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.error_loading_image)
            .assertDoesNotExist()
    }

    @Test
    fun universalMediaRenderer_routesUnsupportedMimeType_toUnsupportedPreview() {
        val mockOpenable = mock<Openable>()
        val file = createMockFile("test.txt", MimeType.File("text/plain"), mockOpenable)

        composeTestRule.setContent { UniversalMediaRenderer(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }

    @Test
    fun universalMediaRenderer_routesNonOpenableFile_toUnsupportedPreview() {
        val file = createMockFile("test.png", MimeType.File("image/png"), openable = null)

        composeTestRule.setContent { UniversalMediaRenderer(file = file) }

        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }
}
