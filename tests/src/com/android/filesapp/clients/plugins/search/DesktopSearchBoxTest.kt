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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.shared.capability.Searchable
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class DesktopSearchBoxTest {

    @get:Rule val composeTestRule = createComposeRule()

    private fun withDesktopSearchBox(
        searchScope: SearchScope = SearchScope.Everywhere,
        block: DesktopSearchBoxTestContext.() -> Unit,
    ) {
        val navigator = mock<Navigator>()
        val keyboardController = mock<SoftwareKeyboardController>()
        val textFieldState = TextFieldState()
        val mockSearchViewModel = mock<SearchViewModel>()
        whenever(mockSearchViewModel.textFieldState).thenReturn(textFieldState)
        whenever(mockSearchViewModel.searchScope).thenReturn(MutableStateFlow(searchScope))

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalNavigator provides navigator,
                LocalSoftwareKeyboardController provides keyboardController,
            ) {
                DesktopSearchBox(viewModel = mockSearchViewModel)
            }
        }

        DesktopSearchBoxTestContext(
                navigator,
                keyboardController,
                mockSearchViewModel,
                textFieldState,
            )
            .block()
    }

    inner class DesktopSearchBoxTestContext(
        val navigator: Navigator,
        val keyboardController: SoftwareKeyboardController,
        val searchViewModel: SearchViewModel,
        val textFieldState: TextFieldState,
    )

    @Test
    fun renders() = withDesktopSearchBox {
        composeTestRule.onNodeWithStringResId(R.string.search_files_everywhere).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.search_icon).assertIsDisplayed()
    }

    @Test
    fun renders_scopedSearch_displaysDirectoryName() {
        withDesktopSearchBox(
            searchScope = SearchScope.CurrentDirectory("Downloads", mock<Searchable>())
        ) {
            composeTestRule
                .onNodeWithStringResId(R.string.search_in_directory, "Downloads")
                .assertIsDisplayed()
        }
    }

    @Test
    fun submitsSearch_navigates() = withDesktopSearchBox {
        // Click to focus and type text
        val searchInput = composeTestRule.onNodeWithStringResId(R.string.search_files_everywhere)
        searchInput.performClick()
        searchInput.performTextInput("movies")

        // Submit search using imeAction
        composeTestRule.onNodeWithText("movies").performImeAction()
        composeTestRule.waitForIdle()

        // Should collapse keyboard and call parameterless onSearch()
        verify(searchViewModel).onSearch()
        verify(keyboardController).hide()
        assertEquals("movies", textFieldState.text.toString())
    }

    @Test
    fun typingText_showsCancelButton() = withDesktopSearchBox {
        val searchInput = composeTestRule.onNodeWithStringResId(R.string.search_files_everywhere)
        searchInput.performClick()
        composeTestRule.onNodeWithTag("cancel_button").assertDoesNotExist()

        searchInput.performTextInput("movies")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cancel_button").assertIsDisplayed()
    }
}
