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

package com.android.filesapp.plugins.homepage

import com.android.filesapp.plugins.homepage.ui.HomepageScreen
import com.android.filesapp.plugins.homepage.ui.HomepageSidebarItem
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

/** HomepagePlugin provides the default home screen content and a sidebar item. */
class HomepagePlugin @Inject constructor() : Plugin {
    override val id: String = "homepage_plugin"
    override val isEnabled: Boolean = true

    /**
     * Shows the homepage content in the main content area ONLY when the home route has been
     * navigated to.
     */
    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.MAIN_CONTENT,
                supportedRoutes = setOf(Route.HOME.path),
                content = {
                    PluginContent(
                        id = "homepage_content",
                        priority = Order.FIRST,
                        content = { HomepageScreen() },
                    )
                },
            )
        )

    /** Surfaces a sidebar item that (when clicked) navigates to home route. */
    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.SIDEBAR_ITEMS,
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "homepage_sidebar_item",
                                priority = Order.FIRST,
                                content = { HomepageSidebarItem() },
                            )
                        )
                    )
                },
            )
        )
}
