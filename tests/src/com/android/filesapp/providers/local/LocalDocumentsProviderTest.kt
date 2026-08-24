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

package com.android.filesapp.providers.local

import android.Manifest.permission.MANAGE_DOCUMENTS
import android.content.pm.ProviderInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.FileNotFoundException
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.assertFailsWith
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class LocalDocumentsProviderTest {

    @get:Rule var hiltRule = HiltAndroidRule(this)

    private lateinit var provider: LocalDocumentsProvider

    private val primaryRoot: Path
        get() = provider.storageVolumeTracker.getVolumePath(VOLUME_PRIMARY)!!

    @Before
    fun setUp() {
        hiltRule.inject()
        provider = attachProvider()
    }

    @Test
    fun onCreate_succeedsAndQueryRootsReturnsEmptyCursor() {
        val roots = provider.queryRoots(null)

        assertThat(roots.count).isEqualTo(0)
    }

    @Test
    fun shutdown_whenInitialized_succeeds() {
        provider.storageVolumeTracker // Explicitly trigger lazy initialization

        val result = runCatching { provider.shutdown() }

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun shutdown_whenUninitialized_succeeds() {
        val result = runCatching { provider.shutdown() }

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun parseDocumentId_doubleLeadingSlash_resolvesGracefully() {
        val documentId = "path:primary://Downloads/file.txt"

        val parsedDocumentId = provider.parseDocumentId(documentId)

        assertThat(parsedDocumentId.path).isEqualTo(primaryRoot.resolve("Downloads/file.txt"))
    }

    @Test
    fun parseDocumentId_validDocumentId_parsesCorrectly() {
        val documentId = "path:primary:Downloads/file.txt"

        val parsedDocumentId = provider.parseDocumentId(documentId)

        assertThat(parsedDocumentId.volumeId).isEqualTo(VOLUME_PRIMARY)
        assertThat(parsedDocumentId.path).isEqualTo(primaryRoot.resolve("Downloads/file.txt"))
    }

    @Test
    fun parseDocumentId_rootDirectory_returnsRootPath() {
        val parsedDocumentId = provider.parseDocumentId("path:primary:")

        assertThat(parsedDocumentId.volumeId).isEqualTo(VOLUME_PRIMARY)
        assertThat(parsedDocumentId.path).isEqualTo(primaryRoot)
    }

    @Test
    fun parseDocumentId_redactedDocumentId_setsLocationRedactedTrue() {
        val documentId = "path.r:primary:Downloads/file.txt"

        val parsedDocumentId = provider.parseDocumentId(documentId)

        assertThat(parsedDocumentId.isLocationRedacted).isTrue()
    }

    @Test
    fun parseDocumentId_pathWithTraversal_isCanonicalized() {
        val documentId = "path:primary:Downloads/../Documents/file.txt"

        val parsedDocumentId = provider.parseDocumentId(documentId)

        assertThat(parsedDocumentId.path).isEqualTo(primaryRoot.resolve("Documents/file.txt"))
    }

    @Test
    fun parseDocumentId_restrictedScopedStorageDirectories_throwsSecurityException() {
        val restrictedPaths =
            listOf(
                "Android/data",
                "Android/data/com.example.app",
                "Android/obb",
                "Android/obb/com.example.app",
                "Android/sandbox",
                "Android/sandbox/com.example.app",
                "android/DATA",
                "Android/ObB",
                "Android/SanDbOx",
                "android/data/",
                "Andro\u200Bid/data", // Zero Width Space protection
                "Android/ob\u200Cb", // Zero Width Non-Joiner protection
                "An\u200Ddroid/sandbox", // Zero Width Joiner protection
            )

        for (path in restrictedPaths) {
            val documentId = "path:primary:$path"
            assertFailsWith<SecurityException>("Failed to block restricted path: $path") {
                provider.parseDocumentId(documentId)
            }
        }
    }

    @Test
    fun parseDocumentId_pathTraversalOutsideSandbox_throwsSecurityException() {
        val documentId = "path:primary:../../../../../../etc/passwd"

        assertFailsWith<SecurityException> { provider.parseDocumentId(documentId) }
    }

    @Test
    fun parseDocumentId_pathTraversalToSiblingDirectory_throwsSecurityException() {
        val documentId = "path:primary:../0_fake/file.txt"

        assertFailsWith<SecurityException> { provider.parseDocumentId(documentId) }
    }

    @Test
    fun parseDocumentId_unknownVolume_throwsFileNotFoundException() {
        val documentId = "path:unknown_vol:file.txt"

        assertFailsWith<FileNotFoundException> { provider.parseDocumentId(documentId) }
    }

    @Test
    fun parseDocumentId_invalidNioCharacters_throwsFileNotFoundException() {
        val documentId = "path:primary:bad\u0000name.txt"

        assertFailsWith<FileNotFoundException> { provider.parseDocumentId(documentId) }
    }

    @Test
    fun buildDocumentId_validPath_returnsDocumentId() {
        val targetPath = primaryRoot.resolve("Downloads/file.txt")

        val documentId = provider.buildDocumentId(VOLUME_PRIMARY, targetPath)

        assertThat(documentId).isEqualTo("path:primary:Downloads/file.txt")
    }

    @Test
    fun buildDocumentId_withLocationRedacted_emitsRedactedPrefix() {
        val rootParsedDocumentId = provider.parseDocumentId("path:primary:")
        val targetPath = rootParsedDocumentId.path.resolve("Downloads/my_test_file.txt")

        val documentId =
            provider.buildDocumentId(VOLUME_PRIMARY, targetPath, isLocationRedacted = true)

        assertThat(documentId).isEqualTo("path.r:primary:Downloads/my_test_file.txt")
    }

    @Test
    fun buildDocumentId_rootDirectory_returnsEmptyRelativePath() {
        val documentId = provider.buildDocumentId(VOLUME_PRIMARY, primaryRoot)

        assertThat(documentId).isEqualTo("path:primary:")
    }

    @Test
    fun buildDocumentId_pathOutsideRoot_throwsIllegalArgumentException() {
        val targetPath = Paths.get("/data/local/tmp/file.txt")

        assertFailsWith<IllegalArgumentException> {
            provider.buildDocumentId(VOLUME_PRIMARY, targetPath)
        }
    }

    @Test
    fun buildDocumentId_unknownVolume_throwsIllegalArgumentException() {
        val targetPath = primaryRoot.resolve("file.txt")

        assertFailsWith<IllegalArgumentException> {
            provider.buildDocumentId("unknown_vol", targetPath)
        }
    }

    @Test
    fun isChildDocument_validChild_returnsTrue() {
        val parentId = "path:primary:Downloads"
        val childId = "path:primary:Downloads/file.txt"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isTrue()
    }

    @Test
    fun isChildDocument_identicalParentAndChild_returnsTrue() {
        val parentId = "path:primary:DCIM"
        val childId = "path:primary:DCIM"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isTrue()
    }

    @Test
    fun isChildDocument_differentVolumes_returnsFalse() {
        val parentId = "path:primary:"
        val childId = "path:other_vol:Downloads/file.txt"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isFalse()
    }

    @Test
    fun isChildDocument_pathTraversal_returnsFalse() {
        val parentId = "path:primary:Downloads"
        val childId = "path:primary:Downloads/../Documents/file.txt"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isFalse()
    }

    @Test
    fun isChildDocument_siblingDirectory_returnsFalse() {
        val parentId = "path:primary:Downloads"
        val childId = "path:primary:DCIM/file.txt"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isFalse()
    }

    @Test
    fun isChildDocument_directoryPrefixSimilarity_returnsFalse() {
        val parentId = "path:primary:DCIM"
        val childId = "path:primary:DCIM_OLD/file.txt"

        val isChild = provider.isChildDocument(parentId, childId)

        assertThat(isChild).isFalse()
    }

    @Test
    fun isChildDocument_malformedDocumentIds_returnsFalseWithoutThrowing() {
        val isChild = provider.isChildDocument("invalid_parent", "invalid_child")

        assertThat(isChild).isFalse()
    }

    private fun attachProvider(): LocalDocumentsProvider {
        val provider = LocalDocumentsProvider()
        val info =
            ProviderInfo().apply {
                authority = LocalDocumentsProvider.AUTHORITY
                exported = true
                grantUriPermissions = true
                readPermission = MANAGE_DOCUMENTS
                writePermission = MANAGE_DOCUMENTS
            }
        provider.attachInfo(ApplicationProvider.getApplicationContext(), info)
        return provider
    }

    companion object {
        private const val VOLUME_PRIMARY = "primary"
    }
}
