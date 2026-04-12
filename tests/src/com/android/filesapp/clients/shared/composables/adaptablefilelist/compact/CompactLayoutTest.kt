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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CompactLayoutTest {

    @Test
    fun buildRowData_file_mapsCorrectly() {
        val file =
            createTestFile(
                id = "1",
                displayName = "file.png",
                mimeType = "image/png",
                size = 5000L,
                lastModifiedMs = 987654321L,
            )
        val layout = CompactLayout(onActivate = {})

        val rowData = layout.buildRowData(file) as CompactRowData

        assertThat(rowData.itemId).isEqualTo(file.id)
        assertThat(rowData.displayName).isEqualTo("file.png")
        assertThat(rowData.sizeBytes).isEqualTo(5000L)
        assertThat(rowData.dateModified).isEqualTo(987654321L)
        assertThat(rowData.mimeType).isEqualTo("image/png")
    }

    @Test
    fun buildRowData_directory_mapsCorrectly() {
        val dir = createTestDirectory(id = "2", displayName = "Photos", lastModifiedMs = 123456789L)
        val layout = CompactLayout(onActivate = {})

        val rowData = layout.buildRowData(dir) as CompactRowData

        assertThat(rowData.itemId).isEqualTo(dir.id)
        assertThat(rowData.displayName).isEqualTo("Photos")
        assertThat(rowData.sizeBytes).isEqualTo(-1L)
        assertThat(rowData.dateModified).isEqualTo(123456789L)
        assertThat(rowData.mimeType).isEqualTo(MIME_TYPE_DIR)
    }

    @Test
    fun layout_onActivate_isTriggered() {
        var activatedItem: Item? = null
        val file =
            createTestFile(
                id = "1",
                displayName = "file.png",
                mimeType = "image/png",
                size = 5000L,
                lastModifiedMs = 987654321L,
            )
        val layout = CompactLayout(onActivate = { activatedItem = it })

        layout.onActivate(file)

        assertThat(activatedItem).isEqualTo(file)
    }
}
