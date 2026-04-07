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

package com.android.filesapp.clients.shared.data

import android.database.ContentObserver
import android.database.Cursor
import android.provider.DocumentsContract
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.shared.ItemId
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Production implementation of [DocumentsProviderResults] that wraps a [Cursor].
 *
 * This class caches column indices for the [Cursor] to optimize row-to-object mapping. To avoid
 * repeated string-based column lookups during iteration, these indices are determined once.
 */
class DocumentsProviderResultsImpl(
    private var cursor: Cursor?,
    private val source: String,
    private val userId: Int,
    private val parent: Container,
) : DocumentsProviderResults {

    override fun createItems(): List<Item> {
        val currentCursor = cursor ?: return emptyList()

        // Cursor.getColumnIndex performs a linear string comparison scan. For large result sets,
        // calling this on every row can become a performance bottleneck. We cache these indices
        // here to allow O(1) access during row mapping.
        val docIdIndex = currentCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val displayNameIndex =
            currentCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeTypeIndex =
            currentCursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeIndex = currentCursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val lastModifiedIndex =
            currentCursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        if (docIdIndex == -1 || displayNameIndex == -1 || mimeTypeIndex == -1) {
            return emptyList()
        }

        val items = mutableListOf<Item>()
        if (currentCursor.moveToFirst()) {
            do {
                // Mandatory fields according to DocumentsContract. These should not be null for a
                // valid document.
                val internalId = currentCursor.getString(docIdIndex) ?: continue
                val displayName = currentCursor.getString(displayNameIndex) ?: continue
                val mimeType = currentCursor.getString(mimeTypeIndex) ?: continue

                val id = ItemId(source, internalId, userId)

                // TODO(b/466858418): Use a better placeholder, not 0L which shows up as "Jan 1
                // 1970"
                val lastModifiedMs =
                    if (lastModifiedIndex != -1) currentCursor.getLong(lastModifiedIndex) else 0L

                val itemId = ItemId(source, internalId, userId)

                val item =
                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        Directory(
                            itemId,
                            displayName,
                            parent = parent,
                            lastModifiedMs = lastModifiedMs,
                        )
                    } else {
                        val size = if (sizeIndex != -1) currentCursor.getLong(sizeIndex) else 0L
                        File(
                            itemId,
                            displayName,
                            parent = parent,
                            lastModifiedMs = lastModifiedMs,
                            mimeType = mimeType,
                            size = size,
                        )
                    }
                items.add(item)
            } while (currentCursor.moveToNext())
        }
        return items
    }

    /**
     * Suspends the current coroutine until the underlying cursor detects a data change.
     *
     * This method provides a clean, coroutine-native way to wait for updates without blocking
     * threads or managing manual callback registrations in the calling code. It utilizes
     * [suspendCancellableCoroutine] to ensure that the internal [ContentObserver] is correctly
     * unregistered if the coroutine is cancelled while waiting.
     *
     * If the underlying cursor is already null, it resumes immediately to allow the caller to
     * handle the error or terminal state.
     */
    override suspend fun awaitChange() =
        suspendCancellableCoroutine<Unit> { cont ->
            val currentCursor = cursor
            if (currentCursor == null) {
                cont.resume(Unit)
                return@suspendCancellableCoroutine
            }

            val obs =
                object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean) {
                        currentCursor.unregisterContentObserver(this)
                        // Resume the coroutine to signal that data has changed.
                        if (cont.isActive) cont.resume(Unit)
                    }
                }

            currentCursor.registerContentObserver(obs)

            // Ensure we unregister the observer if the caller's scope is cancelled.
            cont.invokeOnCancellation { currentCursor.unregisterContentObserver(obs) }
        }

    override fun close() {
        // We don't need to manually unregister any observer here because the observer used in
        // awaitChange is local to that method and is automatically unregistered via
        // invokeOnCancellation if the coroutine is cancelled. If the coroutine resumes, closing
        // the cursor will automatically unregister any remaining observers.
        cursor?.close()
        cursor = null
    }
}
