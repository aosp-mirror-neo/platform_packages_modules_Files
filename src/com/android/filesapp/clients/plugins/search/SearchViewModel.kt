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

package com.android.filesapp.clients.plugins.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.transformLatest

/**
 * Manage the state and business logic for search UI components.
 *
 * Capture user input, debounce rapid search terms, and execute backend queries. Centralizing this
 * state ensures the search query, active filters, and results are retained across UI recompositions
 * or configuration changes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel
@Inject
constructor(
    private val localServiceConnector: LocalServiceConnector,
    private val userMonitor: UserMonitor,
) : ViewModel() {
    private val _searchTerm = MutableStateFlow("")

    private val _showFilters = MutableStateFlow(false)
    val showFilters: StateFlow<Boolean> = _showFilters.asStateFlow()

    private val searchTermFlow: Flow<String> =
        _searchTerm.transformLatest { term ->
            if (term.isNotEmpty()) {
                delay(300.milliseconds)
            }
            emit(term)
        }

    val searchResults: Flow<PagingData<Item>> =
        combine(searchTermFlow, localServiceConnector.service, userMonitor.state) {
                term,
                service,
                userState ->
                val query = if (term.isEmpty()) null else Query.Search(term)

                if (query == null || service == null) {
                    null
                } else {
                    service.query(userState.activeProfile.handle, query)
                }
            }
            // TODO(b/530870729): We should handle the situation where query is null or service is
            // not connected by appropriately showing some UI to indicate this.
            .filterNotNull()
            .flatMapLatest { result ->
                Pager(
                        config = PagingConfig(pageSize = 20),
                        pagingSourceFactory = result.pagingSourceFactory,
                    )
                    .flow
            }
            .cachedIn(viewModelScope)

    fun onQueryChange(query: String) {
        _searchTerm.value = query
    }

    fun toggleFilters() {
        _showFilters.value = !_showFilters.value
    }
}
