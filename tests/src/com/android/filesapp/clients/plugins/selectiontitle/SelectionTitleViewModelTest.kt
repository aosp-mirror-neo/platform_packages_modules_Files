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

package com.android.filesapp.clients.plugins.selectiontitle

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SelectionTitleViewModelTest {

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    private fun testFile(id: String) =
        File(
            id = ItemId("test", id, 0),
            displayName = "File $id",
            parent = placeholderRoot,
            mimeType = "text/plain",
            size = 1024,
            lastModifiedMs = 0L,
        )

    @Test
    fun selectionCount_reflectsNoSelection() = runTest {
        val selection = SelectionImpl<Item>()
        val viewModel = SelectionTitleViewModel(selection)

        assertThat(viewModel.selectionCount.value).isEqualTo(0)
    }

    @Test
    fun selectionCount_reflectsSingleSelection() = runTest {
        val selection = SelectionImpl<Item>()
        val viewModel = SelectionTitleViewModel(selection)

        selection.toggle(testFile("item1"))

        // We use first() to ensure the flow has emitted the update
        assertThat(viewModel.selectionCount.first { it == 1 }).isEqualTo(1)
    }

    @Test
    fun selectionCount_reflectsMultipleSelection() = runTest {
        val selection = SelectionImpl<Item>()
        val viewModel = SelectionTitleViewModel(selection)

        selection.toggle(testFile("item1"))
        selection.toggle(testFile("item2"))

        assertThat(viewModel.selectionCount.first { it == 2 }).isEqualTo(2)
    }
}
