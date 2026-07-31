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

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)
class ActiveSearchBoxTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    private fun setContent(
        mockNavigator: Navigator = mock(),
        mockSearchViewModel: SearchViewModel = mock(),
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides mockNavigator) {
                ActiveSearchBox(viewModel = mockSearchViewModel)
            }
        }
    }

    @Test
    fun backButton_navigatesUp() {
        val mockNavigator = mock<Navigator>()
        setContent(mockNavigator = mockNavigator)

        composeTestRule.waitForIdle()

        // Click the back button
        composeTestRule.onNodeWithContentDescriptionResId(R.string.search_back).performClick()

        // Verify navigator popped the backstack
        verify(mockNavigator).navigateUp()
    }

    @Test
    fun clearButton_clearsInputText() {
        val mockNavigator = mock<Navigator>()
        val mockSearchViewModel = mock<SearchViewModel>()
        setContent(mockNavigator = mockNavigator, mockSearchViewModel = mockSearchViewModel)

        // The setup calls onQueryTextChange("") so to avoid TooManyInvocations let's clear the
        // invocations before performing our assertions.
        clearInvocations(mockSearchViewModel)

        // Type something
        composeTestRule
            .onNodeWithStringResId(R.string.search_files_everywhere)
            .performTextInput("test query")

        composeTestRule.waitForIdle()

        // Assert clear icon appears
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.clear_search_query)
            .assertExists()

        // Click clear
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.clear_search_query)
            .performClick()

        composeTestRule.waitForIdle()

        // Clear icon should disappear because text is empty
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.clear_search_query)
            .assertDoesNotExist()

        verify(mockSearchViewModel).onQueryTextChange("")
    }
}
