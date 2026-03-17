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

package com.android.filesapp.clients.plugins.directory.ui

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.files.ViewMode
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ViewModeActionTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    // Bind a viewModel that we create here. In the future we will pass a fake DataSource to the
    // constructor.
    @BindValue val viewModel = DirectoryViewModel()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun togglesViewMode() = runTest {
        val switchToGridView =
            composeTestRule.activity.getString(com.android.filesapp.R.string.switch_to_grid_view)
        val switchToListView =
            composeTestRule.activity.getString(com.android.filesapp.R.string.switch_to_list_view)

        composeTestRule.setContent { ViewModeAction(viewModel = viewModel) }

        // Initially viewMode is list, so content description should be "Switch to Grid View".
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.List)
        composeTestRule.onNodeWithContentDescription(switchToGridView).assertExists()

        composeTestRule.onNodeWithContentDescription(switchToGridView).performClick()

        // After click, viewMode is grid, so content description should be "Switch to List View".
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.Grid)
        composeTestRule.onNodeWithContentDescription(switchToListView).assertExists()

        composeTestRule.onNodeWithContentDescription(switchToListView).performClick()

        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.List)
        composeTestRule.onNodeWithContentDescription(switchToGridView).assertExists()
    }
}
