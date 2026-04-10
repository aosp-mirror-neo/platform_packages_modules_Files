/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.android.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients.shared.composables.adaptablefilelist.column

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.android.filesapp.tests.helpers.createTestRoot
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ColumnLayoutTest {

    @Test
    fun buildRowData_file_mapsCorrectly() {
        val file = createTestFile()
        val layout = ColumnLayout()

        val rowData = layout.buildRowData(file) as ColumnRowData

        with(rowData) {
            assertThat(itemId).isEqualTo(file.id)
            assertThat(displayName).isEqualTo(file.displayName)
            assertThat(sizeBytes).isEqualTo(file.size)
            assertThat(dateModified).isEqualTo(file.lastModifiedMs)
            assertThat(mimeType).isEqualTo(file.mimeType)
        }
    }

    @Test
    fun buildRowData_directory_mapsCorrectly() {
        val dir = createTestDirectory()
        val layout = ColumnLayout()

        val rowData = layout.buildRowData(dir) as ColumnRowData

        with(rowData) {
            assertThat(itemId).isEqualTo(dir.id)
            assertThat(displayName).isEqualTo(dir.displayName)
            assertThat(sizeBytes).isNull()
            assertThat(dateModified).isEqualTo(dir.lastModifiedMs)
            assertThat(mimeType).isEqualTo(MIME_TYPE_DIR)
        }
    }

    @Test
    fun buildRowData_root_mapsCorrectly() {
        val root = createTestRoot()
        val layout = ColumnLayout()

        val rowData = layout.buildRowData(root) as ColumnRowData

        with(rowData) {
            assertThat(itemId).isEqualTo(root.id)
            assertThat(displayName).isEqualTo(root.displayName)
            assertThat(sizeBytes).isNull()
            assertThat(dateModified).isEqualTo(root.lastModifiedMs)
            assertThat(mimeType).isNull()
        }
    }
}
