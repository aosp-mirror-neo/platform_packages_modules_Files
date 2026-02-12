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

package com.android.filesapp.plugins.directory

import com.android.filesapp.plugins.directory.ui.DirectoryBreadcrumb
import com.android.filesapp.plugins.directory.ui.DirectoryScreen
import com.android.filesapp.plugins.directory.ui.ViewModeAction
import com.android.filesapp.shared.navigation.Route
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.MultiSlotRegistration
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shared.plugin.SlotRegistration
import javax.inject.Inject
import kotlinx.coroutines.flow.flowOf

/**
 * DirectoryPlugin loads the files and directories in [CurrentPath] and displays them in the main
 * content area of the app. It also displays a [ViewModeAction] to switch between grid/list layout.
 *
 * Directory plugin and search plugin share a lot of code to load and render [Item]s loaded from
 * [DocumentsProvider]. The shared code can be found in shared/files/.
 */
class DirectoryPlugin @Inject constructor() : Plugin {
    override val id: String = "directory_plugin"
    override val isEnabled: Boolean = true

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.MAIN_CONTENT,
                // TODO: Support an actual /directory route instead of HOME, let's just use this now
                // so that other MAIN_CONTENT registrations don't clash with this.
                supportedRoutes = setOf(Route.HOME.path),
                content = {
                    PluginContent(
                        id = "directory_content",
                        priority = Order.FIRST,
                        content = { DirectoryScreen() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.BOTTOM_BAR,
                supportedRoutes = setOf(Route.HOME.path),
                content = {
                    PluginContent(
                        id = "directory_breadcrumb",
                        priority = Order.FIRST,
                        content = { DirectoryBreadcrumb() },
                    )
                },
            ),
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TOP_BAR_ACTION_ITEMS_SLOT,
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "view_mode_action",
                                priority = Order.FIRST,
                                content = { ViewModeAction() },
                            )
                        )
                    )
                },
            )
        )
}
