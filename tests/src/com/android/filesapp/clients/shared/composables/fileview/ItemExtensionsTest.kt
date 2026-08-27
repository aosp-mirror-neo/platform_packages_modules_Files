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

package com.android.filesapp.clients.shared.composables.fileview

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.MimeType
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.android.filesapp.tests.helpers.createTestRoot
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemExtensionsTest {

    @Test
    fun isItemEnabledForMimeTypes_emptyMimeTypes_returnsTrue() {
        val file =
            createTestFile(
                displayName = "doc.pdf",
                mimeType = MimeType.File.Type("application", "pdf"),
            )

        val result = file.isItemEnabledForMimeTypes(emptySet())

        assertThat(result).isTrue()
    }

    @Test
    fun isItemEnabledForMimeTypes_container_returnsTrueEvenWithMimeTypeFilter() {
        val directory = createTestDirectory(displayName = "photos")
        val root = createTestRoot(displayName = "Downloads")
        val mimeTypes = setOf("image/png")

        val directoryResult = directory.isItemEnabledForMimeTypes(mimeTypes)
        val rootResult = root.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(directoryResult).isTrue()
        assertThat(rootResult).isTrue()
    }

    @Test
    fun isItemEnabledForMimeTypes_fileMatchingExactMimeType_returnsTrue() {
        val file =
            createTestFile(displayName = "photo.png", mimeType = MimeType.File.Type("image", "png"))
        val mimeTypes = setOf("image/png", "application/pdf")

        val result = file.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(result).isTrue()
    }

    @Test
    fun isItemEnabledForMimeTypes_fileMatchingWildcardMimeType_returnsTrue() {
        val file =
            createTestFile(
                displayName = "photo.jpeg",
                mimeType = MimeType.File.Type("image", "jpeg"),
            )
        val mimeTypes = setOf("image/*")

        val result = file.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(result).isTrue()
    }

    @Test
    fun isItemEnabledForMimeTypes_fileMatchingUniversalWildcard_returnsTrue() {
        val file =
            createTestFile(
                displayName = "doc.pdf",
                mimeType = MimeType.File.Type("application", "pdf"),
            )
        val mimeTypes = setOf("*/*")

        val result = file.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(result).isTrue()
    }

    @Test
    fun isItemEnabledForMimeTypes_fileNotMatchingMimeTypes_returnsFalse() {
        val file =
            createTestFile(displayName = "video.mp4", mimeType = MimeType.File.Type("video", "mp4"))
        val mimeTypes = setOf("image/*", "application/pdf")

        val result = file.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(result).isFalse()
    }

    @Test
    fun isItemEnabledForMimeTypes_fileWithUnknownMimeType_returnsFalseForSpecificFilter() {
        val file = createTestFile(displayName = "unknown_file", mimeType = MimeType.File.Unknown)
        val mimeTypes = setOf("image/*")

        val result = file.isItemEnabledForMimeTypes(mimeTypes)

        assertThat(result).isFalse()
    }
}
