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
import com.android.filesapp.shared.Capability
import com.android.filesapp.shared.CapabilityMatch
import com.android.filesapp.shared.Deletable
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemCapabilities
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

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
    fun selection_toggle_transitionSingleToMulti_onSameItem_remains_selected() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")

        // Enter single mode via a single click.
        selection.toggle(item1, SelectionMode.Single)
        assertThat(selection.state.value.items).containsExactly(item1)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)

        // Mimic a long press on the same item to start multi selection. The item should remain
        // selected and the mode should change to multi.
        selection.toggle(item1, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item1)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Multi)
    }

    @Test
    fun selection_toggle_transitionSingleToMulti_onDifferentItem_resetsSelection() = runTest {
        val selection = SelectionImpl<Item>()
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")

        // Enter single mode via a single click.
        selection.toggle(item1, SelectionMode.Single)
        assertThat(selection.state.value.items).containsExactly(item1)
        assertThat(selection.state.value.selectionMode).isEqualTo(SelectionMode.Single)

        // Mimic a long press on another item's thumbnail to start multi selection. The single
        // selection should be replaced by the new multi selection.
        selection.toggle(item2, SelectionMode.Multi)
        assertThat(selection.state.value.items).containsExactly(item2)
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
        val deletable = Deletable {}
        val item = createTestFile("1", capabilities = ItemCapabilities(deletable = deletable))
        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item)

        val match = matchFlow.first { it is CapabilityMatch.Match } as CapabilityMatch.Match
        assertThat(match.items).containsExactly(item to deletable)
    }

    @Test
    fun match_reflectsNoMatchWhenOneMissing() = runTest {
        val deletable = Deletable {}
        val item1 = createTestFile("1", capabilities = ItemCapabilities(deletable = deletable))
        val item2 = createTestFile("2", capabilities = ItemCapabilities(deletable = null))
        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item1)
        selection.toggle(item2)

        assertThat(matchFlow.first()).isEqualTo(CapabilityMatch.NoMatch)
    }

    @Test
    fun match_reflectsMatchWithMultipleHandlers_andInvokesThem() = runTest {
        val handler1 = mock<Deletable>()
        val handler2 = mock<Deletable>()

        val item1 = createTestFile("1", capabilities = ItemCapabilities(deletable = handler1))
        val item2 = createTestFile("2", capabilities = ItemCapabilities(deletable = handler1))
        val item3 = createTestFile("3", capabilities = ItemCapabilities(deletable = handler1))
        val item4 = createTestFile("4", capabilities = ItemCapabilities(deletable = handler2))
        val item5 = createTestFile("5", capabilities = ItemCapabilities(deletable = handler2))

        val selection = SelectionImpl<Item>()
        val matchFlow = selection.match(Capability.DELETABLE)

        selection.toggle(item1)
        selection.toggle(item2)
        selection.toggle(item3)
        selection.toggle(item4)
        selection.toggle(item5)

        val match = matchFlow.first { it is CapabilityMatch.Match } as CapabilityMatch.Match

        // Group and execute
        match.items.groupBy({ it.second }, { it.first }).forEach { (handler, items) ->
            handler.delete(items)
        }

        // Assert
        verify(handler1).delete(listOf(item1, item2, item3))
        verify(handler2).delete(listOf(item4, item5))
    }
}
