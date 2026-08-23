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
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.isManager
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.flowWhileOnRoute
import com.android.filesapp.clients.shared.navigation.onLeavePrimaryRoute
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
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
 * Capture user input, debounce rapid search terms, resolve search scopes based on item
 * capabilities, and execute backend queries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel
@Inject
constructor(
    private val localServiceConnector: LocalServiceForActiveUserConnector,
    private val navigator: Navigator,
    private val session: Session,
    private val itemLauncher: ItemLauncher,
) : ViewModel() {
    /** Hoisted state to retain search text across different layout/form-factor composables. */
    val textFieldState = TextFieldState()

    /** Holds the latest search query to coordinate debounced typing and instant searches. */
    private val _searchTerm = MutableStateFlow(SearchQuery(""))

    private val _showFilters = MutableStateFlow(false)

    /** The visibility state of the search filter chips. */
    val showFilters: StateFlow<Boolean> = _showFilters.asStateFlow()

    private val _selectedScopeOverride = MutableStateFlow<SearchScope?>(null)

    /** Tracks the latest directory route before or during search. */
    private val directoryRoute: StateFlow<Route.Directory?> =
        navigator.primaryRoute
            .scan<Route?, Route.Directory?>(null) { lastDir, route ->
                when (route) {
                    is Route.Directory -> route
                    is Route.Search -> lastDir
                    else -> null
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Resolves the current directory item to check its capabilities and metadata. */
    private val currentDirectoryItem: StateFlow<Item?> =
        combine(localServiceConnector.service, directoryRoute, ::Pair)
            .flatMapLatest { (service, route) ->
                if (service == null || route == null) return@flatMapLatest flowOf(null)

                service.resolve(ResolveTarget.ItemId(route.itemId)).map {
                    (it as? LoadingResponse.Success)?.data
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** List of available search scopes based on the active directory and provider capabilities. */
    val availableScopes: StateFlow<List<SearchScope>> =
        currentDirectoryItem
            .map { item ->
                val dirScope =
                    item?.capabilities?.searchable?.let {
                        SearchScope.CurrentDirectory(item.displayName, it)
                    }
                listOfNotNull(dirScope, SearchScope.Everywhere)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = listOf(SearchScope.Everywhere),
            )

    /** Active search scope used to drive the placeholder text and query execution. */
    val searchScope: StateFlow<SearchScope> =
        combine(availableScopes, _selectedScopeOverride) { scopes, override ->
                override?.takeIf { it in scopes } ?: scopes.first()
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = SearchScope.Everywhere,
            )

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
        // Sync TextFieldState text changes to the internal _searchTerm Flow.
        viewModelScope.launch {
            snapshotFlow { textFieldState.text.toString() }
                .collectLatest { text -> _searchTerm.value = SearchQuery(text, immediate = false) }
        }

        // Navigate to Search route when query becomes non-empty.
        viewModelScope.launch {
            searchTermFlow.collect { query ->
                if (query.term.isNotEmpty()) {
                    if (navigator.activeRoute.value !is Route.Search) {
                        navigator.navigate(Route.Search)
                    }
                }
            }
        }

        // Clear search query and scope override when navigating away from Search route.
        navigator.onLeavePrimaryRoute(Route.Search::class, scope = viewModelScope) {
            textFieldState.clearText()
            _selectedScopeOverride.value = null
        }
    }

    /** Paginated stream of search results based on the active query and search scope. */
    val searchResults: Flow<PagingData<Item>> =
        navigator
            .flowWhileOnRoute(Route.Search) {
                combine(searchTermFlow, localServiceConnector.service, searchScope, ::Triple)
                    .flatMapLatest { (query, service, scope) ->
                        val term = query.term
                        if (term.isEmpty() || service == null) {
                            // TODO(b/530870729): Show UI indicating empty query or disconnected
                            // service.
                            flowOf(PagingData.empty())
                        } else {
                            flow {
                                // Clear stale results while loading.
                                emit(PagingData.empty())

                                val pagingConfig = PagingConfig(pageSize = 20)
                                val queryResult =
                                    when (scope) {
                                        is SearchScope.CurrentDirectory -> {
                                            scope.searchable.search(term, pagingConfig)
                                        }
                                        is SearchScope.Everywhere -> {
                                            service.query(Query.Search(term), pagingConfig)
                                        }
                                    }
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

    /** Selects a specific search scope target. */
    fun selectScope(scope: SearchScope) {
        _selectedScopeOverride.value = scope
    }

    /** Toggles the visibility of search filter options. */
    fun toggleFilters() {
        _showFilters.value = !_showFilters.value
    }

    /**
     * Handles activation of search result items (e.g. navigating to a directory or opening a file).
     */
    fun onActivate(item: Item) {
        if (item is Directory) {
            navigator.navigate(Route.Directory(item.id))
        } else if (item is File && session.state.isManager) {
            viewModelScope.launch { itemLauncher.open(item) }
        }
    }
}
