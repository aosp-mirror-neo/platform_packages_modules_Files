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

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.obtainViewModel

/** Visual input component of the search bar on desktop devices. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopSearchBox(viewModel: SearchViewModel = obtainViewModel()) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val searchScope by viewModel.searchScope.collectAsStateWithLifecycle()

    var isTextFieldFocused by remember { mutableStateOf(false) }

    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

    val searchBoxWidth by
        animateDpAsState(
            targetValue = if (isTextFieldFocused) 480.dp else 320.dp,
            label = "SearchBoxWidthAnimation",
        )

    Box(
        modifier = Modifier.width(searchBoxWidth).padding(end = MaterialTheme.spacing.extraSmall4)
    ) {
        SearchSurface(
            shape = SearchBarDefaults.inputFieldShape,
            modifier = Modifier.fillMaxWidth().height(MaterialTheme.sizes.medium6),
        ) {
            SearchBarDefaults.InputField(
                textFieldState = viewModel.textFieldState,
                searchBarState = searchBarState,
                onSearch = {
                    viewModel.onSearch()
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        isTextFieldFocused = focusState.hasFocus
                    },
                placeholder = {
                    Text(
                        text = searchScope.placeholderText(),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = stringResource(R.string.search_icon),
                    )
                },
                trailingIcon = {
                    if (viewModel.textFieldState.text.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.textFieldState.clearText() },
                            modifier = Modifier.testTag("cancel_button"),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear_search_query),
                            )
                        }
                    }
                },
            )
        }
    }
}
