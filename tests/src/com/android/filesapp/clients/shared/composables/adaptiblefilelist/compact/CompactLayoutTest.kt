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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.compact

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction.RowIntent
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CompactLayoutTest {

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    @Test
    fun buildRowData_file_mapsCorrectly() {
        val file =
            File(
                id = ItemId("source", "1", 0),
                displayName = "file.png",
                parent = placeholderRoot,
                mimeType = "image/png",
                size = 5000L,
                lastModifiedMs = 987654321L,
            )
        val layout = CompactLayout(onIntent = { _, _ -> })

        val rowData = layout.buildRowData(file) as CompactRowData

        assertThat(rowData.itemId).isEqualTo(file.id)
        assertThat(rowData.displayName).isEqualTo("file.png")
        assertThat(rowData.sizeBytes).isEqualTo(5000L)
        assertThat(rowData.dateModified).isEqualTo(987654321L)
        assertThat(rowData.mimeType).isEqualTo("image/png")
    }

    @Test
    fun buildRowData_directory_mapsCorrectly() {
        val dir =
            Directory(
                id = ItemId("source", "2", 0),
                displayName = "Photos",
                parent = placeholderRoot,
                lastModifiedMs = 123456789L,
            )
        val layout = CompactLayout(onIntent = { _, _ -> })

        val rowData = layout.buildRowData(dir) as CompactRowData

        assertThat(rowData.itemId).isEqualTo(dir.id)
        assertThat(rowData.displayName).isEqualTo("Photos")
        assertThat(rowData.sizeBytes).isEqualTo(-1L)
        assertThat(rowData.dateModified).isEqualTo(123456789L)
        assertThat(rowData.mimeType).isEqualTo(MIME_TYPE_DIR)
    }

    @Test
    fun onIntent_passesItemAndIntent() {
        var capturedItem: Item? = null
        var capturedIntent: RowIntent? = null
        val file =
            File(
                id = ItemId("source", "1", 0),
                displayName = "file.png",
                parent = placeholderRoot,
                mimeType = "image/png",
                size = 5000L,
                lastModifiedMs = 987654321L,
            )
        val layout =
            CompactLayout(
                onIntent = { item, intent ->
                    capturedItem = item
                    capturedIntent = intent
                }
            )
        val rowData = layout.buildRowData(file) as CompactRowData

        rowData.onIntent(RowIntent.Activate)

        assertThat(capturedItem).isEqualTo(file)
        assertThat(capturedIntent).isEqualTo(RowIntent.Activate)
    }
}
