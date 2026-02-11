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

package com.android.filesapp.plugins.recents.ui

import androidx.compose.runtime.Composable
import com.android.filesapp.shared.files.Column
import com.android.filesapp.shared.files.SortDirection
import com.android.filesapp.shared.files.ui.FilesListLayout

/**
 * RecentsScreen renders the list of recently accessed files.
 *
 * TODO: Currently empty until the datasource has been implemented.
 */
@Composable
fun RecentsScreen() {
    FilesListLayout(
        items = emptyList(),
        onItemClick = {},
        sortColumn = Column.NAME,
        sortDirection = SortDirection.DESCENDING,
        onHeaderClicked = {},
    )
}
