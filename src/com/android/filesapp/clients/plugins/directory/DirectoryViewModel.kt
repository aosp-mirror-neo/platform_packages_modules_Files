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

import android.os.UserHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.android.filesapp.clients.shared.composables.adaptablefilelist.FileListState
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactLayout
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.ViewMode
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.ResolveTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DirectoryUiState(
    val sortColumn: Column,
    val sortDirection: SortDirection,
    val viewMode: ViewMode,
    val breadcrumbItems: List<Item>,
    val fileListState: FileListState,
)

/**
 * DirectoryViewModel coordinates the loading of files and directories for a specific path.
 *
 * It uses the [LocalServiceConnector] to resolve the current directory and fetch its children using
 * the Paging 3 library.
 */
@HiltViewModel
class DirectoryViewModel
@Inject
constructor(
    private val navigator: Navigator,
    private val localServiceConnector: LocalServiceConnector,
) : ViewModel() {

    private val route: Flow<Route.Directory?> =
        navigator.currentRoute.map { it as? Route.Directory }.distinctUntilChanged()

    private val _sortColumn = MutableStateFlow(Column.NAME)
    private val _sortDirection = MutableStateFlow(SortDirection.ASCENDING)
    private val _viewMode = MutableStateFlow(ViewMode.List)

    /** The resolved directory item for the current route. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val directoryItem: StateFlow<LoadingResponse<Item>> =
        localServiceConnector.service
            .flatMapLatest { service ->
                route.flatMapLatest { activeRoute ->
                    if (service == null || activeRoute == null) {
                        flowOf(LoadingResponse.Loading())
                    } else {
                        val userHandle = UserHandle.of(UserHandle.myUserId())
                        service.resolve(userHandle, ResolveTarget.ItemId(activeRoute.itemId))
                    }
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                LoadingResponse.Loading(),
            )

    /** Paginated stream of children for the current directory. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedItems: Flow<PagingData<Item>> =
        directoryItem
            .map { (it as? LoadingResponse.Success)?.data }
            .distinctUntilChangedBy { it?.id }
            .flatMapLatest { item ->
                if (item == null) {
                    flowOf(PagingData.empty())
                } else {
                    flow {
                        coroutineScope {
                            val queryable = item.capabilities.queryable
                            if (queryable != null) {
                                val queryResult = queryable.children(this)
                                val pagingFlow =
                                    Pager(PagingConfig(pageSize = 20)) {
                                            queryResult.pagingSourceFactory()
                                        }
                                        .flow
                                emitAll(pagingFlow)
                            } else {
                                emit(PagingData.empty())
                            }
                        }
                    }
                }
            }
            .cachedIn(viewModelScope)

    private val layout =
        CompactLayout(
            onActivate = { item ->
                if (item is Directory) {
                    navigator.navigate(
                        Route.Directory(item.id.source, item.id.internalId, item.id.userId)
                    )
                }
            }
        )

    /** Current list of breadcrumb items derived from the directory hierarchy. */
    private val breadcrumbItems: StateFlow<List<Item>> =
        directoryItem
            .map { loadResult ->
                val item = (loadResult as? LoadingResponse.Success)?.data ?: return@map emptyList()
                val path = mutableListOf<Item>()
                var current: Item? = item
                while (current != null) {
                    path.add(0, current)
                    current =
                        (current as? Container)?.let { if (it is Directory) it.parent else null }
                }
                path
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The UI StateFlow combines sort and view mode states with the dynamic breadcrumbs. */
    val uiState: StateFlow<DirectoryUiState> =
        combine(_sortColumn, _sortDirection, _viewMode, breadcrumbItems) {
                sortColumn,
                sortDirection,
                viewMode,
                breadcrumbs ->
                DirectoryUiState(
                    sortColumn = sortColumn,
                    sortDirection = sortDirection,
                    viewMode = viewMode,
                    breadcrumbItems = breadcrumbs,
                    fileListState = FileListState(pagedItems, layout),
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue =
                    DirectoryUiState(
                        sortColumn = _sortColumn.value,
                        sortDirection = _sortDirection.value,
                        viewMode = _viewMode.value,
                        breadcrumbItems = emptyList(),
                        fileListState = FileListState(pagedItems, layout),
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
