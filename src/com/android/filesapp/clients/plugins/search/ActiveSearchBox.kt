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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.ui.obtainViewModel

/** The active, expanded search input field displayed in the TopAppBar when on Route.Search. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveSearchBox(viewModel: SearchViewModel = obtainViewModel()) {
    val navigator = LocalNavigator.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val searchScope by viewModel.searchScope.collectAsStateWithLifecycle()

    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

    // Request focus on launch
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // Search results are decoupled and shown in the [SingleSlot.MainContent] slot instead of having
    // a full-screen search overlay take over the screen.
    SearchSurface(
        shape = SearchBarDefaults.inputFieldShape,
        modifier = Modifier.fillMaxWidth().height(MaterialTheme.sizes.medium6),
    ) {
        SearchInputField(
            textFieldState = viewModel.textFieldState,
            searchBarState = searchBarState,
            modifier = Modifier.focusRequester(focusRequester),
            onSearch = {
                keyboardController?.hide()
                viewModel.onSearch()
            },
            onBackClick = {
                keyboardController?.hide()
                navigator.navigateUp()
            },
            onClearClick = { viewModel.textFieldState.clearText() },
            onToggleClick = viewModel::toggleFilters,
            searchScope = searchScope,
        )
    }
}
