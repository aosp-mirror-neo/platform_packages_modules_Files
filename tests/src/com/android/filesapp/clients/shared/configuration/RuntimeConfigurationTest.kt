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

package com.android.filesapp.clients.shared.configuration

import android.content.Intent
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RuntimeConfigurationTest {

    @Test
    fun initialize_withOpenDocumentAction_mapsToOpenDocumentType() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*" }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.type).isEqualTo(SessionType.OpenDocument)
    }

    @Test
    fun initialize_withUnknownAction_defaultsToManagerType() {
        val intent = Intent("com.example.UNKNOWN_ACTION")
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.type).isEqualTo(SessionType.Manager)
        assertThat(session.state.allowMultiple).isTrue()
    }

    @Test
    fun initialize_extractsShowAdvanced() {
        val intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                putExtra(DocumentsContract.EXTRA_SHOW_ADVANCED, true)
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.showAdvanced).isTrue()
    }

    @Test
    fun initialize_extractsMimeTypes_fromTypeAndExtra() {
        val intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/mp4", "application/pdf"))
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.mimeTypes)
            .containsExactly("image/png", "video/mp4", "application/pdf")
    }

    @Test
    fun initialize_extractsMimeTypes_removesDuplicates() {
        val intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/png", "application/pdf"))
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.mimeTypes).containsExactly("image/png", "application/pdf")
    }

    @Test
    fun initialize_extractsBooleanFlags_correctly() {
        val intent =
            Intent(Intent.ACTION_GET_CONTENT).apply {
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.localOnly).isTrue()
        assertThat(session.state.allowMultiple).isTrue()
    }

    @Test
    fun initialize_extractsTitle_whenPresent() {
        val intent =
            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                putExtra(Intent.EXTRA_TITLE, "new_file.txt")
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.title).isEqualTo("new_file.txt")
    }

    @Test
    fun initialize_extractsDocumentsUIExtras() {
        val intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(DocumentsContract.EXTRA_EXCLUDE_SELF, true)
                putExtra(DocumentsContract.EXTRA_PROMPT, "Pick a file")
            }
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.openableOnly).isTrue()
        assertThat(session.state.excludeSelf).isTrue()
        assertThat(session.state.prompt).isEqualTo("Pick a file")
    }

    @Test
    fun initialize_handlesEmptyOrMissingExtras_gracefully() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        val session = Session()

        session.initialize(intent)

        assertThat(session.state.type).isEqualTo(SessionType.OpenDocumentTree)
        assertThat(session.state.mimeTypes).isEmpty()
        assertThat(session.state.localOnly).isFalse()
        assertThat(session.state.title).isNull()
    }
}
