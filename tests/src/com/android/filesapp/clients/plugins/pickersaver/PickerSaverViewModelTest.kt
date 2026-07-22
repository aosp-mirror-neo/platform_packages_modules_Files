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

package com.android.filesapp.clients.plugins.pickersaver

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.UriResolvable
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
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
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PickerSaverViewModelTest {

    private lateinit var session: Session
    private lateinit var selection: Selection<Item>
    private lateinit var sessionResult: SessionResult
    private lateinit var viewModel: PickerSaverViewModel

    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        session = Session()
        selection = mock { on { state } doReturn selectionStateFlow }
        sessionResult = mock()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        sessionType: SessionType = SessionType.GetContent
    ): PickerSaverViewModel {
        session.initialize(RuntimeConfiguration(type = sessionType))
        return PickerSaverViewModel(session, selection, sessionResult)
    }

    @Test
    fun isPrimaryActionEnabled_getContent_noUriResolvable_isFalse() = runTest {
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(flowOf(CapabilityMatch.NoMatch))
        viewModel = createViewModel()

        // Collect to evaluate stateIn
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }
        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_getContent_uriResolvableMatch_isTrue() = runTest {
        val mockItem = mock<Item>()
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(
                flowOf(CapabilityMatch.Match(listOf(mockItem to UriResolvable { Uri.EMPTY })))
            )
        viewModel = createViewModel()

        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }
        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun onPrimaryActionClick_getContent_callsFinishWithUriResolvers() = runTest {
        viewModel = createViewModel()
        val resolvable = UriResolvable { Uri.EMPTY }
        val mockItem =
            mock<Item> {
                on { capabilities } doReturn ItemCapabilities.with(uriResolvable = resolvable)
            }
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))

        viewModel.onPrimaryActionClick()

        verify(sessionResult).finishWithUriResolvers(eq(listOf(resolvable)), eq(false))
    }

    @Test
    fun onSecondaryActionClick_callsCancel() {
        viewModel = createViewModel()
        viewModel.onSecondaryActionClick()
        verify(sessionResult).cancel()
    }
}
