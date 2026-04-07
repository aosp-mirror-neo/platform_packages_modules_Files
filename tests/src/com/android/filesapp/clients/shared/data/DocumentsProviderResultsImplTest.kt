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

import android.database.Cursor
import android.database.MatrixCursor
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class DocumentsProviderResultsImplTest {

    private val source = "test_source"
    private val userId = 0
    private val placeholderRoot =
        Root(
            id = ItemId(source, "root", userId),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    @Test
    fun createItems_mapsCorrectly() {
        val cursor =
            MatrixCursor(COLUMNS).apply {
                addRow(
                    arrayOf<Any>("1", "Folder", DocumentsContract.Document.MIME_TYPE_DIR, 0L, 1000L)
                )
                addRow(arrayOf<Any>("2", "File", "text/plain", 123L, 2000L))
            }
        val results = DocumentsProviderResultsImpl(cursor, source, userId, placeholderRoot)

        val items = results.createItems()

        assertThat(items).hasSize(2)
        assertThat(items[0]).isInstanceOf(Directory::class.java)
        val directory = items[0] as Directory
        assertThat(directory.id).isEqualTo(ItemId(source, "1", userId))
        assertThat(directory.displayName).isEqualTo("Folder")
        assertThat(directory.lastModifiedMs).isEqualTo(1000L)

        assertThat(items[1]).isInstanceOf(File::class.java)
        val file = items[1] as File
        assertThat(file.id).isEqualTo(ItemId(source, "2", userId))
        assertThat(file.displayName).isEqualTo("File")
        assertThat(file.mimeType).isEqualTo("text/plain")
        assertThat(file.size).isEqualTo(123L)
        assertThat(file.lastModifiedMs).isEqualTo(2000L)
    }

    @Test
    fun createItems_returnsEmpty_whenMandatoryColumnsMissing() {
        val cursor = MatrixCursor(arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID))
        val results = DocumentsProviderResultsImpl(cursor, source, userId, placeholderRoot)

        val items = results.createItems()

        assertThat(items).isEmpty()
    }

    @Test
    fun createItems_skipsRow_whenMandatoryFieldIsNull() {
        val cursor =
            MatrixCursor(COLUMNS).apply {
                // Null ID
                addRow(arrayOf<Any?>(null, "Name", "text/plain", 0L, 0L))
                // Null Display Name
                addRow(arrayOf<Any?>("2", null, "text/plain", 0L, 0L))
                // Null MIME Type
                addRow(arrayOf<Any?>("3", "Name", null, 0L, 0L))
                // Valid row
                addRow(arrayOf<Any>("4", "Valid", "text/plain", 0L, 0L))
            }
        val results = DocumentsProviderResultsImpl(cursor, source, userId, placeholderRoot)

        val items = results.createItems()

        assertThat(items).hasSize(1)
        assertThat(items[0].id).isEqualTo(ItemId(source, "4", userId))
    }

    @Test
    fun createItems_usesDefaultValues_whenOptionalColumnsMissing() {
        val minimalColumns =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
        val cursor =
            MatrixCursor(minimalColumns).apply { addRow(arrayOf<Any>("1", "Name", "text/plain")) }
        val results = DocumentsProviderResultsImpl(cursor, source, userId, placeholderRoot)

        val items = results.createItems()

        assertThat(items).hasSize(1)
        val file = items[0] as File
        assertThat(file.size).isEqualTo(0L)
        assertThat(file.lastModifiedMs).isEqualTo(0L)
    }

    @Test
    fun close_closesCursor() {
        val cursor = mock<Cursor>()
        val results = DocumentsProviderResultsImpl(cursor, source, userId, placeholderRoot)

        results.close()

        verify(cursor).close()
    }

    companion object {
        private val COLUMNS =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
    }
}
