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

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SearchFilterChipsTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun searchFilterChips_rendersCorrectly() {
        composeTestRule.setContent {
            SearchFilterChips(onLocationClick = {}, onTypeClick = {}, onModifiedClick = {})
        }

        composeTestRule.onNodeWithStringResId(R.string.search_filter_location).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.search_filter_type).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.search_filter_modified).assertExists()
    }

    @Test
    fun searchFilterChips_callbacksInvoked_whenClicked() {
        val onLocationClick = mock<() -> Unit>()
        val onTypeClick = mock<() -> Unit>()
        val onModifiedClick = mock<() -> Unit>()

        composeTestRule.setContent {
            SearchFilterChips(
                onLocationClick = onLocationClick,
                onTypeClick = onTypeClick,
                onModifiedClick = onModifiedClick,
            )
        }

        composeTestRule.onNodeWithStringResId(R.string.search_filter_location).performClick()
        verify(onLocationClick).invoke()

        composeTestRule.onNodeWithStringResId(R.string.search_filter_type).performClick()
        verify(onTypeClick).invoke()

        composeTestRule.onNodeWithStringResId(R.string.search_filter_modified).performClick()
        verify(onModifiedClick).invoke()
    }
}
