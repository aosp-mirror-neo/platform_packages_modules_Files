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
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.glide.OpenableFileLoader
import com.android.filesapp.shared.File
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.bumptech.glide.Glide
import java.io.FileOutputStream
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class ImagePreviewTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var tempFile: java.io.File

    @Before
    fun setUp() {
        tempFile = java.io.File.createTempFile("test_image", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        FileOutputStream(tempFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        // Manually register OpenableFileLoader for the test environment
        Glide.get(context)
            .registry
            .prepend(
                File::class.java,
                ParcelFileDescriptor::class.java,
                OpenableFileLoader.Factory(),
            )
    }

    @After
    fun tearDown() {
        if (::tempFile.isInitialized && tempFile.exists()) {
            tempFile.delete()
        }
    }

    private fun createMockImageFile(displayName: String, openable: Openable?): File {
        val mockCapabilities = mock<ItemCapabilities> { on { this.openable } doReturn openable }
        return mock<File> {
            on { this.displayName } doReturn displayName
            on { this.capabilities } doReturn mockCapabilities
        }
    }

    @Test
    fun imagePreview_rendersSuccessfully() {
        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            val mockOpenable = mock<Openable> { onBlocking { open() } doReturn Result.success(pfd) }
            val file = createMockImageFile("trees.png", mockOpenable)

            composeTestRule.setContent { ImagePreview(file = file) }

            // Wait for image to load
            composeTestRule.waitUntil(5000) {
                composeTestRule
                    .onAllNodes(hasContentDescription("trees.png"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithContentDescription("trees.png").assertIsDisplayed()
        }
    }

    @Test
    fun imagePreview_showsUnsupportedPreview_onLoadFailure() {
        val mockOpenable =
            mock<Openable> {
                onBlocking { open() } doReturn Result.failure(Exception("Load failed"))
            }
        val file = createMockImageFile("broken.png", mockOpenable)

        composeTestRule.setContent { ImagePreview(file = file) }

        // Wait for unsupported preview UI to appear
        composeTestRule.waitUntil(5000) {
            composeTestRule
                .onAllNodes(hasText(context.getString(R.string.no_preview_available)))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithStringResId(R.string.no_preview_available).assertIsDisplayed()
    }
}
