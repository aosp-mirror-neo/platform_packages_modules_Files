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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnHeader
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnRow
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnRowData
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactRow
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactRowData
import com.android.filesapp.clients.shared.composables.adaptablefilelist.interaction.RowIntent
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.SelectionMode
import com.android.filesapp.shared.Item
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * AdaptableFileList renders a list of items based on the provided [FileListState]. It handles
 * paging and adapts to different row layouts depending on the data provided by the state.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdaptableFileList(state: FileListState, modifier: Modifier = Modifier) {
    val lazyListState = rememberLazyListState()
    val selection = LocalSelection.current
    val pagingItems = remember(state.items) { state.items }.collectAsLazyPagingItems()

    val handleIntent: (Item, RowIntent) -> Unit =
        remember(selection, state.layout) {
            { item, intent ->
                val currentSelection = selection.state.value
                val isMultiSelectActive =
                    currentSelection.selectionMode == SelectionMode.Active &&
                        currentSelection.items.isNotEmpty()

                when (intent) {
                    RowIntent.RangeToggle -> {
                        selection.toggle(item, SelectionMode.Active)
                    }
                    RowIntent.ToggleOrActivate -> {
                        if (isMultiSelectActive) {
                            selection.toggle(item, SelectionMode.Active)
                        } else {
                            state.layout.onActivate(item)
                        }
                    }
                    RowIntent.Activate -> {
                        state.layout.onActivate(item)
                    }
                    RowIntent.SingleSelect -> {
                        selection.toggle(item, SelectionMode.Passive)
                    }
                }
            }
        }

    Column(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
        when {
            pagingItems.loadState.refresh is LoadState.Loading && pagingItems.itemCount == 0 -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            pagingItems.loadState.refresh is LoadState.Error -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.file_list_failed_loading_files))
                }
            }

            else -> {
                LazyColumn(state = lazyListState, modifier = Modifier.fillMaxSize()) {
                    val layout = state.layout
                    if (layout is ColumnLayout) {
                        stickyHeader(key = "column_layout_header") {
                            ColumnHeader(onColumnHeaderClicked = layout.onColumnHeaderClicked)
                        }
                    }

                    items(count = pagingItems.itemCount, key = pagingItems.itemKey { it.id }) {
                        index ->
                        val item = pagingItems[index] ?: return@items

                        // Connect an item to the global selection state while preventing
                        // unnecessary rerenders. Because unrelated selection updates trigger a
                        // global state change, derive the specific highlight status for an item and
                        // block unchanged emissions. This ensures Compose only redraws the row when
                        // its actual status changes. Cache this pipeline to avoid rebuilding it
                        // until the actual Item changes.
                        val itemSelectionState by
                            remember(item.id, selection) {
                                    selection.state
                                        .map { state ->
                                            if (state.items.any { it.id == item.id }) {
                                                when (state.selectionMode) {
                                                    SelectionMode.Active ->
                                                        RowSelectionState.CheckSelect
                                                    SelectionMode.Passive ->
                                                        RowSelectionState.Highlighted
                                                }
                                            } else {
                                                RowSelectionState.None
                                            }
                                        }
                                        .distinctUntilChanged()
                                }
                                .collectAsState(RowSelectionState.None)

                        val rowData = remember(item) { state.layout.buildRowData(item) }

                        when (rowData) {
                            is CompactRowData -> {
                                CompactRow(
                                    rowData = rowData,
                                    selectionState = itemSelectionState,
                                    onIntent = { intent -> handleIntent(item, intent) },
                                )
                            }
                            is ColumnRowData -> {
                                ColumnRow(
                                    rowData = rowData,
                                    selectionState = itemSelectionState,
                                    onIntent = { intent -> handleIntent(item, intent) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
