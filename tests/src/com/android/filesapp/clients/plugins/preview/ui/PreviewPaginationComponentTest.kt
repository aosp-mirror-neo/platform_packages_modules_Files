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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented unit tests for [PreviewPaginationComponent].
 *
 * Verifies component auto-hiding behavior, click callback triggers, disabled boundary states, and
 * custom parameter overrides.
 */
@RunWith(AndroidJUnit4::class)
class PreviewPaginationComponentTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun singleItem_hidesLayout() {
        composeTestRule.setContent {
            PreviewPaginationComponent(pageCount = 1, pageIndex = 0, onPageSelected = {})
        }

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.previous_page)
            .assertDoesNotExist()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertDoesNotExist()
    }

    @Test
    fun emptyItems_hidesLayout() {
        composeTestRule.setContent {
            PreviewPaginationComponent(pageCount = 0, pageIndex = 0, onPageSelected = {})
        }

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.previous_page)
            .assertDoesNotExist()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertDoesNotExist()
    }

    @Test
    fun multipleItems_displaysNavigationButtons() {
        composeTestRule.setContent {
            PreviewPaginationComponent(pageCount = 5, pageIndex = 2, onPageSelected = {})
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.previous_page).assertExists()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertExists()
    }

    @Test
    fun previousButton_clickTriggersCallback() {
        var selectedPage: Int? = null
        composeTestRule.setContent {
            PreviewPaginationComponent(
                pageCount = 5,
                pageIndex = 2,
                onPageSelected = { selectedPage = it },
            )
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.previous_page).performClick()

        assertThat(selectedPage).isEqualTo(1)
    }

    @Test
    fun nextButton_clickTriggersCallback() {
        var selectedPage: Int? = null
        composeTestRule.setContent {
            PreviewPaginationComponent(
                pageCount = 5,
                pageIndex = 2,
                onPageSelected = { selectedPage = it },
            )
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).performClick()

        assertThat(selectedPage).isEqualTo(3)
    }

    @Test
    fun previousButton_disabledOnFirstPage() {
        composeTestRule.setContent {
            PreviewPaginationComponent(pageCount = 5, pageIndex = 0, onPageSelected = {})
        }

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.previous_page)
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertIsEnabled()
    }

    @Test
    fun nextButton_disabledOnLastPage() {
        composeTestRule.setContent {
            PreviewPaginationComponent(pageCount = 5, pageIndex = 4, onPageSelected = {})
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.previous_page).assertIsEnabled()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertIsNotEnabled()
    }

    @Test
    fun customEnabledFlags_areRespected() {
        composeTestRule.setContent {
            PreviewPaginationComponent(
                pageCount = 5,
                pageIndex = 2,
                onPageSelected = {},
                isPreviousEnabled = false,
                isNextEnabled = false,
            )
        }

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.previous_page)
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertIsNotEnabled()
    }
}
