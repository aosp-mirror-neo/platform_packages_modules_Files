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

import com.android.filesapp.clients.plugins.preview.ui.DesktopPreviewScreen
import com.android.filesapp.clients.plugins.preview.ui.PreviewActionButton
import com.android.filesapp.clients.plugins.preview.ui.PreviewScreen
import com.android.filesapp.clients.plugins.preview.ui.PreviewTopBarActionButton
import com.android.filesapp.clients.shared.navigation.Route.OverlayRoute.Preview
import com.android.filesapp.clients.shared.plugin.AdaptiveVisibility
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.match
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * PreviewPlugin contributes the preview screen overlay/dialog and its selection bar trigger action.
 *
 * Registers the OverlayContent slot (for the layout) and the SecondarySelectionBarAction slot (for
 * the trigger button).
 */
class PreviewPlugin @Inject constructor(private val selection: Selection<Item>) : Plugin {
    override val id: String = "preview_plugin"

    override val slotRegistrations =
        listOf(
            // Register Desktop Preview Overlay Content
            SlotRegistration(
                type = SingleSlot.OverlayContent,
                supportedRoutes = setOf(Preview::class),
                visibility = AdaptiveVisibility.DesktopOnly(),
                content = {
                    PluginContent(
                        id = "desktop_preview_screen_content",
                        priority = Order.FIRST,
                        content = { DesktopPreviewScreen() },
                    )
                },
            ),
            // Register Mobile Preview Overlay Content
            SlotRegistration(
                type = SingleSlot.OverlayContent,
                supportedRoutes = setOf(Preview::class),
                visibility = AdaptiveVisibility.MobileOnly(),
                content = {
                    PluginContent(
                        id = "preview_screen_content",
                        priority = Order.FIRST,
                        content = { PreviewScreen() },
                    )
                },
            ),
            // Register the Preview Trigger Button in the Selection Bar
            SlotRegistration(
                type = SingleSlot.SecondarySelectionBarAction,
                content = {
                    val isMatch =
                        selection.state.value.match(Capability.OPENABLE) is CapabilityMatch.Match
                    if (isMatch) {
                        PluginContent(
                            id = "preview_selection_bar_action",
                            priority = Order.FIRST,
                            content = { PreviewActionButton() },
                        )
                    } else {
                        null
                    }
                },
            ),
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                visibility = AdaptiveVisibility.DesktopOnly(),
                produceContent = ::produceTopBarContent,
            )
        )

    private fun produceTopBarContent(): Flow<List<PluginContent>> =
        selection.match(Capability.OPENABLE).map { match ->
            if (match is CapabilityMatch.Match) {
                listOf(
                    PluginContent(
                        id = "preview_top_bar_action",
                        priority = Order(0),
                        content = { PreviewTopBarActionButton() },
                    )
                )
            } else {
                emptyList()
            }
        }
}
