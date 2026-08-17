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
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Unit tests for [PreviewViewModel]. */
@RunWith(AndroidJUnit4::class)
class PreviewViewModelTest {

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())
    private val activeRouteFlow = MutableStateFlow<Route?>(null)

    @Before
    fun setup() {
        whenever(selection.state).thenReturn(selectionStateFlow)
        whenever(navigator.activeRoute).thenReturn(activeRouteFlow)
    }

    private fun createViewModel() = PreviewViewModel(selection = selection, navigator = navigator)

    @Test
    fun previewItems_initiallyEmpty_whenNotOnPreviewRoute() = runTest {
        val viewModel = createViewModel()
        assertThat(viewModel.previewItems.value).isEmpty()
    }

    @Test
    fun previewItems_capturesSnapshot_whenRouteActivates() = runTest {
        val file1 = mock<File>()

        selectionStateFlow.value = SelectionState(items = setOf(file1))

        val viewModel = createViewModel()
        activeRouteFlow.value = Route.OverlayRoute.Preview

        // Wait for the onEnterActiveRoute to collect
        val items = viewModel.previewItems.first { it.isNotEmpty() }
        assertThat(items).containsExactly(file1)
    }

    @Test
    fun onEnterRoute_filtersOutNonFileItems() = runTest {
        val fileItem = mock<File>()
        val folderItem = mock<Item>() // Non-file item

        selectionStateFlow.value = SelectionState(items = setOf(fileItem, folderItem))

        val viewModel = createViewModel()
        activeRouteFlow.value = Route.OverlayRoute.Preview

        viewModel.activeSelection.first { it.isNotEmpty() }

        // Verify both previewItems and activeSelection only contain the file
        assertThat(viewModel.previewItems.value).containsExactly(fileItem)
        assertThat(viewModel.activeSelection.value).containsExactly(fileItem)
    }

    @Test
    fun toggleSelection_updatesLocalSelection_doesNotModifyGlobalDirectly() = runTest {
        val file1 = mock<File>()
        selectionStateFlow.value = SelectionState(items = setOf(file1))

        val viewModel = createViewModel()
        activeRouteFlow.value = Route.OverlayRoute.Preview

        viewModel.activeSelection.first { it.isNotEmpty() } // wait for init

        // Toggle file1 off
        viewModel.toggleSelection(file1)

        assertThat(viewModel.activeSelection.value).isEmpty()

        // Global selection untouched
        verify(selection, never()).update(any(), any(), any())
    }

    @Test
    fun dismiss_flushesDiffToGlobalSelection() = runTest {
        val file1 = mock<File>()
        val file2 = mock<File>()

        selectionStateFlow.value = SelectionState(items = setOf(file1))
        val viewModel = createViewModel()

        // Enter
        activeRouteFlow.value = Route.OverlayRoute.Preview
        viewModel.activeSelection.first { it.isNotEmpty() } // wait for init

        // Toggle
        viewModel.toggleSelection(file1) // deselect file1
        viewModel.toggleSelection(file2) // select file2

        // Dismiss
        viewModel.dismiss()

        verify(selection).update(toAdd = setOf(file2), toRemove = setOf(file1))
        verify(navigator).navigateUp()
    }
}
