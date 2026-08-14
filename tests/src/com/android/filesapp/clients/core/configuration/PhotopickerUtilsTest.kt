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

package com.android.filesapp.clients.core.configuration

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotopickerUtilsTest {

    @Test
    fun shouldForwardIntentToPhotopicker_imageMimeType_returnsTrue() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isTrue()
    }

    @Test
    fun shouldForwardIntentToPhotopicker_videoMimeType_returnsTrue() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "video/*" }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isTrue()
    }

    @Test
    fun shouldForwardIntentToPhotopicker_wildcardWithMediaExtraMimeTypes_returnsTrue() {
        val intent =
            Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isTrue()
    }

    @Test
    fun shouldForwardIntentToPhotopicker_wildcardWithoutExtraMimeTypes_returnsFalse() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isFalse()
    }

    @Test
    fun shouldForwardIntentToPhotopicker_mediaWithNonMediaExtraMimeTypes_returnsFalse() {
        val intent =
            Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "text/*"))
            }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isFalse()
    }

    @Test
    fun shouldForwardIntentToPhotopicker_nonGetContentAction_returnsFalse() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*" }
        assertThat(shouldForwardIntentToPhotopicker(intent)).isFalse()
    }

    @Test
    fun isMediaMimeType_imageAndVideo_returnsTrue() {
        assertThat(isMediaMimeType("image/png")).isTrue()
        assertThat(isMediaMimeType("video/mp4")).isTrue()
        assertThat(isMediaMimeType("text/plain")).isFalse()
        assertThat(isMediaMimeType("*/*")).isFalse()
        assertThat(isMediaMimeType(null)).isFalse()
    }
}
