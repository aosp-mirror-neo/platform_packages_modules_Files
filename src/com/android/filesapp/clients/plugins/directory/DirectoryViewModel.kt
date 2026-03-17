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

package com.android.filesapp.clients.plugins.directory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.clients.shared.files.ViewMode
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DirectoryUiState(
    val items: List<Item>,
    val sortColumn: Column,
    val sortDirection: SortDirection,
    val viewMode: ViewMode,
    val breadcrumbItems: List<Item>,
)

/**
 * Currently a hard-coded list of files and directories.
 *
 * In the future DirectoryViewModel will be responsible for using [FilesDataSource] to load files
 * and directories in [CurrentPath].
 */
@HiltViewModel
class DirectoryViewModel @Inject constructor() : ViewModel() {
    private val placeholderRoot =
        Root(
            id = ItemId("directory", "root", 0),
            displayName = "Home",
            totalBytes = 0,
            availableBytes = 0,
        )

    // TODO: Replace with real data.
    private val _items =
        MutableStateFlow<List<Item>>(
            listOf(
                Directory(
                    id = ItemId("mock_source", "1", 0),
                    displayName = "Documents",
                    parent = placeholderRoot,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24 * 3,
                ),
                Directory(
                    id = ItemId("mock_source", "2", 0),
                    displayName = "Pictures",
                    parent = placeholderRoot,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24 * 2,
                ),
                Directory(
                    id = ItemId("mock_source", "3", 0),
                    displayName = "Music",
                    parent = placeholderRoot,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24,
                ),
                File(
                    id = ItemId("mock_source", "4", 0),
                    displayName = "vacation.jpg",
                    parent = placeholderRoot,
                    mimeType = "image/jpeg",
                    size = 1024 * 500,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24,
                ),
                File(
                    id = ItemId("mock_source", "5", 0),
                    displayName = "report.pdf",
                    parent = placeholderRoot,
                    mimeType = "application/pdf",
                    size = 1024 * 1500,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 2,
                ),
                File(
                    id = ItemId("mock_source", "6", 0),
                    displayName = "song.mp3",
                    parent = placeholderRoot,
                    mimeType = "audio/mpeg",
                    size = 1024 * 5000,
                    lastModifiedMs = System.currentTimeMillis(),
                ),
            )
        )

    private val _sortColumn = MutableStateFlow(Column.NAME)
    private val _sortDirection = MutableStateFlow(SortDirection.ASCENDING)
    private val _viewMode = MutableStateFlow(ViewMode.List)
    private val _breadcrumbItems =
        MutableStateFlow<List<Item>>(
            listOf(
                placeholderRoot,
                Directory(
                    id = ItemId("mock_source", "folder1", 0),
                    displayName = "Documents",
                    parent = placeholderRoot,
                    lastModifiedMs = 0,
                ),
            )
        )

    /**
     * The UI StateFlow combines the list of [Item]s with sort and view mode states.
     *
     * TODO: Implement sorting of [items].
     * TODO: Sync the sort and viewMode state between search and directory plugin.
     */
    val uiState: StateFlow<DirectoryUiState> =
        combine(_items, _sortColumn, _sortDirection, _viewMode, _breadcrumbItems) {
                items,
                sortColumn,
                sortDirection,
                viewMode,
                breadcrumbItems ->
                DirectoryUiState(
                    items = items,
                    sortColumn = sortColumn,
                    sortDirection = sortDirection,
                    viewMode = viewMode,
                    breadcrumbItems = breadcrumbItems,
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue =
                    DirectoryUiState(
                        items = emptyList(),
                        sortColumn = _sortColumn.value,
                        sortDirection = _sortDirection.value,
                        viewMode = _viewMode.value,
                        breadcrumbItems = _breadcrumbItems.value,
                    ),
            )

    /**
     * updateSort to sort by [column], if [column] is already the sort column, this changes the sort
     * direction.
     */
    fun updateSort(column: Column) {
        if (_sortColumn.value == column) {
            _sortDirection.value =
                if (_sortDirection.value == SortDirection.ASCENDING) {
                    SortDirection.DESCENDING
                } else {
                    SortDirection.ASCENDING
                }
        } else {
            _sortColumn.value = column
            _sortDirection.value = SortDirection.ASCENDING
        }
    }

    /** updateViewMode changes viewMode to provided [viewMode]. */
    fun updateViewMode(viewMode: ViewMode) {
        _viewMode.value = viewMode
    }
}
