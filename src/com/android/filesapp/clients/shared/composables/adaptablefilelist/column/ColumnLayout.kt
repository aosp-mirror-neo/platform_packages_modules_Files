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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.column

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import androidx.compose.runtime.Stable
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.RowData
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root

/**
 * ColumnLayout transforms backend items into metadata suitable for multi-column display. It
 * provides a sorting-aware interface through the [onColumnHeaderClicked] callback.
 */
@Stable
class ColumnLayout(
    override val onActivate: (Item) -> Unit = {},
    val onColumnHeaderClicked: (Column) -> Unit = {},
) : Layout() {
    override fun buildRowData(item: Item): RowData =
        ColumnRowData(
            itemId = item.id,
            displayName = item.displayName,
            sizeBytes =
                when (item) {
                    is File -> item.size
                    is Directory -> null
                    is Root -> null
                },
            dateModified = item.lastModifiedMs,
            mimeType =
                when (item) {
                    is File -> item.mimeType
                    is Directory -> MIME_TYPE_DIR
                    is Root -> null
                },
        )
}
