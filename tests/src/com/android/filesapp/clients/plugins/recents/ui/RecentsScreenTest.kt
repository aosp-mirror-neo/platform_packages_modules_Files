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

package com.android.filesapp.clients.plugins.recents.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.plugins.recents.RecentsUiState
import com.android.filesapp.clients.plugins.recents.RecentsViewModel
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Unit tests for [RecentsScreen]. */
@RunWith(AndroidJUnit4::class)
class RecentsScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun recentsScreen_empty_rendersEmptyState() {
        val mockViewModel = mock<RecentsViewModel>()
        val emptyPagingDataFlow =
            Pager(
                    config = PagingConfig(pageSize = 20),
                    pagingSourceFactory = emptyList<Item>().asPagingSourceFactory(),
                )
                .flow
        whenever(mockViewModel.uiState)
            .thenReturn(RecentsUiState(itemsState = ItemsState(emptyPagingDataFlow)))

        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) {
                CompositionLocalProvider(
                    LocalRuntimeConfiguration provides RuntimeConfiguration()
                ) {
                    RecentsScreen(viewModel = mockViewModel)
                }
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.no_items).assertExists()
    }
}
