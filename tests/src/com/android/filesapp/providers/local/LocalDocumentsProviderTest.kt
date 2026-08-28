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
import android.content.Context
import android.content.pm.ProviderInfo
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.assertFailsWith
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.anyInt
import org.mockito.Mockito.clearInvocations
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions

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

    @OptIn(ExperimentalPathApi::class)
    @After
    fun tearDown() {
        try {
            primaryRoot.resolve(TEST_DIR_NAME).deleteRecursively()
        } catch (ignored: IOException) {}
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

    @Test
    fun getDocumentType_directories_returnsDirectoryMimeType() {
        val standardDir =
            provider.getDocumentType(createTestDocument("testDir", isDirectory = true))
        val extDir = provider.getDocumentType(createTestDocument("archive.zip", isDirectory = true))
        val rootDir =
            provider.getDocumentType(provider.buildDocumentId(VOLUME_PRIMARY, primaryRoot))

        assertThat(standardDir).isEqualTo(Document.MIME_TYPE_DIR)
        assertThat(extDir).isEqualTo(Document.MIME_TYPE_DIR)
        assertThat(rootDir).isEqualTo(Document.MIME_TYPE_DIR)
    }

    @Test
    fun getDocumentType_unknownExtensions_returnsDefaultMimeType() {
        val noExt = provider.getDocumentType(createTestDocument("README"))
        val unknownExt = provider.getDocumentType(createTestDocument("test.customext123"))
        val dotfile = provider.getDocumentType(createTestDocument(".gitignore"))
        val trailingDot = provider.getDocumentType(createTestDocument("file."))

        assertThat(noExt).isEqualTo(MIME_TYPE_DEFAULT)
        assertThat(unknownExt).isEqualTo(MIME_TYPE_DEFAULT)
        assertThat(dotfile).isEqualTo(MIME_TYPE_DEFAULT)
        assertThat(trailingDot).isEqualTo(MIME_TYPE_DEFAULT)
    }

    @Test
    fun getDocumentType_knownExtensions_returnsCorrectMimeTypes() {
        val text = provider.getDocumentType(createTestDocument("test.txt"))
        val uppercase = provider.getDocumentType(createTestDocument("IMAGE.PnG"))
        val multiDot = provider.getDocumentType(createTestDocument("archive.tar.gz"))
        val dotfileWithExt = provider.getDocumentType(createTestDocument(".config.json"))

        assertThat(text).isEqualTo(MIME_TYPE_TEXT_PLAIN)
        assertThat(uppercase).isEqualTo(MIME_TYPE_IMAGE_PNG)
        assertThat(multiDot).isEqualTo(MIME_TYPE_APP_GZIP)
        assertThat(dotfileWithExt).isEqualTo(MIME_TYPE_APP_JSON)
    }

    @Test
    fun getDocumentType_nonExistentFile_throwsFileNotFoundException() {
        val targetPath = primaryRoot.resolve("does_not_exist.txt")
        val documentId = provider.buildDocumentId(VOLUME_PRIMARY, targetPath)

        assertFailsWith<FileNotFoundException> { provider.getDocumentType(documentId) }
    }

    private fun attachProvider(
        context: Context = ApplicationProvider.getApplicationContext()
    ): LocalDocumentsProvider {
        val provider = LocalDocumentsProvider()
        val info =
            ProviderInfo().apply {
                authority = LocalDocumentsProvider.AUTHORITY
                exported = true
                grantUriPermissions = true
                readPermission = MANAGE_DOCUMENTS
                writePermission = MANAGE_DOCUMENTS
            }
        provider.attachInfo(context, info)
        return provider
    }

    private fun createTestDocument(filename: String, isDirectory: Boolean = false): String {
        val path = primaryRoot.resolve(TEST_DIR_NAME).resolve(filename)
        if (isDirectory) {
            path.createDirectories()
        } else {
            path.parent?.createDirectories()
            path.writeText("test")
        }
        return provider.buildDocumentId(VOLUME_PRIMARY, path)
    }

    companion object {
        private val TEST_DIR_NAME = "Downloads/LdpTests_tmp_${UUID.randomUUID()}"
        private const val VOLUME_PRIMARY = "primary"
        private const val MIME_TYPE_DEFAULT = "application/octet-stream"
        private const val MIME_TYPE_TEXT_PLAIN = "text/plain"
        private const val MIME_TYPE_IMAGE_PNG = "image/png"
        private const val MIME_TYPE_APP_GZIP = "application/gzip"
        private const val MIME_TYPE_APP_JSON = "application/json"
        // Matches the ~0 modeFlags mask used internally by DocumentsProvider
        private const val ALL_URI_PERMISSIONS = -1
    }

    private fun createSpyProviderContext(): Pair<Context, LocalDocumentsProvider> {
        val mockContext = mock(Context::class.java)
        val testProvider = attachProvider(mockContext)
        clearInvocations(mockContext)
        return Pair(mockContext, testProvider)
    }

    @Test
    fun testRevokeDocumentGrants_revokesBaseUris() {
        val (mockContext, testProvider) = createSpyProviderContext()
        testProvider.revokeDocumentGrants("media:123")

        val expectedDocUri =
            DocumentsContract.buildDocumentUri(LocalDocumentsProvider.AUTHORITY, "media:123")
        val expectedTreeUri =
            DocumentsContract.buildTreeDocumentUri(LocalDocumentsProvider.AUTHORITY, "media:123")

        verify(mockContext).revokeUriPermission(expectedDocUri, ALL_URI_PERMISSIONS)
        verify(mockContext).revokeUriPermission(expectedTreeUri, ALL_URI_PERMISSIONS)
        verifyNoMoreInteractions(mockContext)
    }

    @Test
    fun testRevokeDocumentGrants_togglesRedactedCounterpart() {
        val (mockContext, testProvider) = createSpyProviderContext()
        testProvider.revokeDocumentGrants("path:primary:foo")

        val expectedDocUri =
            DocumentsContract.buildDocumentUri(LocalDocumentsProvider.AUTHORITY, "path:primary:foo")
        val expectedTreeUri =
            DocumentsContract.buildTreeDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path:primary:foo",
            )
        verify(mockContext).revokeUriPermission(expectedDocUri, ALL_URI_PERMISSIONS)
        verify(mockContext).revokeUriPermission(expectedTreeUri, ALL_URI_PERMISSIONS)

        val redactedDocUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:foo",
            )
        val redactedTreeUri =
            DocumentsContract.buildTreeDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:foo",
            )
        verify(mockContext).revokeUriPermission(redactedDocUri, ALL_URI_PERMISSIONS)
        verify(mockContext).revokeUriPermission(redactedTreeUri, ALL_URI_PERMISSIONS)
    }

    @Test
    fun testRevokeDocumentGrants_togglesUnredactedCounterpart() {
        val (mockContext, testProvider) = createSpyProviderContext()
        testProvider.revokeDocumentGrants("path.r:primary:bar")

        val expectedDocUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:bar",
            )
        val expectedTreeUri =
            DocumentsContract.buildTreeDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:bar",
            )
        verify(mockContext).revokeUriPermission(expectedDocUri, ALL_URI_PERMISSIONS)
        verify(mockContext).revokeUriPermission(expectedTreeUri, ALL_URI_PERMISSIONS)

        val unredactedDocUri =
            DocumentsContract.buildDocumentUri(LocalDocumentsProvider.AUTHORITY, "path:primary:bar")
        val unredactedTreeUri =
            DocumentsContract.buildTreeDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path:primary:bar",
            )
        verify(mockContext).revokeUriPermission(unredactedDocUri, ALL_URI_PERMISSIONS)
        verify(mockContext).revokeUriPermission(unredactedTreeUri, ALL_URI_PERMISSIONS)
    }

    @Test
    fun testRevokeDocumentGrants_propagatesFailure() {
        val (mockContext, testProvider) = createSpyProviderContext()
        val testUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path:primary:error.txt",
            )
        doThrow(RuntimeException("Injected failure"))
            .`when`(mockContext)
            .revokeUriPermission(eq(testUri), anyInt())

        assertFailsWith<RuntimeException> {
            testProvider.revokeDocumentGrants("path:primary:error.txt")
        }
    }

    @Test
    fun testRevokeDocumentGrants_propagatesAlternateFailure() {
        val (mockContext, testProvider) = createSpyProviderContext()
        val alternateUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:error.txt",
            )
        doThrow(RuntimeException("Alternate failure"))
            .`when`(mockContext)
            .revokeUriPermission(eq(alternateUri), anyInt())

        val exception =
            assertFailsWith<RuntimeException> {
                testProvider.revokeDocumentGrants("path:primary:error.txt")
            }
        assertThat(exception).hasMessageThat().contains("Alternate failure")
    }

    @Test
    fun testRevokeDocumentGrants_aggregatesBothFailures() {
        val (mockContext, testProvider) = createSpyProviderContext()
        val primaryUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path:primary:error.txt",
            )
        val alternateUri =
            DocumentsContract.buildDocumentUri(
                LocalDocumentsProvider.AUTHORITY,
                "path.r:primary:error.txt",
            )

        doThrow(RuntimeException("Primary failure"))
            .`when`(mockContext)
            .revokeUriPermission(eq(primaryUri), anyInt())
        doThrow(RuntimeException("Alternate failure"))
            .`when`(mockContext)
            .revokeUriPermission(eq(alternateUri), anyInt())

        val exception =
            assertFailsWith<RuntimeException> {
                testProvider.revokeDocumentGrants("path:primary:error.txt")
            }

        assertThat(exception).hasMessageThat().contains("Primary failure")
        assertThat(exception.suppressed.size).isAtLeast(1)
        assertThat(exception.suppressed[0]).hasMessageThat().contains("Alternate failure")
    }
}
