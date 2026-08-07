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

package com.android.filesapp.clients.plugins.directory

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.ViewMode
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DirectoryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val primaryRoute = MutableStateFlow<Route?>(null)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(navigator.primaryRoute).doReturn(primaryRoute)
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(null))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = DirectoryViewModel(navigator, localServiceConnector)

    @Test
    fun updateSort_togglesDirection() = runTest {
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is ASCENDING
        assertThat(viewModel.uiState.value.sortState.direction).isEqualTo(SortDirection.ASCENDING)

        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.sortState.direction).isEqualTo(SortDirection.DESCENDING)

        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.sortState.direction).isEqualTo(SortDirection.ASCENDING)
    }

    @Test
    fun updateSort_changesColumn() = runTest {
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is NAME
        assertThat(viewModel.uiState.value.sortState.dimension).isEqualTo(Column.NAME)

        viewModel.updateSort(Column.SIZE)
        assertThat(viewModel.uiState.value.sortState.dimension).isEqualTo(Column.SIZE)
        // Changing column resets to ASCENDING
        assertThat(viewModel.uiState.value.sortState.direction).isEqualTo(SortDirection.ASCENDING)
    }

    @Test
    fun updateViewMode_switchesMode() = runTest {
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is List
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.List)

        viewModel.updateViewMode(ViewMode.Grid)
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.Grid)
    }
}
