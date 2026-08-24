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

package com.android.filesapp.clients.core.configuration

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.SessionType
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IntentExtensionsTest {

    @Test
    fun setSafResult_singleUri_setsData() {
        val uri = Uri.parse("content://com.example/1")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.GetContent, null)

        assertThat(intent.data).isEqualTo(uri)
        assertThat(intent.clipData).isNull()
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun setSafResult_emptyUris_throwsException() {
        val intent = Intent()
        assertThrows(IllegalArgumentException::class.java) {
            intent.setSafResult(emptyList(), SessionType.GetContent, null)
        }
    }

    @Test
    fun setSafResult_multipleUris_setsClipData() {
        val uri1 = Uri.parse("content://com.example/1")
        val uri2 = Uri.parse("content://com.example/2")
        val intent = Intent()

        intent.setSafResult(
            listOf(uri1, uri2),
            SessionType.GetContent,
            setOf("image/png", "image/jpeg"),
        )

        assertThat(intent.data).isNull()
        val clipData = intent.clipData
        assertThat(clipData).isNotNull()
        assertThat(clipData!!.itemCount).isEqualTo(2)
        assertThat(clipData.getItemAt(0).uri).isEqualTo(uri1)
        assertThat(clipData.getItemAt(1).uri).isEqualTo(uri2)

        // Assert mime types mapped properly
        assertThat(clipData.description.mimeTypeCount).isEqualTo(2)
        assertThat(clipData.description.hasMimeType("image/png")).isTrue()
        assertThat(clipData.description.hasMimeType("image/jpeg")).isTrue()

        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun setSafResult_openDocumentTree_setsFlags() {
        val uri = Uri.parse("content://com.example/tree/1")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)

        val expectedFlags =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

        assertThat(intent.flags and expectedFlags).isEqualTo(expectedFlags)
    }

    @Test
    fun setSafResult_openDocumentTree_convertsDocumentUriToTreeUri() {
        val uri = Uri.parse("content://com.example.provider/document/raw%3A123")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)

        assertThat(intent.data)
            .isEqualTo(Uri.parse("content://com.example.provider/tree/raw%3A123"))
    }

    @Test
    fun setSafResult_openDocumentTree_crossUserUri_preservesUserInfo() {
        val uri = Uri.parse("content://10@com.example.provider/document/raw%3A123")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)

        assertThat(intent.data)
            .isEqualTo(Uri.parse("content://10@com.example.provider/tree/raw%3A123"))
    }

    @Test
    fun setSafResult_openDocumentTree_alreadyTreeUri_preservesTreeUri() {
        val uri = Uri.parse("content://com.example.provider/tree/raw%3A123")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)

        assertThat(intent.data).isEqualTo(uri)
    }

    @Test
    fun setSafResult_openDocumentTree_alreadyTreeDocumentUri_preservesTreeDocumentUri() {
        val uri = Uri.parse("content://com.example.provider/tree/tree123/document/doc456")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)

        assertThat(intent.data).isEqualTo(uri)
    }

    @Test
    fun setSafResult_openDocumentTree_invalidNonDocumentUri_throwsIllegalArgumentException() {
        val uri = Uri.parse("content://com.example.provider/other/123")
        val intent = Intent()

        assertThrows(IllegalArgumentException::class.java) {
            intent.setSafResult(listOf(uri), SessionType.OpenDocumentTree, null)
        }
    }

    @Test
    fun setSafResult_openDocument_setsFlags() {
        val uri = Uri.parse("content://com.example/1")
        val intent = Intent()

        intent.setSafResult(listOf(uri), SessionType.OpenDocument, null)

        val expectedFlags =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION

        assertThat(intent.flags and expectedFlags).isEqualTo(expectedFlags)
        assertThat(intent.flags and Intent.FLAG_GRANT_PREFIX_URI_PERMISSION).isEqualTo(0)
    }

    @Test
    fun buildViewIntent_standard_setsActionDataAndBaseFlags() {
        val uri = Uri.parse("content://com.example/doc.pdf")
        val intent =
            buildViewIntent(uri, "application/pdf", isWriteSupported = false, isDesktop = false)

        assertThat(intent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(intent.data).isEqualTo(uri)
        assertThat(intent.type).isEqualTo("application/pdf")

        val expectedFlags =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
        assertThat(intent.flags and expectedFlags).isEqualTo(expectedFlags)
        assertThat(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION).isEqualTo(0)
        assertThat(intent.flags and Intent.FLAG_ACTIVITY_NEW_DOCUMENT).isEqualTo(0)
        assertThat(intent.flags and Intent.FLAG_ACTIVITY_MULTIPLE_TASK).isEqualTo(0)
    }

    @Test
    fun buildViewIntent_withWriteSupported_addsWriteFlag() {
        val uri = Uri.parse("content://com.example/doc.txt")
        val intent = buildViewIntent(uri, "text/plain", isWriteSupported = true, isDesktop = false)

        val expectedFlags =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        assertThat(intent.flags and expectedFlags).isEqualTo(expectedFlags)
    }

    @Test
    fun buildViewIntent_withDesktop_addsDesktopFlags() {
        val uri = Uri.parse("content://com.example/image.png")
        val intent = buildViewIntent(uri, "image/png", isWriteSupported = false, isDesktop = true)

        val expectedFlags =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        assertThat(intent.flags and expectedFlags).isEqualTo(expectedFlags)
    }

    @Test
    fun buildViewIntent_nullMimeType_setsDataOnly() {
        val uri = Uri.parse("content://com.example/unknown")
        val intent = buildViewIntent(uri, null, isWriteSupported = false, isDesktop = false)

        assertThat(intent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(intent.data).isEqualTo(uri)
        assertThat(intent.type).isNull()
    }
}
