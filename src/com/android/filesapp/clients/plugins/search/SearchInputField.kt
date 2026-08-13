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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R

/**
 * Visual input component of the search bar.
 *
 * This provides the text field, placeholder, and interactive icons (search, back, clear, and tune)
 * that the user directly interacts with when performing a search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchInputField(
    textFieldState: TextFieldState,
    searchBarState: SearchBarState,
    onSearch: (String) -> Unit,
    onBackClick: () -> Unit,
    onClearClick: () -> Unit,
    onToggleClick: () -> Unit,
    modifier: Modifier = Modifier,
    searchScope: SearchScope = SearchScope.Everywhere,
) {
    val expanded = searchBarState.currentValue == SearchBarValue.Expanded

    SearchBarDefaults.InputField(
        textFieldState = textFieldState,
        searchBarState = searchBarState,
        onSearch = onSearch,
        textStyle = MaterialTheme.typography.bodyLarge,
        modifier = modifier,
        placeholder = { Text(searchScope.placeholderText()) },
        leadingIcon = {
            if (expanded) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.search_back),
                    )
                }
            } else {
                Icon(
                    Icons.Default.Search,
                    contentDescription = stringResource(R.string.search_icon),
                )
            }
        },
        trailingIcon = {
            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (textFieldState.text.isNotEmpty()) {
                        IconButton(onClick = onClearClick) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear_search_query),
                            )
                        }
                    }
                    IconButton(onClick = onToggleClick) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = stringResource(R.string.filter_results),
                        )
                    }
                }
            }
        },
    )
}
