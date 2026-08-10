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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.flowWhileOnRoute
import com.android.filesapp.clients.shared.navigation.onLeavePrimaryRoute
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/**
 * Represents a search operation.
 *
 * @param term The string content to search for.
 * @param immediate If true, bypasses the standard debounce delay to immediately trigger a search in
 *   situations where instant feedback is implied (e.g. hitting Enter).
 */
private data class SearchQuery(val term: String, val immediate: Boolean = false)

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
    private val localServiceConnector: LocalServiceForActiveUserConnector,
    private val navigator: Navigator,
) : ViewModel() {
    /** Hoisted state to retain search text across different layout/form-factor composables. */
    val textFieldState = TextFieldState()

    /** Holds the latest search query to coordinate debounced typing and instant searches. */
    private val _searchTerm = MutableStateFlow(SearchQuery(""))

    private val _showFilters = MutableStateFlow(false)
    val showFilters: StateFlow<Boolean> = _showFilters.asStateFlow()

    /** Debounced query flow to drive search results. Bypasses delay on explicit search. */
    private val searchTermFlow: StateFlow<SearchQuery> =
        _searchTerm
            .transformLatest { query ->
                if (query.term.isNotEmpty() && !query.immediate) {
                    delay(300.milliseconds)
                }
                emit(query)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SearchQuery(""))

    init {
        // Sync TextFieldState text changes to the internal _searchTerm Flow
        viewModelScope.launch {
            snapshotFlow { textFieldState.text.toString() }
                .collectLatest { text -> _searchTerm.value = SearchQuery(text, immediate = false) }
        }

        // Navigate to Search route when query becomes non-empty
        viewModelScope.launch {
            searchTermFlow.collect { query ->
                if (query.term.isNotEmpty()) {
                    if (navigator.activeRoute.value !is Route.Search) {
                        navigator.navigate(Route.Search)
                    }
                }
            }
        }

        // Clear search query (via TextFieldState) when navigating away from Search route
        navigator.onLeavePrimaryRoute(Route.Search::class, scope = viewModelScope) {
            textFieldState.clearText()
        }
    }

    val searchResults: Flow<PagingData<Item>> =
        navigator
            .flowWhileOnRoute(Route.Search) {
                combine(searchTermFlow, localServiceConnector.service, ::Pair).flatMapLatest {
                    (query, service) ->
                    val term = query.term
                    if (term.isEmpty() || service == null) {
                        // TODO(b/530870729): We should handle the situation where query is null or
                        // service is not connected by appropriately showing some UI to indicate
                        // this.
                        flowOf(PagingData.empty())
                    } else {
                        flow {
                            // Clear stale results and show a loading spinner while waiting for the
                            // query to execute.
                            emit(PagingData.empty())

                            val queryResult =
                                service.query(Query.Search(term), PagingConfig(pageSize = 20))
                            emitAll(queryResult.pagingData)
                        }
                    }
                }
            }
            .cachedIn(viewModelScope)

    /** Triggers an immediate search using the current text in [textFieldState]. */
    fun onSearch() {
        val query = textFieldState.text.toString()
        _searchTerm.value = SearchQuery(query, immediate = true)
    }

    fun toggleFilters() {
        _showFilters.value = !_showFilters.value
    }
}
