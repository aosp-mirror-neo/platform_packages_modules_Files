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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SearchBoxTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun searchBox_click_navigatesToSearchRoute() {
        val navigator = mock<Navigator>()
        val mockSearchViewModel = mock<SearchViewModel>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                HomeSearchBox(viewModel = mockSearchViewModel)
            }
        }

        // Click the Search Box dummy field
        composeTestRule.onNodeWithStringResId(R.string.search_files_everywhere).performClick()

        composeTestRule.waitForIdle()

        // Verify navigator.navigate was called with Route.Search
        verify(navigator).navigate(eq(Route.Search), any())
    }

    @Test
    fun directorySearchActionButton_click_navigatesToSearchRoute() {
        val navigator = mock<Navigator>()
        val mockSearchViewModel = mock<SearchViewModel>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                DirectorySearchActionButton(viewModel = mockSearchViewModel)
            }
        }

        // Click the Search action button
        composeTestRule.onNodeWithContentDescriptionResId(R.string.search_icon).performClick()

        composeTestRule.waitForIdle()

        // Verify navigator.navigate was called with Route.Search
        verify(navigator).navigate(eq(Route.Search), any())
    }
}
