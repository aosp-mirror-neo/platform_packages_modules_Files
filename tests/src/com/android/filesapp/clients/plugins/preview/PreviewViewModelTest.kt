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
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Unit tests for [PreviewViewModel]. */
@RunWith(AndroidJUnit4::class)
class PreviewViewModelTest {

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())

    @Before
    fun setup() {
        whenever(selection.state).thenReturn(selectionStateFlow)
    }

    private fun createViewModel() = PreviewViewModel(
        selection = selection,
        navigator = navigator
    )

    @Test
    fun previewItems_initiallyEmpty_whenSelectionIsEmpty() {
        val viewModel = createViewModel()
        assertEquals(emptyList<File>(), viewModel.previewItems)
    }

    @Test
    fun previewItems_capturesAllSelectedFilesAtInit() {
        val file1 = mock<File>()
        val file2 = mock<File>()
        selectionStateFlow.value = SelectionState(items = setOf(file1, file2))

        val viewModel = createViewModel()
        assertEquals(listOf(file1, file2), viewModel.previewItems)
    }

    @Test
    fun previewItems_remainsStable_whenSelectionChangesAfterInit() {
        val file = mock<File>()
        selectionStateFlow.value = SelectionState(items = setOf(file))
        val viewModel = createViewModel()

        // Modify selection after VM init
        selectionStateFlow.value = SelectionState(items = emptySet())

        // Verify snapshot still contains the file
        assertEquals(listOf(file), viewModel.previewItems)
    }

    @Test
    fun dismiss_navigatesUp() {
        val viewModel = createViewModel()
        viewModel.dismiss()
        verify(navigator).navigateUp()
    }
}
