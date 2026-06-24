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

package com.android.filesapp.clients.core.shell

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestFile
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FilesScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testSession = Session()
    private val selection = SelectionImpl<Item>()
    private val navigatorScope = CoroutineScope(Dispatchers.Main)
    private val navigator = Navigator(navigatorScope)

    @After
    fun teardown() {
        navigatorScope.cancel()
    }

    @Test
    fun floatingSelectionBar_rendersSlots_onMobile() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(Route.Home::class),
                            content = { null },
                        ),
                        SlotRegistration(
                            type = SingleSlot.PrimarySelectionBarAction,
                            content = {
                                PluginContent(
                                    id = "test_primary",
                                    priority = Order.FIRST,
                                    content = { Text("Primary Action Content") },
                                )
                            },
                        ),
                        SlotRegistration(
                            type = SingleSlot.SecondarySelectionBarAction,
                            content = {
                                PluginContent(
                                    id = "test_secondary",
                                    priority = Order.FIRST,
                                    content = { Text("Secondary Action Content") },
                                )
                            },
                        ),
                    )
            }

        val pluginManager =
            PluginManager(
                setOf(
                    PluginSpec(
                        id = testPlugin.id,
                        isEnabled = { true },
                        lazyPlugin = Lazy { testPlugin },
                    )
                ),
                testSession,
            )

        val testFile = createTestFile(id = "1", displayName = "test.txt")
        selection.toggle(testFile)

        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) {
                CompositionLocalProvider(
                    LocalSelection provides selection,
                    LocalSlotRenderer provides pluginManager,
                    LocalRuntimeConfiguration provides testSession.state,
                ) {
                    FilesScreen(pluginManager = pluginManager, navigator = navigator)
                }
            }
        }

        composeTestRule.onNodeWithText("Primary Action Content").assertExists()
        composeTestRule.onNodeWithText("Secondary Action Content").assertExists()
    }

    @Test
    fun overlayRoute_rendersOverlayContent() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(Route.Home::class),
                            content = {
                                PluginContent(
                                    id = "home",
                                    priority = Order.FIRST,
                                    content = { Text("Home Content") },
                                )
                            },
                        ),
                        SlotRegistration(
                            type = SingleSlot.OverlayContent,
                            supportedRoutes = setOf(Route.OverlayRoute.TestOverlayRoute::class),
                            content = {
                                PluginContent(
                                    id = "test_overlay",
                                    priority = Order.FIRST,
                                    content = { Text("Overlay Content") },
                                )
                            },
                        ),
                    )
            }

        val pluginManager =
            PluginManager(
                setOf(
                    PluginSpec(
                        id = testPlugin.id,
                        isEnabled = { true },
                        lazyPlugin = Lazy { testPlugin },
                    )
                ),
                testSession,
            )

        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) {
                CompositionLocalProvider(
                    LocalSelection provides selection,
                    LocalSlotRenderer provides pluginManager,
                    LocalRuntimeConfiguration provides testSession.state,
                ) {
                    FilesScreen(pluginManager = pluginManager, navigator = navigator)
                }
            }
        }

        // Initially shows Home Content
        composeTestRule.onNodeWithText("Home Content").assertExists()

        // Navigate to Overlay
        composeTestRule.runOnUiThread { navigator.navigate(Route.OverlayRoute.TestOverlayRoute) }

        // Wait for the overlay to appear (dialogs might take a moment to be composed)
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithText("Overlay Content").fetchSemanticsNodes().isNotEmpty()
        }

        // Shows Overlay Content
        composeTestRule.onNodeWithText("Overlay Content").assertExists()
    }
}
