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

package com.android.filesapp.clients.plugins.recents

import android.provider.DocumentsContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.clients.plugins.recents.data.RecentsDataSource
import com.android.filesapp.clients.shared.files.ViewMode
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class RecentsUiState(
    val sortColumn: Column,
    val sortDirection: SortDirection,
    val viewMode: ViewMode,
    val items: List<Item>,
)

/**
 * RecentsViewModel manages the state for the Recents screen.
 *
 * It provides a [StateFlow] of [RecentsUiState] which includes sorted [Item]s and manages
 * user-controlled sorting and view mode preferences.
 */
@HiltViewModel
class RecentsViewModel @Inject constructor(private val dataSource: RecentsDataSource) :
    ViewModel() {

    private val _sortColumn = MutableStateFlow(Column.MODIFIED)
    private val _sortDirection = MutableStateFlow(SortDirection.DESCENDING)
    private val _viewMode = MutableStateFlow(ViewMode.List)

    val uiState: StateFlow<RecentsUiState> =
        combine(dataSource.items, _sortColumn, _sortDirection, _viewMode) {
                items,
                sortColumn,
                sortDirection,
                viewMode ->
                RecentsUiState(
                    sortColumn = sortColumn,
                    sortDirection = sortDirection,
                    viewMode = viewMode,
                    items = sortItems(items, sortColumn, sortDirection),
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue =
                    RecentsUiState(
                        sortColumn = _sortColumn.value,
                        sortDirection = _sortDirection.value,
                        viewMode = _viewMode.value,
                        items = emptyList(),
                    ),
            )

    private fun sortItems(list: List<Item>, column: Column, direction: SortDirection): List<Item> {
        val comparator =
            when (column) {
                Column.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
                Column.TYPE ->
                    compareBy<Item> {
                        when (it) {
                            is Directory -> DocumentsContract.Document.MIME_TYPE_DIR
                            is File -> it.mimeType
                            is Root -> ""
                        }
                    }
                Column.SIZE ->
                    compareBy<Item> {
                        when (it) {
                            is File -> it.size
                            is Root -> it.totalBytes
                            is Directory -> 0L
                        }
                    }
                Column.MODIFIED ->
                    compareBy<Item> {
                        when (it) {
                            is File -> it.lastModifiedMs
                            is Directory -> it.lastModifiedMs
                            is Root -> 0L
                        }
                    }
            }

        val finalComparator =
            if (direction == SortDirection.ASCENDING) {
                comparator
            } else {
                comparator.reversed()
            }

        return list.sortedWith(finalComparator)
    }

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

    fun updateViewMode(viewMode: ViewMode) {
        _viewMode.value = viewMode
    }
}
