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
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.PreviewDialog
import com.android.filesapp.clients.shared.navigation.Route.OverlayRoute.Preview
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PreviewPluginTest {

    private val selection = mock<Selection<Item>>()

    @Test
    fun slotRegistrations_containsPreviewOverlayContent() {
        val plugin = PreviewPlugin(selection)

        val registration = plugin.slotRegistrations.find { it.type == SingleSlot.OverlayContent }
        assertThat(registration).isNotNull()
        assertThat(registration?.supportedRoutes).contains(Preview::class)
    }

    @Test
    fun slotRegistrations_containsPreviewDialogContent() {
        val plugin = PreviewPlugin(selection)

        val registration = plugin.slotRegistrations.find { it.type == SingleSlot.DialogContent }
        assertThat(registration).isNotNull()
        assertThat(registration?.supportedRoutes).contains(PreviewDialog::class)
    }

    @Test
    fun slotRegistrations_containsSecondarySelectionBarAction() {
        val plugin = PreviewPlugin(selection)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.SecondarySelectionBarAction }
        assertThat(registration).isNotNull()
    }

    @Test
    fun multiSlotRegistrations_containsTopBarAction() {
        val plugin = PreviewPlugin(selection)

        val registration =
            plugin.multiSlotRegistrations.find { it.type == MultiSlot.TopBarActionItemsSlot }
        assertThat(registration).isNotNull()
    }

    @Test
    fun produceTopBarContent_showsActionWhenOpenableItemsSelected() = runTest {
        val plugin = PreviewPlugin(selection)
        val registration =
            plugin.multiSlotRegistrations.find { it.type == MultiSlot.TopBarActionItemsSlot }!!

        whenever(selection.match(Capability.OPENABLE))
            .thenReturn(flowOf(CapabilityMatch.Match(emptyList())))

        val content = registration.produceContent().first()
        assertThat(content).hasSize(1)
        assertThat(content[0].id).isEqualTo("preview_top_bar_action")
    }

    @Test
    fun produceTopBarContent_hidesActionWhenNoOpenableItemsSelected() = runTest {
        val plugin = PreviewPlugin(selection)
        val registration =
            plugin.multiSlotRegistrations.find { it.type == MultiSlot.TopBarActionItemsSlot }!!

        whenever(selection.match(Capability.OPENABLE)).thenReturn(flowOf(CapabilityMatch.NoMatch))

        val content = registration.produceContent().first()
        assertThat(content).isEmpty()
    }
}
