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

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.tests.helpers.createTestFile
import java.io.File
import java.io.FileOutputStream
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/** Tests for [WebViewPreview]. */
@RunWith(AndroidJUnit4::class)
class WebViewPreviewTest {

    @get:Rule val composeTestRule = createComposeRule()
    @get:Rule val tempFolder = TemporaryFolder()

    private lateinit var tempFile: File

    @Before
    fun setUp() {
        tempFile = tempFolder.newFile("test_doc.txt")
        FileOutputStream(tempFile).use { out -> out.write("Hello World".toByteArray()) }
    }

    @Test
    fun webViewPreview_rendersSuccessfully() {
        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            val mockOpenable = mock<Openable> { onBlocking { open() } doReturn Result.success(pfd) }
            val file = createTestFile("test.txt", capabilities = ItemCapabilities.with(openable = mockOpenable))

            composeTestRule.setContent { WebViewPreview(file = file) }

            // Since WebView is an AndroidView and doesn't expose semantics out of the box,
            // we just check that the composable exists and doesn't crash on load.
            composeTestRule.onRoot().assertExists()
        }
    }
}
