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

package com.android.filesapp.clients.plugins.directory

import com.android.filesapp.clients.plugins.directory.ui.DirectoryBackIcon
import com.android.filesapp.clients.plugins.directory.ui.DirectoryBreadcrumb
import com.android.filesapp.clients.plugins.directory.ui.DirectoryScreen
import com.android.filesapp.clients.plugins.directory.ui.DirectoryTitle
import com.android.filesapp.clients.plugins.directory.ui.ViewModeActionButton
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.AdaptiveVisibility
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * DirectoryPlugin loads the files and directories in [CurrentPath] and displays them in the main
 * content area of the app.
 *
 * Directory plugin and search plugin share a lot of code to load and render [Item]s loaded from
 * [DocumentsProvider]. The shared code can be found in shared/files/.
 */
class DirectoryPlugin @Inject constructor() : Plugin {
    override val id: String = "directory_plugin"

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.MainContent,
                supportedRoutes = setOf(Route.Directory::class),
                content = {
                    PluginContent(
                        id = "directory_screen",
                        priority = Order.FIRST,
                        content = { DirectoryScreen() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.BottomBar,
                supportedRoutes = setOf(Route.Directory::class),
                content = {
                    PluginContent(
                        id = "directory_breadcrumb",
                        priority = Order.FIRST,
                        content = { DirectoryBreadcrumb() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.PrimaryTopBarSlot,
                supportedRoutes = setOf(Route.Directory::class),
                content = {
                    PluginContent(
                        id = "directory_title",
                        priority = Order.FIRST,
                        content = { DirectoryTitle() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.TopBarNavigationIconSlot,
                supportedRoutes = setOf(Route.Directory::class),
                content = {
                    PluginContent(
                        id = "directory_navigation_icon",
                        priority = Order.FIRST,
                        content = { DirectoryBackIcon() },
                    )
                },
            ),
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                supportedRoutes = setOf(Route.Directory::class),
                visibility = AdaptiveVisibility.DesktopOnly(),
                produceContent = ::produceTopBarContent,
            )
        )

    private fun produceTopBarContent(): Flow<List<PluginContent>> =
        flowOf(
            listOf(
                PluginContent(
                    id = "directory_view_mode",
                    // TODO(b/530849546): enhance order of Slot content.
                    priority = Order(10),
                    content = { ViewModeActionButton() },
                )
            )
        )
}
