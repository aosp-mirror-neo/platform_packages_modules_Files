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

package com.android.filesapp.clients.plugins.search

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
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
import kotlinx.coroutines.flow.flowOf

/** SearchPlugin provides the search box functionality and dedicated search route. */
class SearchPlugin @Inject constructor() : Plugin {
    override val id: String = "search_plugin"

    override val slotRegistrations =
        listOf(
            // The collapsed entry button for non-search routes (like Home)
            SlotRegistration(
                type = SingleSlot.PrimaryTopBarSlot,
                supportedRoutes = setOf(Route.Home::class),
                visibility = AdaptiveVisibility.MobileOnly(),
                content = {
                    PluginContent(
                        id = "search_box_collapsed",
                        priority = Order.FIRST,
                        content = { HomeSearchBox() },
                    )
                },
            ),
            // The expanded active input field for the Search route on mobile
            SlotRegistration(
                type = SingleSlot.PrimaryTopBarSlot,
                supportedRoutes = setOf(Route.Search::class),
                visibility = AdaptiveVisibility.MobileOnly(),
                content = {
                    PluginContent(
                        id = "search_box_active",
                        priority = Order.FIRST,
                        content = { ActiveSearchBox() },
                    )
                },
            ),
            // The title for the Search route on desktop
            SlotRegistration(
                type = SingleSlot.PrimaryTopBarSlot,
                supportedRoutes = setOf(Route.Search::class),
                visibility = AdaptiveVisibility.DesktopOnly(),
                content = {
                    PluginContent(
                        id = "search_title",
                        priority = Order.FIRST,
                        content = { SearchTitle() },
                    )
                },
            ),
            // The back navigation icon for the Search route on desktop
            SlotRegistration(
                type = SingleSlot.TopBarNavigationIconSlot,
                supportedRoutes = setOf(Route.Search::class),
                visibility = AdaptiveVisibility.DesktopOnly(),
                content = {
                    PluginContent(
                        id = "search_navigation_icon",
                        priority = Order.FIRST,
                        content = { SearchBackIcon() },
                    )
                },
            ),
            // The search results main content area for the Search route
            SlotRegistration(
                type = SingleSlot.MainContent,
                supportedRoutes = setOf(Route.Search::class),
                visibility = AdaptiveVisibility.Always(),
                content = {
                    PluginContent(
                        id = "search_screen",
                        priority = Order.FIRST,
                        content = { SearchResults() },
                    )
                },
            ),
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                visibility =
                    AdaptiveVisibility.DesktopOnly(
                        widthSizeClasses = setOf(WindowWidthSizeClass.Expanded)
                    ),
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "desktop_search_box",
                                priority = Order.FIRST,
                                content = { DesktopSearchBox() },
                            )
                        )
                    )
                },
            ),
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                supportedRoutes = setOf(Route.Directory::class),
                visibility = AdaptiveVisibility.MobileOnly(),
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "directory_search_action_button",
                                priority = Order.FIRST,
                                content = { DirectorySearchActionButton() },
                            )
                        )
                    )
                },
            ),
        )
}
