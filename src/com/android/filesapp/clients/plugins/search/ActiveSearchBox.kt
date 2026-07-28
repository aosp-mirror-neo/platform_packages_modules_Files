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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.ui.obtainViewModel
import kotlinx.coroutines.flow.collectLatest

/** The active, expanded search input field displayed in the TopAppBar when on Route.Search. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveSearchBox(viewModel: SearchViewModel = obtainViewModel()) {
    val navigator = LocalNavigator.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    // We maintain state here. We force it to be expanded visually.
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

    // Sync input changes to ViewModel
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { query -> viewModel.onQueryTextChange(query) }
    }

    // Request focus on launch
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // Use fullScreenShape to match the style of a full-screen search box, however, instead of
    // allowing the full screen to take over the entire screen the search results will be shown in
    // the [SingleSlot.MainContent] slot.
    SearchSurface(shape = SearchBarDefaults.fullScreenShape, modifier = Modifier.fillMaxWidth()) {
        SearchInputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            modifier = Modifier.focusRequester(focusRequester),
            onSearch = { query ->
                keyboardController?.hide()
                viewModel.onSearch(query)
            },
            onBackClick = {
                keyboardController?.hide()
                navigator.navigateUp()
            },
            onClearClick = { textFieldState.clearText() },
            onToggleClick = viewModel::toggleFilters,
        )
    }
}
