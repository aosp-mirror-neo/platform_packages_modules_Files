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
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout.RowData
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item

/**
 * CompactLayout defines how to transform backend items into compact row data. It isolates the
 * extraction logic from the UI components, allowing the list to remain agnostic of the underlying
 * data source while ensuring only required properties are processed.
 */
class CompactLayout(override val onIntent: (Item, RowIntent) -> Unit) : Layout() {
    override fun buildRowData(item: Item): RowData =
        CompactRowData(
            itemId = item.id,
            displayName = item.displayName,
            sizeBytes =
                when (item) {
                    is File -> item.size
                    else -> -1L
                },
            dateModified = item.lastModifiedMs,
            mimeType =
                when (item) {
                    is File -> item.mimeType
                    is Directory -> MIME_TYPE_DIR
                    else -> null
                },
            onIntent = { intent -> onIntent(item, intent) },
        )
}
