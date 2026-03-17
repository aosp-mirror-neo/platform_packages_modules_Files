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

package com.android.filesapp.clients.shared.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.ui.LocalWindowSizeClass
import com.android.filesapp.clients.shared.ui.thenIf
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.SortDirection

/** Defines the set of columns displayed on different screen sizes. */
private fun displayedColumns(widthSizeClass: WindowWidthSizeClass): List<Column> {
    return when (widthSizeClass) {
        WindowWidthSizeClass.Expanded ->
            listOf(Column.NAME, Column.TYPE, Column.SIZE, Column.MODIFIED)
        else -> listOf(Column.NAME)
    }
}

/**
 * FilesListHeader displays the column headers in the file list. The list headers display the
 * current sort order and [onHeaderClicked] should change sort column and toggle sort direction.
 */
@Composable
fun FilesListHeader(
    columns: List<Column>,
    sortColumn: Column,
    sortDirection: SortDirection,
    onHeaderClicked: ((Column) -> Unit)? = null,
) {
    Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceBright) {
        Row(
            modifier =
                Modifier.fillMaxWidth().padding(horizontal = 32.dp).testTag("FilesListHeader"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for ((index, column) in columns.withIndex()) {
                Row(
                    // The first column (usually name) gets double the space.
                    modifier =
                        Modifier.weight(if (index == 0) 1f else 0.5f).thenIf(
                            onHeaderClicked != null
                        ) {
                            Modifier.clickable { onHeaderClicked!!(column) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val columnName =
                        stringResource(
                            when (column) {
                                Column.NAME -> com.android.filesapp.R.string.column_name
                                Column.TYPE -> com.android.filesapp.R.string.column_type
                                Column.SIZE -> com.android.filesapp.R.string.column_size
                                Column.MODIFIED -> com.android.filesapp.R.string.column_modified
                            }
                        )
                    Text(
                        columnName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                    )
                    if (sortColumn == column) {
                        Icon(
                            if (sortDirection == SortDirection.DESCENDING) {
                                Icons.Outlined.ArrowDownward
                            } else {
                                Icons.Outlined.ArrowUpward
                            },
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                            contentDescription =
                                stringResource(com.android.filesapp.R.string.sort_by, columnName),
                        )
                    }
                }
            }
        }
    }
}

/** FilesListItem displays a row (using the provided [columns]) in the file list. */
@Composable
fun FilesListItem(columns: List<Column>, item: Item, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.padding(horizontal = 12.dp) // Outer padding
                .fillMaxWidth()
                .clip(RoundedCornerShape(50)) // Clip ripple and background to pill shape
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp), // Inner padding
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for ((index, column) in columns.withIndex()) {
            val text =
                when (column) {
                    Column.NAME -> item.displayName
                    Column.TYPE -> item.FormattedType()
                    Column.SIZE -> item.FormattedSize()
                    Column.MODIFIED -> item.FormattedLastModified()
                }
            // The first column includes the icon and gets 1f weight (double other columns).
            if (index == 0) {
                Row(
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = item.Icon(),
                        tint = item.IconTint(),
                        contentDescription = null,
                    )
                    Text(text = text, modifier = Modifier.padding(start = 8.dp))
                }
            } else {
                Text(
                    text = text,
                    modifier = Modifier.weight(0.5f).padding(vertical = 8.dp, horizontal = 8.dp),
                )
            }
        }
    }
}

/**
 * FilesListLayout renders a list of files formatted in a detailed list. The list headers display
 * the current sort order. When [onHeaderClicked] is supplied, the headers are clickable and clicks
 * should change sort column and toggle sort direction.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesListLayout(
    items: List<Item>,
    onItemClick: (Item) -> Unit,
    sortColumn: Column,
    sortDirection: SortDirection,
    onHeaderClicked: ((Column) -> Unit)? = null,
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val columns = displayedColumns(windowSizeClass.widthSizeClass)
    Row(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(modifier = Modifier.testTag("FilesListLayout")) {
            stickyHeader {
                FilesListHeader(
                    columns = columns,
                    sortColumn = sortColumn,
                    sortDirection = sortDirection,
                    onHeaderClicked = onHeaderClicked,
                )
            }
            // TODO: Implement an empty state when the list is empty.
            items(items, key = { item -> item.id }) { item ->
                FilesListItem(columns = columns, item = item, onClick = { onItemClick(item) })
            }
        }
    }
}
