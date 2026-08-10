/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.clients.shared.selection

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class SelectionTest {

    @Test
    fun selection_toggle_works() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        assertThat(selection.isSelected(item1)).isFalse()
        selection.toggle(item1)
        assertThat(selection.isSelected(item1)).isTrue()
        selection.toggle(item1)
        assertThat(selection.isSelected(item1)).isFalse()
    }

    @Test
    fun selection_toggle_active_works() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")

        selection.toggle(item1, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item1)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)

        selection.toggle(item2, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item1, item2)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)

        selection.toggle(item1, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item2)
    }

    @Test
    fun selection_toggle_single_works() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")

        selection.toggle(item1, SelectionMode.Multi)
        selection.toggle(item2, SelectionMode.Single)

        assertThat(selection.state.value.items).containsExactly(item2)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)

        val item3 = createTestFile("item3")
        selection.toggle(item3, SelectionMode.Single)
        assertThat(selection.state.value.items).containsExactly(item3)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)
    }

    @Test
    fun selection_toggle_transitionSingleToMulti_preservesSelection() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")

        // Enter single mode via single select
        selection.toggle(item1, SelectionMode.Single)
        assertThat(selection.state.value.items).containsExactly(item1)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)

        // Toggle item2 into multi mode (preserves item1)
        selection.toggle(item2, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item1, item2)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)
    }

    @Test
    fun selection_clear_works() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        selection.toggle(item1)
        selection.toggle(item2)
        assertThat(selection.state.value.items).hasSize(2)
        selection.clear()
        assertThat(selection.state.value.items).isEmpty()
    }

    @Test
    fun match_reflectsNoMatchWhenEmpty() = runTest {
        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        assertThat(matchFlow.first()).isEqualTo(CapabilityMatch.NoMatch)
    }

    @Test
    fun match_reflectsMatch() = runTest {
        val deletable = mock<Deletable>()
        val item = createTestFile("1", capabilities = ItemCapabilities.with(deletable = deletable))
        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item)

        val match = matchFlow.first { it is CapabilityMatch.Match } as CapabilityMatch.Match
        assertThat(match.items).containsExactly(item to deletable)
    }

    @Test
    fun match_reflectsNoMatchWhenOneMissing() = runTest {
        val deletable = mock<Deletable>()
        val item1 = createTestFile("1", capabilities = ItemCapabilities.with(deletable = deletable))
        val item2 = createTestFile("2", capabilities = ItemCapabilities.with(deletable = null))
        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item1)
        selection.toggle(item2)

        assertThat(matchFlow.first()).isEqualTo(CapabilityMatch.NoMatch)
    }

    @Test
    fun match_reflectsMatchWithMultipleItems() = runTest {
        val deletable1 = mock<Deletable>()
        val deletable2 = mock<Deletable>()

        val item1 =
            createTestFile("1", capabilities = ItemCapabilities.with(deletable = deletable1))
        val item2 =
            createTestFile("2", capabilities = ItemCapabilities.with(deletable = deletable2))

        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item1)
        selection.toggle(item2)

        val match = matchFlow.first { it is CapabilityMatch.Match } as CapabilityMatch.Match

        val mappedHandlers = match.items.map { it.second }

        // Assert
        assertThat(mappedHandlers).containsExactly(deletable1, deletable2)
    }

    @Test
    fun selection_update_bulkAddAndRemove() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")

        // Initial selection: item1
        selection.toggle(item1)

        // Bulk update: add item2, item3, and remove item1
        selection.update(toAdd = setOf(item2, item3), toRemove = setOf(item1))

        assertThat(selection.state.value.items).containsExactly(item2, item3)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)
    }

    @Test
    fun selection_update_capabilityCounts() = runTest {
        val deletable1 = mock<Deletable>()
        val deletable2 = mock<Deletable>()
        val deletable3 = mock<Deletable>()

        val item1 =
            createTestFile("item1", capabilities = ItemCapabilities.with(deletable = deletable1))
        val item2 =
            createTestFile("item2", capabilities = ItemCapabilities.with(deletable = deletable2))
        val item3 =
            createTestFile("item3", capabilities = ItemCapabilities.with(deletable = deletable3))

        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item1)

        // Bulk update: add item2, item3, remove item1
        selection.update(toAdd = setOf(item2, item3), toRemove = setOf(item1))

        val match = matchFlow.first { it is CapabilityMatch.Match } as CapabilityMatch.Match
        val mappedHandlers = match.items.map { it.second }

        assertThat(mappedHandlers).containsExactly(deletable2, deletable3)
    }

    @Test
    fun selection_update_singleModeWithMultipleItems_flipsToMultiMode() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")

        selection.update(toAdd = setOf(item1, item2), mode = SelectionMode.Single)

        assertThat(selection.state.value.items).containsExactly(item1, item2)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)
    }
}
