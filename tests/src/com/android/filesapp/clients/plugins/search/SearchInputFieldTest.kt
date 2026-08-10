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

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.shared.capability.Searchable
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class SearchInputFieldTest {

    @get:Rule val composeTestRule = createComposeRule()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun backButton_callsOnBackClick_whenExpanded() {
        var backClicked = false
        composeTestRule.setContent {
            val textFieldState = rememberTextFieldState()
            val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

            SearchInputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = {},
                onBackClick = { backClicked = true },
                onClearClick = {},
                onToggleClick = {},
            )
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.search_back).performClick()
        assertThat(backClicked).isTrue()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun clearButton_callsOnClearClick_whenTextIsNotEmpty() {
        var clearClicked = false
        composeTestRule.setContent {
            val textFieldState = rememberTextFieldState(initialText = "test")
            val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

            SearchInputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = {},
                onBackClick = {},
                onClearClick = { clearClicked = true },
                onToggleClick = {},
            )
        }

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.clear_search_query)
            .performClick()
        assertThat(clearClicked).isTrue()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun placeholder_rendersDirectoryName_whenScopedSearch() {
        composeTestRule.setContent {
            val textFieldState = rememberTextFieldState()
            val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)

            SearchInputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = {},
                onBackClick = {},
                onClearClick = {},
                onToggleClick = {},
                searchScope = SearchScope.CurrentDirectory("Documents", mock<Searchable>()),
            )
        }

        composeTestRule
            .onNodeWithStringResId(R.string.search_in_directory, "Documents")
            .assertIsDisplayed()
    }
}
