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

package com.android.filesapp.clients.plugins.recents

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.plugins.recents.data.RecentsDataSource
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortDirection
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
class RecentsViewModelTest {

    private val mockDataSource = mock<RecentsDataSource>()
    private val testDispatcher = UnconfinedTestDispatcher()

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    private fun testFile(id: String, displayName: String, lastModifiedMs: Long) =
        File(
            id = ItemId("test", id, 0),
            displayName = displayName,
            parent = placeholderRoot,
            lastModifiedMs = lastModifiedMs,
            mimeType = "text/plain",
            size = 100,
        )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_isModifiedDescending() = runTest {
        doReturn(MutableStateFlow<List<File>>(emptyList())).whenever(mockDataSource).items
        val viewModel = RecentsViewModel(mockDataSource)

        backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }
        val uiState = viewModel.uiState.value

        assertThat(uiState.sortColumn).isEqualTo(Column.MODIFIED)
        assertThat(uiState.sortDirection).isEqualTo(SortDirection.DESCENDING)
    }

    @Test
    fun items_areSortedInMemory() = runTest {
        val fileA = testFile("idA", "A", 1000)
        val fileB = testFile("idB", "B", 2000)
        val itemsFlow = MutableStateFlow(listOf(fileB, fileA))

        doReturn(itemsFlow).whenever(mockDataSource).items
        val viewModel = RecentsViewModel(mockDataSource)

        backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        // Default sort is MODIFIED DESCENDING, so fileB (2000) comes before fileA (1000)
        assertThat(viewModel.uiState.value.items).containsExactly(fileB, fileA).inOrder()

        // Change to NAME ASCENDING
        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.items).containsExactly(fileA, fileB).inOrder()

        // Toggle to NAME DESCENDING
        viewModel.updateSort(Column.NAME)
        assertThat(viewModel.uiState.value.items).containsExactly(fileB, fileA).inOrder()
    }
}
