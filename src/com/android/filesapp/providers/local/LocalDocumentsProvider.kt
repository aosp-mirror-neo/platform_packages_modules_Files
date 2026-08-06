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
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import androidx.core.content.getSystemService
import dagger.hilt.android.EntryPointAccessors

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
    private val storageVolumeTracker: StorageVolumeTracker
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

    override fun getDocumentType(documentId: String): String {
        // TODO(b/526662296): Implement document type semantics.
        throw UnsupportedOperationException("getDocumentType is not yet implemented.")
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        // TODO(b/526661032): Implement child document semantics.
        throw UnsupportedOperationException("isChildDocument is not yet implemented.")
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
        const val AUTHORITY_SUFFIX = ".local.documents"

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
