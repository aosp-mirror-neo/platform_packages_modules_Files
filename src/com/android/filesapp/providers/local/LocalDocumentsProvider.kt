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

import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Point
import android.os.Binder
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.VisibleForTesting
import androidx.core.content.getSystemService
import com.android.filesapp.shared.providers.local.LdpUriUtils
import dagger.hilt.android.EntryPointAccessors
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import kotlin.io.path.extension
import kotlin.io.path.readAttributes

/**
 * [LocalDocumentsProvider] (LDP) is an internal [DocumentsProvider] implementation that handles
 * core physical file operations (such as `queryDocument`, `openDocument`, and `deleteDocument`). It
 * proxies direct access to the local filesystem for client applications that have been granted URI
 * permissions.
 *
 * Unlike standard storage providers, LDP is intentionally hidden from the System File Picker's
 * sidebar UI. Root discovery (`queryRoots`) explicitly returns an empty cursor by design so the
 * provider remains invisible to users. Furthermore, visual discovery methods (such as
 * `queryRecentDocuments` and `querySearchDocuments`) are natively delegated to the app's external
 * UI layer, so they are not implemented here.
 */
class LocalDocumentsProvider : DocumentsProvider() {

    private lateinit var mediaHandler: MediaDocumentHandler
    private lateinit var fileSystemHandler: FileSystemDocumentHandler

