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
import com.android.filesapp.clients.shared.files.ViewMode
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.SortDirection
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DirectoryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun items_areLoaded() = runTest {
        val viewModel = DirectoryViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        val uiState = viewModel.uiState.value

        assertThat(uiState.items).hasSize(6)
        assertThat(uiState.items.map { it.displayName })
            .containsExactly(
                "Documents",
                "Pictures",
                "Music",
                "vacation.jpg",
                "report.pdf",
                "song.mp3",
            )
    }

    @Test
    fun updateSort_togglesDirection() = runTest {
        val viewModel = DirectoryViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is ASCENDING
        assertThat(viewModel.uiState.value.sortDirection).isEqualTo(SortDirection.ASCENDING)

        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.sortDirection).isEqualTo(SortDirection.DESCENDING)

        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.sortDirection).isEqualTo(SortDirection.ASCENDING)
    }

    @Test
    fun updateSort_changesColumn() = runTest {
        val viewModel = DirectoryViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is NAME
        assertThat(viewModel.uiState.value.sortColumn).isEqualTo(Column.NAME)

        viewModel.updateSort(Column.SIZE)
        assertThat(viewModel.uiState.value.sortColumn).isEqualTo(Column.SIZE)
        // Changing column resets to ASCENDING
        assertThat(viewModel.uiState.value.sortDirection).isEqualTo(SortDirection.ASCENDING)
    }

    @Test
    fun updateViewMode_switchesMode() = runTest {
        val viewModel = DirectoryViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Initial state is List
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.List)

        viewModel.updateViewMode(ViewMode.Grid)
        assertThat(viewModel.uiState.value.viewMode).isEqualTo(ViewMode.Grid)
    }
}
