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

package com.android.filesapp.clients.plugins.delete

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.Deletable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DeleteViewModelTest {

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val localService = mock<LocalServiceForActiveUser>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(localServiceConnector.service).thenReturn(MutableStateFlow(localService))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun executeDelete_callsHandlerAndClearsSelection() = runTest {
        val item1 = mock<Item>()
        val item2 = mock<Item>()
        val handler = mock<Deletable>()
        val match = CapabilityMatch.Match(listOf(item1 to handler, item2 to handler))

        whenever(selection.match(Capability.DELETABLE)).thenReturn(flowOf(match))

        val viewModel = DeleteViewModel(selection, navigator, localServiceConnector)
        viewModel.executeDelete()

        verify(localService).enqueueDelete(listOf(handler, handler))
        verify(selection).clear()
        verify(navigator).navigateUp()
    }

    @Test
    fun executeDelete_groupsItemsByHandler() = runTest {
        val item1 = mock<Item>()
        val item2 = mock<Item>()
        val handler1 = mock<Deletable>()
        val handler2 = mock<Deletable>()
        val match = CapabilityMatch.Match(listOf(item1 to handler1, item2 to handler2))

        whenever(selection.match(Capability.DELETABLE)).thenReturn(flowOf(match))

        val viewModel = DeleteViewModel(selection, navigator, localServiceConnector)
        viewModel.executeDelete()

        verify(localService).enqueueDelete(listOf(handler1, handler2))
        verify(selection).clear()
        verify(navigator).navigateUp()
    }

    @Test
    fun executeDelete_noMatch_onlyNavigatesUp() = runTest {
        whenever(selection.match(Capability.DELETABLE)).thenReturn(flowOf(CapabilityMatch.NoMatch))

        val viewModel = DeleteViewModel(selection, navigator, localServiceConnector)
        viewModel.executeDelete()

        verify(navigator).navigateUp()
    }
}
