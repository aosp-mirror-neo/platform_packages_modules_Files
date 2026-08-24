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
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.ViewMode
import com.android.filesapp.shared.capability.ItemCapabilities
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
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DirectoryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val session = Session()
    private val itemLauncher = mock<ItemLauncher>()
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

    private fun createViewModel() =
        DirectoryViewModel(navigator, localServiceConnector, session, itemLauncher)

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

    @Test
    fun onActivate_directory_navigatesToDirectory() = runTest {
        val viewModel = createViewModel()
        val dir =
            Directory(
                id = ItemId(DataSourceName("source"), "folder_id", 0),
                displayName = "Folder",
                lastModifiedMs = 123456L,
            )

        viewModel.onActivate(dir)

        verify(navigator).navigate(eq(Route.Directory(dir.id)), any())
    }

    @Test
    fun onActivate_file_whenManagerSession_opensFile() = runTest {
        session.initialize(RuntimeConfiguration(type = SessionType.Manager))
        val viewModel = createViewModel()
        val file =
            File(
                id = ItemId(DataSourceName("source"), "file_id", 0),
                displayName = "photo.jpg",
                lastModifiedMs = 123456L,
                mimeType = MimeType.File.Type("image", "jpeg"),
                size = 1024L,
                capabilities = ItemCapabilities.NONE,
            )

        viewModel.onActivate(file)

        verify(itemLauncher).open(file)
    }

    @Test
    fun onActivate_file_whenPickerSession_doesNotOpenFile() = runTest {
        session.initialize(RuntimeConfiguration(type = SessionType.OpenDocument))
        val viewModel = createViewModel()
        val file =
            File(
                id = ItemId(DataSourceName("source"), "file_id", 0),
                displayName = "photo.jpg",
                lastModifiedMs = 123456L,
                mimeType = MimeType.File.Type("image", "jpeg"),
                size = 1024L,
                capabilities = ItemCapabilities.NONE,
            )

        viewModel.onActivate(file)

        verify(itemLauncher, never()).open(file)
    }
}
