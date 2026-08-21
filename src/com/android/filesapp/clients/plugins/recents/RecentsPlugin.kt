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

package com.android.filesapp.clients.plugins.recents

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.recents.ui.RecentsScreen
import com.android.filesapp.clients.shared.composables.AppBarTitle
import com.android.filesapp.clients.shared.composables.SidebarItem
import com.android.filesapp.clients.shared.composables.TabButton
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import javax.inject.Inject
import kotlinx.coroutines.flow.flowOf

/**
 * RecentsPlugin provides access to the most recently accessed files and displays them in the main
 * content area.
 */
class RecentsPlugin @Inject constructor() : Plugin {
    override val id: String = "recents_plugin"

    /**
     * Shows the recents file list in the main content area ONLY when the recents route has been
     * navigated to.
     */
    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.MainContent,
                supportedRoutes = setOf(Route.Recents::class, Route.Suggested::class),
                content = {
                    PluginContent(
                        id = "recents_content",
                        priority = Order.FIRST,
                        content = { RecentsScreen() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.PrimaryTopBarSlot,
                supportedRoutes = setOf(Route.Recents::class),
                content = {
                    PluginContent(
                        id = "recents_title",
                        priority = Order.FIRST,
                        content = { AppBarTitle(R.string.recents_root) },
                    )
                },
            ),
        )

    /** Surfaces a sidebar item that (when clicked) navigates to recents route. */
    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.SidebarItems,
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "recents_sidebar_item",
                                priority = Order.FIRST,
                                content = {
                                    SidebarItem(
                                        labelStringResId = R.string.recents_root,
                                        icon = Icons.Default.History,
                                        route = Route.Recents,
                                    )
                                },
                            )
                        )
                    )
                },
            ),
            MultiSlotRegistration(
                type = MultiSlot.TabGroupItems,
                supportedRoutes = setOf(Route.Home::class),
                produceContent = ::produceTabContent,
            ),
        )

    /** Provides the tab item for the Suggested content. */
    private fun produceTabContent() =
        flowOf(
            listOf(
                PluginContent(
                    id = "suggested_tab",
                    priority = Order.FIRST,
                    content = {
                        TabButton(labelResId = R.string.tab_suggested, route = Route.Suggested)
                    },
                )
            )
        )
}
