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

package com.android.filesapp.clients.plugins.roots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.RootCategory
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.tests.helpers.createTestRoot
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
class RootsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val localService = mock<LocalServiceForActiveUser>()
    private val session = Session()
    private val rootsFlow = MutableStateFlow<LoadingResponse<List<Root>>>(LoadingResponse.Loading())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(localService))
        whenever(localService.observeRoots()).doReturn(rootsFlow)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = RootsViewModel(localServiceConnector, mock(), session)

    @Test
    fun roots_initiallyLoading() = runTest {
        val viewModel = createViewModel()

        assertThat(viewModel.roots.value).isInstanceOf(LoadingResponse.Loading::class.java)
    }

    @Test
    fun roots_updatesWhenServiceEmits() = runTest {
        val viewModel = createViewModel()
        backgroundScope.launch(testDispatcher) { viewModel.roots.collect {} }

        val testRoots = listOf(createTestRoot(displayName = "Test Root"))
        rootsFlow.value = LoadingResponse.Success(testRoots)

        assertThat(viewModel.roots.value).isInstanceOf(LoadingResponse.Success::class.java)
        assertThat((viewModel.roots.value as LoadingResponse.Success).data).isEqualTo(testRoots)
    }

    @Test
    fun roots_filtersNonLocalWhenLocalOnly() = runTest {
        session.initialize(RuntimeConfiguration(localOnly = true))
        val viewModel = createViewModel()
        backgroundScope.launch(testDispatcher) { viewModel.roots.collect {} }

        val nonLocalRoot = createTestRoot(id = "1", displayName = "Non-local", isLocalOnly = false)
        val localRoot = createTestRoot(id = "2", displayName = "Local", isLocalOnly = true)
        rootsFlow.value = LoadingResponse.Success(listOf(nonLocalRoot, localRoot))

        assertThat(viewModel.roots.value).isInstanceOf(LoadingResponse.Success::class.java)
        assertThat((viewModel.roots.value as LoadingResponse.Success).data)
            .containsExactly(localRoot)
    }

    @Test
    fun roots_filtersAndOrdersEmittedRoots() = runTest {
        session.initialize(RuntimeConfiguration(localOnly = true))
        val viewModel = createViewModel()
        backgroundScope.launch(testDispatcher) { viewModel.roots.collect {} }

        val otherRoot =
            createTestRoot(
                id = "1",
                displayName = "Other",
                isLocalOnly = false,
                category = RootCategory.Other,
            )
        val hiddenRoot =
            createTestRoot(
                id = "2",
                displayName = "Hidden",
                isLocalOnly = true,
                category = RootCategory.Hidden,
            )
        val downloadsRoot =
            createTestRoot(
                id = "3",
                displayName = "Downloads",
                isLocalOnly = true,
                category = RootCategory.Downloads,
            )
        val localRoot =
            createTestRoot(
                id = "4",
                displayName = "Local",
                isLocalOnly = true,
                category = RootCategory.Local,
            )
        rootsFlow.value =
            LoadingResponse.Success(listOf(otherRoot, hiddenRoot, downloadsRoot, localRoot))

        assertThat(viewModel.roots.value).isInstanceOf(LoadingResponse.Success::class.java)
        assertThat((viewModel.roots.value as LoadingResponse.Success).data)
            .containsExactly(downloadsRoot, localRoot)
            .inOrder()
    }

    @Test
    fun roots_loadingWhenServiceIsNull() = runTest {
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(null))
        val viewModel = createViewModel()
        backgroundScope.launch(testDispatcher) { viewModel.roots.collect {} }

        assertThat(viewModel.roots.value).isInstanceOf(LoadingResponse.Loading::class.java)
    }
}
