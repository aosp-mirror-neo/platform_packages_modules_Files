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

package com.android.filesapp.clients.plugins.roots

import com.android.filesapp.R
import com.android.filesapp.clients.plugins.roots.ui.RootsList
import com.android.filesapp.clients.plugins.roots.ui.RootsMainContent
import com.android.filesapp.clients.shared.composables.TabButton
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.flowOf

/**
 * RootsPlugin is responsible for generating the sidebar items that represent [DocumentsProvider]
 * roots.
 *
 * This plugin provides a single [PluginContent] containing the [RootsList] composable, which
 * internally handles its own data loading and state via a [RootsViewModel].
 */
@ActivityRetainedScoped
class RootsPlugin @Inject constructor() : Plugin {

    override val id: String = "roots_plugin"

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.MainContent,
                supportedRoutes = setOf(Route.Browse::class),
                content = {
                    PluginContent(
                        id = "browse_tab_content",
                        priority = Order.FIRST,
                        content = { RootsMainContent() },
                    )
                },
            )
        )
    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.SidebarItems,
                produceContent = ::produceSidebarContent,
            ),
            MultiSlotRegistration(
                type = MultiSlot.TabGroupItems,
                supportedRoutes = setOf(Route.Home::class),
                produceContent = ::produceTabContent,
            ),
        )

    /** Provides a single PluginContent that renders the entire list of roots. */
    private fun produceSidebarContent() =
        flowOf(
            listOf(
                PluginContent(id = "roots_list", priority = Order(10), content = { RootsList() })
            )
        )

    /** Provides the tab item for the browse content. */
    private fun produceTabContent() =
        flowOf(
            listOf(
                PluginContent(
                    id = "browse_tab",
                    priority = Order.SECOND,
                    content = { TabButton(labelResId = R.string.tab_browse, route = Route.Browse) },
                )
            )
        )
}
