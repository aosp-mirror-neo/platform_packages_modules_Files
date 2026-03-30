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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist

import androidx.compose.runtime.Stable
import androidx.paging.PagingData
import androidx.paging.map
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout.RowData
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * FileListState translates [Item] (e.g. [File] or [Directory]) to the specific layout requirements
 * needed for rendering. It manages the paging and transformation of items to provide a stable
 * stream of renderable row data.
 */
@Stable
class FileListState(items: Flow<PagingData<Item>>, layout: Layout) {
    val pagingData: Flow<PagingData<RowData>> =
        items.map { pagingData -> pagingData.map { item -> layout.buildRowData(item) } }
}