    // Defers thread-safe initialization to the first Binder call, while enabling shutdown() to
    // check isInitialized() without launching coroutines during teardown.
    private val trackerLazy = lazy {
        val appContext = requireContext().applicationContext
        val entryPoint =
            EntryPointAccessors.fromApplication<LocalDocumentsProviderEntryPoint>(appContext)

        StorageVolumeTracker(
            requireNotNull(appContext.getSystemService<StorageManager>()),
            appContext.observeStorageMountEvents(),
            entryPoint.getCoroutineScope(),
        )
    }
    @VisibleForTesting
    val storageVolumeTracker: StorageVolumeTracker
        get() = trackerLazy.value

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        mediaHandler = MediaDocumentHandler(ctx)
        fileSystemHandler = FileSystemDocumentHandler()
        return true
    }

    override fun shutdown() {
        if (trackerLazy.isInitialized()) {
            trackerLazy.value.stop()
        }
        super.shutdown()
    }

    /**
     * Resolves a [documentId] string into a [ParsedDocumentId] pointing to its canonical physical
     * [Path].
     *
     * Resolves symlinks and `../` relative path segments, throwing a [SecurityException] if the
     * resulting path escapes the storage volume's root directory.
     *
     * Note: For Tree URIs, directory-level traversal escapes within the volume are evaluated
     * separately by [isChildDocument].
     *
     * @throws FileNotFoundException if physical file resolution fails (e.g., broken symlinks). IO
     *   exceptions are deliberately wrapped in [FileNotFoundException] to satisfy the
     *   `DocumentsProvider` API contract for unresolvable documents, while preserving the true root
     *   cause.
     */
    @VisibleForTesting
    fun parseDocumentId(documentId: String): ParsedDocumentId {
        val parsed =
            LdpUriUtils.parse(documentId)
                ?: throw FileNotFoundException("Invalid document ID: $documentId")
        val volumePath =
            storageVolumeTracker.getVolumePath(parsed.volumeId)
                ?: throw FileNotFoundException("Volume not found: ${parsed.volumeId}")

        val targetPath =
            try {
                volumePath
                    .resolve(parsed.relativePath.trimStart('/'))
                    .toFile()
                    .canonicalFile
                    .toPath()
            } catch (e: IOException) {
                throw FileNotFoundException("Failed to resolve path: ${parsed.relativePath}")
                    .apply { initCause(e) }
            } catch (e: InvalidPathException) {
                throw FileNotFoundException("Invalid path formatting: ${parsed.relativePath}")
                    .apply { initCause(e) }
            }

        if (!targetPath.startsWith(volumePath)) {
            throw SecurityException("Path traversal attempt detected: $documentId")
        }

        val canonicalRelativePath = volumePath.relativize(targetPath).toString()
        if (LdpUriUtils.isRestrictedScopedStoragePath(canonicalRelativePath)) {
            throw SecurityException("Access to restricted scoped storage directories is blocked")
        }

        return ParsedDocumentId(parsed.volumeId, targetPath, parsed.isLocationRedacted)
    }

    /**
     * Non-throwing version of [parseDocumentId] optimized for high-throughput validations (e.g.,
     * [isChildDocument]) where caller only cares about structural validity and resolving the
     * physical path natively, bypassing the heavy Exception allocation pipeline.
     */
    private fun parseDocumentIdOrNull(documentId: String): ParsedDocumentId? {
        val parsed = LdpUriUtils.parse(documentId) ?: return null
        val volumePath = storageVolumeTracker.getVolumePath(parsed.volumeId) ?: return null

        val targetPath =
            try {
                volumePath
                    .resolve(parsed.relativePath.trimStart('/'))
                    .toFile()
                    .canonicalFile
                    .toPath()
            } catch (e: Exception) {
                Log.w(TAG, "Failed resolving path: $documentId", e)
                return null
            }

        if (!targetPath.startsWith(volumePath)) return null

        val canonicalRelativePath = volumePath.relativize(targetPath).toString()
        if (LdpUriUtils.isRestrictedScopedStoragePath(canonicalRelativePath)) return null

        return ParsedDocumentId(parsed.volumeId, targetPath, parsed.isLocationRedacted)
    }

    /**
     * Generates a `documentId` string for a physical [path] residing on the specified [volumeId].
     *
     * Computes the relative path distance between the underlying volume root and the target file to
     * safely serialize the state-free Provider document identifier.
     *
     * Throws [IllegalArgumentException] if [volumeId] is not found or [path] is outside the volume
     * root (in contrast to [parseDocumentId] which throws [FileNotFoundException] per
     * [DocumentsProvider] contracts).
     *
     * Example: Given volume "primary" (root: `/storage/emulated/0`) and file
     * `/storage/emulated/0/Downloads/foo.txt`, this returns `"path:primary:Downloads/foo.txt"`.
     *
     * Precondition: This method assumes [path] is a natively bounded physical filesystem path
     * generated from a trusted underlying iteration source (e.g. [Files.newDirectoryStream]). It
     * relies purely on lexical normalization mapped against mounting roots to construct URIs to
     * avoid immense looping disk I/O penalties. Untrusted user-provided string inputs should NEVER
     * be passed here directly.
     */
    @VisibleForTesting
    fun buildDocumentId(volumeId: String, path: Path, isLocationRedacted: Boolean = false): String {
        val volumePath =
            storageVolumeTracker.getVolumePath(volumeId)
                ?: throw IllegalArgumentException("Volume not found: $volumeId")

        val targetPath = path.toAbsolutePath().normalize()

        val relativePath =
            if (targetPath.startsWith(volumePath)) {
                volumePath.relativize(targetPath).toString()
            } else {
                throw IllegalArgumentException("File is not under root for volume: $volumeId")
            }

        return LdpUriUtils.buildDocumentId(volumeId, relativePath, isLocationRedacted)
            ?: throw IllegalArgumentException("Invalid document criteria for volume: $volumeId")
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        // TODO(b/506979297): Implement file system query semantics.
        throw UnsupportedOperationException("queryDocument is not yet implemented.")
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        // TODO(b/514115612): Implement file system traversal semantics.
        throw UnsupportedOperationException("queryChildDocuments is not yet implemented.")
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor {
        // TODO(b/506978679): Implement file open semantics.
        throw UnsupportedOperationException("openDocument is not yet implemented.")
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String,
    ): String {
        // TODO(b/506979139): Implement file create semantics.
        throw UnsupportedOperationException("createDocument is not yet implemented.")
    }

    override fun deleteDocument(documentId: String) {
        // TODO(b/506978528): Implement file delete semantics.
        throw UnsupportedOperationException("deleteDocument is not yet implemented.")
    }

    override fun renameDocument(documentId: String, displayName: String): String? {
        // TODO(b/506978479): Implement file rename semantics.
        throw UnsupportedOperationException("renameDocument is not yet implemented.")
    }

    override fun trashDocument(documentId: String): String? {
        // TODO(b/506978697): Implement file trash semantics.
        throw UnsupportedOperationException("trashDocument is not yet implemented.")
    }

    /**
     * Revokes active URI permission grants for the specified [documentId] and its location-redacted
     * or unredacted counterpart.
     *
     * In Storage Access Framework, when an underlying physical file path mutates (e.g. during
     * rename, move, or delete operations), its canonical Pure Path document ID changes. LDP must
     * synchronously clear all persisted URI permission grants issued to external applications for
     * the old document ID, preventing dangling access to obsolete paths or unintended access if a
     * new file is later created at the same path.
     *
     * Under LDP's URI strategy, each physical file can be addressed via two URI aliases: the
     * standard unredacted URI (`path:...`) and the location-redacted URI (`path.r:...`). Both
     * counterparts are revoked simultaneously to ensure complete revocation across both privacy
     * modes.
     */
    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    fun revokeDocumentGrants(documentId: String) {
        val token = Binder.clearCallingIdentity()
        try {
            var caughtException: Throwable? = null

            // 1. Attempt primary revocation
            try {
                revokeDocumentPermission(documentId)
            } catch (e: Throwable) {
                caughtException = e
            }

            // 2. Parse and attempt counterpart revocation, regardless of step 1 status
            val parsed = LdpUriUtils.parse(documentId)
            if (parsed != null) {
                val alternateId =
                    LdpUriUtils.buildDocumentId(
                        volumeId = parsed.volumeId,
                        relativePath = parsed.relativePath,
                        isLocationRedacted = !parsed.isLocationRedacted,
                    )
                if (alternateId != null) {
                    try {
                        revokeDocumentPermission(alternateId)
                    } catch (e: Throwable) {
                        if (caughtException != null) {
                            caughtException.addSuppressed(e)
                        } else {
                            caughtException = e
                        }
                    }
                }
            }

            // 3. Propagate aggregated failures safely
            caughtException?.let { throw it }
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    override fun restoreDocumentFromTrash(
        documentId: String,
        targetParentDocumentId: String?,
    ): String? {
        // TODO(b/506978678): Implement filesystem restore semantics.
        throw UnsupportedOperationException("restoreDocumentFromTrash is not yet implemented.")
    }

    override fun copyDocument(sourceDocumentId: String, targetParentDocumentId: String): String? {
        // TODO(b/506975860): Implement file copy semantics.
        throw UnsupportedOperationException("copyDocument is not yet implemented.")
    }

    override fun moveDocument(
        sourceDocumentId: String,
        sourceParentDocumentId: String,
        targetParentDocumentId: String,
    ): String? {
        // TODO(b/506978692): Implement file move semantics.
        throw UnsupportedOperationException("moveDocument is not yet implemented.")
    }

    override fun removeDocument(documentId: String, parentDocumentId: String) {
        // TODO(b/506979094): Implement file remove semantics.
        throw UnsupportedOperationException("removeDocument is not yet implemented.")
    }

    override fun findDocumentPath(
        parentDocumentId: String?,
        childDocumentId: String,
    ): DocumentsContract.Path? {
        // TODO(b/506979278): Implement find file path semantics.
        throw UnsupportedOperationException("findDocumentPath is not yet implemented.")
    }

    /**
     * Resolves the MIME type of the requested document.
     *
     * @param documentId the document to check.
     * @return the resolved MIME type, or [MIME_TYPE_DEFAULT] if unknown.
     * @throws FileNotFoundException if the document does not exist or cannot be accessed.
     */
    override fun getDocumentType(documentId: String): String {
        val path = parseDocumentId(documentId).path

        val attrs =
            try {
                path.readAttributes<BasicFileAttributes>()
            } catch (e: IOException) {
                // DocumentsProvider contract requires throwing FileNotFoundException upon access
                // failures.
                throw FileNotFoundException("File not found: $path").apply { initCause(e) }
            }

        if (attrs.isDirectory) {
            return Document.MIME_TYPE_DIR
        }

        val extension = path.extension
        if (extension.isEmpty()) {
            return MIME_TYPE_DEFAULT
        }

        val mimeType =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase(Locale.ROOT))
        return mimeType ?: MIME_TYPE_DEFAULT
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val parsedParentDocumentId = parseDocumentIdOrNull(parentDocumentId) ?: return false
        val parsedChildDocumentId = parseDocumentIdOrNull(documentId) ?: return false

        if (parsedParentDocumentId.volumeId != parsedChildDocumentId.volumeId) return false

        return parsedChildDocumentId.path.startsWith(parsedParentDocumentId.path)
    }

    override fun getDocumentMetadata(documentId: String): Bundle? {
        // TODO(b/506978985): Implement document metadata semantics.
        throw UnsupportedOperationException("getDocumentMetadata is not yet implemented.")
    }

    override fun openDocumentThumbnail(
        documentId: String,
        sizeHint: Point,
        signal: CancellationSignal?,
    ): AssetFileDescriptor? {
        // TODO(b/526662082): Implement thumbnail extraction semantics.
        throw UnsupportedOperationException("openDocumentThumbnail is not yet implemented.")
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        // Return an empty cursor to hide this provider from the system picker UI.
        return MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
    }

    companion object {
        const val AUTHORITY = "com.android.filesapp.local.documents"

        private const val TAG = "LocalDocumentsProvider"
        private const val MIME_TYPE_DEFAULT = "application/octet-stream"

        private val DEFAULT_ROOT_PROJECTION =
            arrayOf(
                DocumentsContract.Root.COLUMN_ROOT_ID,
                DocumentsContract.Root.COLUMN_FLAGS,
                DocumentsContract.Root.COLUMN_ICON,
                DocumentsContract.Root.COLUMN_TITLE,
                DocumentsContract.Root.COLUMN_DOCUMENT_ID,
                DocumentsContract.Root.COLUMN_AVAILABLE_BYTES,
            )
    }
}

/**
 * Represents a parsed and physically resolved Document ID.
 *
 * Used internally by [LocalDocumentsProvider] to guarantee the true canonical [path] pointer is
 * passed into native OS read/write operations alongside its source [volumeId] and privacy state.
 *
 * @param volumeId The storage volume identifier this file resides on.
 * @param path The natively canonicalized, absolute physical disk pointer.
 * @param isLocationRedacted True if the operation targets a privacy-redacted document ID.
 */
@VisibleForTesting
data class ParsedDocumentId(val volumeId: String, val path: Path, val isLocationRedacted: Boolean)
