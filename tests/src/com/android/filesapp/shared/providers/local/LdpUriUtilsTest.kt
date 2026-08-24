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

package com.android.filesapp.shared.providers.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized
import org.junit.runners.Parameterized.Parameters

@RunWith(JUnit4::class)
class LdpUriUtilsTest {

    @Test
    fun parse_validDocumentId_returnsParsedLdp() {
        val documentId = "path:primary:DCIM/Camera/photo.jpg"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.volumeId).isEqualTo("primary")
        assertThat(parsed.relativePath).isEqualTo("DCIM/Camera/photo.jpg")
        assertThat(parsed.isLocationRedacted).isFalse()
    }

    @Test
    fun parse_redactedDocumentId_setsRedactionTrue() {
        val documentId = "path.r:primary:DCIM/Camera/photo.jpg"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.isLocationRedacted).isTrue()
    }

    @Test
    fun parse_emptyRelativePath_extractsEmptyPath() {
        val documentId = "path:primary:"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.relativePath).isEmpty()
    }

    @Test
    fun parse_urlEncodedSpaces_decodesToSpaces() {
        val documentId = "path:primary:My%20Folder/file.txt"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.relativePath).isEqualTo("My Folder/file.txt")
    }

    @Test
    fun parse_documentIdBreakingCharacters_decodesSpecialCharacters() {
        val documentId = "path:primary:Folder/file%3F%23%3A.txt"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.relativePath).isEqualTo("Folder/file?#:.txt")
    }

    @Test
    fun parse_relativePathWithUnencodedColon_parsesCorrectly() {
        val documentId = "path:primary:DCIM/Camera:2026/photo.jpg"

        val parsed = LdpUriUtils.parse(documentId)!!

        assertThat(parsed.relativePath).isEqualTo("DCIM/Camera:2026/photo.jpg")
    }

    @Test
    fun parse_invalidDocumentId_returnsNull() {
        val documentId = "invalid_no_colons"

        assertThat(LdpUriUtils.parse(documentId)).isNull()
    }

    @Test
    fun parse_invalidPrefix_returnsNull() {
        val documentId = "invalid.r:primary:file.txt"

        assertThat(LdpUriUtils.parse(documentId)).isNull()
    }

    @Test
    fun parse_emptyVolumeId_returnsNull() {
        val documentId = "path::file.txt"

        assertThat(LdpUriUtils.parse(documentId)).isNull()
    }

    @Test
    fun parse_accentedCharacters_preservesNfcFormat() {
        val originalNfcPath = "DCIM/Café.jpg"
        val documentId = "path:primary:$originalNfcPath"

        val parsed = LdpUriUtils.parse(documentId)

        assertThat(parsed?.relativePath).isEqualTo(originalNfcPath)
    }

    @Test
    fun buildDocumentId_validInput_createsDocumentId() {
        val volumeId = "primary"
        val relativePath = "DCIM/Camera/photo.jpg"

        val documentId =
            LdpUriUtils.buildDocumentId(volumeId, relativePath, isLocationRedacted = false)

        assertThat(documentId).isEqualTo("path:primary:DCIM/Camera/photo.jpg")
    }

    @Test
    fun buildDocumentId_redactedInput_appendsPrivacyModifier() {
        val volumeId = "primary"
        val relativePath = "DCIM/Camera/photo.jpg"

        val documentId =
            LdpUriUtils.buildDocumentId(volumeId, relativePath, isLocationRedacted = true)

        assertThat(documentId).isEqualTo("path.r:primary:DCIM/Camera/photo.jpg")
    }

    @Test
    fun buildDocumentId_uriBreakingCharacters_urlEncodesPath() {
        val volumeId = "ABCD-1234"
        val relativePath = "Folder/file?#:.txt"

        val documentId =
            LdpUriUtils.buildDocumentId(volumeId, relativePath, isLocationRedacted = false)

        assertThat(documentId).isEqualTo("path:ABCD-1234:Folder/file%3F%23%3A.txt")
    }

    @Test
    fun buildDocumentId_emptyVolumeId_returnsNull() {
        val volumeId = ""
        val relativePath = "file.txt"

        assertThat(LdpUriUtils.buildDocumentId(volumeId, relativePath)).isNull()
    }

    @Test
    fun buildDocumentId_volumeIdWithColon_returnsNull() {
        val volumeId = "vol:1"
        val relativePath = "file.txt"

        assertThat(LdpUriUtils.buildDocumentId(volumeId, relativePath)).isNull()
    }

    @Test
    fun buildDocumentId_trailingSlashes_areStripped() {
        val volumeId = "primary"

        val singleSlashId = LdpUriUtils.buildDocumentId(volumeId, "Downloads/")
        val multipleSlashId = LdpUriUtils.buildDocumentId(volumeId, "Downloads/Subfolder//")
        val rootSlashId = LdpUriUtils.buildDocumentId(volumeId, "/")

        assertThat(singleSlashId).isEqualTo("path:primary:Downloads")
        assertThat(multipleSlashId).isEqualTo("path:primary:Downloads/Subfolder")
        assertThat(rootSlashId).isEqualTo("path:primary:")
    }
}

@RunWith(Parameterized::class)
class LdpUriUtilsDefaultIgnorableParseTest(private val inputPath: String) {

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun data() =
            listOf(
                "Android/data", // Standard
                "Android/\u200Bdata", // Zero Width Space
                "Android/\u200Cdata", // Zero Width Non-Joiner
                "Android/\u200Ddata", // Zero Width Joiner
                "Android/\u200Edata", // Left-to-Right Mark
                "Android/\u200Fdata", // Right-to-Left Mark
                "Android/\u00ADdata", // Soft Hyphen
                "Android/\uFEFFdata", // Zero Width No-Break Space
            )
    }

    @Test
    fun parse_defaultIgnorableCodepoints_areStripped() {
        val documentId = "path:primary:$inputPath"

        val parsed = LdpUriUtils.parse(documentId)

        assertThat(parsed!!.relativePath).isEqualTo("Android/data")
    }
}

@RunWith(Parameterized::class)
class LdpUriUtilsRestrictedPathTest(private val inputPath: String) {

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun data() =
            listOf(
                "Android/data",
                "android/obb/",
                "Android/sandbox",
                "Android/\u200Bdata", // Zero Width Space
                "android/ob\u200Cb/", // Zero Width Non-Joiner
                "An\u200Ddroid/sandbox", // Zero Width Joiner
            )
    }

    @Test
    fun isRestrictedScopedStoragePath_returnsTrue() {
        val isRestricted = LdpUriUtils.isRestrictedScopedStoragePath(inputPath)

        assertThat(isRestricted).isTrue()
    }
}

@RunWith(Parameterized::class)
class LdpUriUtilsAllowedPathTest(private val inputPath: String) {

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun data() =
            listOf(
                "Android/media",
                "Download",
                "Documents",
                "Android/\u200Bmedia", // Zero Width Space
            )
    }

    @Test
    fun isRestrictedScopedStoragePath_returnsFalse() {
        val isRestricted = LdpUriUtils.isRestrictedScopedStoragePath(inputPath)

        assertThat(isRestricted).isFalse()
    }
}
