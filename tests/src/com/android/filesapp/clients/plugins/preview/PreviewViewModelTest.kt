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

package com.android.filesapp.clients.plugins.preview

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.shared.Item
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PreviewViewModelTest {

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val testDispatcher = UnconfinedTestDispatcher()

    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(selection.state).thenReturn(selectionStateFlow)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun previewedItem_initiallyNull_whenSelectionIsEmpty() = runTest {
        val viewModel = PreviewViewModel(selection, navigator)
        assertNull(viewModel.previewedItem.value)
    }

    @Test
    fun previewedItem_updates_whenSelectionChanges() = runTest {
        val item = mock<Item>()
        val viewModel = PreviewViewModel(selection, navigator)

        // Start collecting in the background to activate the StateFlow (WhileSubscribed)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.previewedItem.collect {}
        }

        // Simulate item selected
        selectionStateFlow.value = SelectionState(items = setOf(item))
        assertEquals(item, viewModel.previewedItem.value)

        // Simulate selection cleared
        selectionStateFlow.value = SelectionState(items = emptySet())
        assertNull(viewModel.previewedItem.value)
    }

    @Test
    fun previewedItem_takesFirstItem_whenMultipleItemsSelected() = runTest {
        val item1 = mock<Item>()
        val item2 = mock<Item>()
        val viewModel = PreviewViewModel(selection, navigator)

        // Start collecting in the background to activate the StateFlow (WhileSubscribed)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.previewedItem.collect {}
        }

        selectionStateFlow.value = SelectionState(items = setOf(item1, item2))
        assertEquals(item1, viewModel.previewedItem.value)
    }

    @Test
    fun dismiss_navigatesUp() = runTest {
        val viewModel = PreviewViewModel(selection, navigator)
        viewModel.dismiss()
        verify(navigator).navigateUp()
    }
}
