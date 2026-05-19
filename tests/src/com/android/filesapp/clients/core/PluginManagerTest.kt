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

package com.android.filesapp.clients.core

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.tests.FilesAppTestModule
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class PluginManagerTest {

    @Module @InstallIn(SingletonComponent::class) class TestModule : FilesAppTestModule()

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val testSession = Session()

    private fun Plugin.toSpec(isEnabled: (RuntimeConfiguration) -> Boolean = { true }): PluginSpec =
        PluginSpec(id = this.id, isEnabled = isEnabled, lazyPlugin = Lazy { this })

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun contentForSlot_showsCorrectContent() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            content = {
                                PluginContent(
                                    id = "test_content",
                                    priority = Order.FIRST,
                                    content = { Text("Hello Plugin!") },
                                )
                            },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(testPlugin.toSpec()), testSession)

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PrimaryTopBarSlot, maxItems = Int.MAX_VALUE)
        }

        composeTestRule.onNodeWithText("Hello Plugin!").assertExists()
    }

    @Test
    fun contentForSlot_respectsPriorityOrder() {
        val pluginFirst =
            object : Plugin {
                override val id = "plugin_first"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            content = {
                                PluginContent(
                                    id = "content_first",
                                    priority = Order.FIRST,
                                    content = { Text("First Priority") },
                                )
                            },
                        )
                    )
            }
        val pluginSecond =
            object : Plugin {
                override val id = "plugin_second"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            content = {
                                PluginContent(
                                    id = "content_second",
                                    priority = Order.SECOND,
                                    content = { Text("Second Priority") },
                                )
                            },
                        )
                    )
            }

        val pluginManager =
            PluginManager(setOf(pluginFirst.toSpec(), pluginSecond.toSpec()), testSession)

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PrimaryTopBarSlot, maxItems = 1)
        }

        composeTestRule.onNodeWithText("First Priority").assertExists()
        composeTestRule.onNodeWithText("Second Priority").assertDoesNotExist()
    }

    @Test
    fun routes_collectsAllRoutesFromSlots() {
        val pluginA =
            object : Plugin {
                override val id = "plugin_a"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.Home::class),
                            content = { null },
                        )
                    )
            }
        val pluginB =
            object : Plugin {
                override val id = "plugin_b"
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SidebarItems,
                            supportedRoutes = setOf(Route.Directory::class),
                            produceContent = { flowOf(emptyList()) },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginA.toSpec(), pluginB.toSpec()), testSession)

        assertThat(pluginManager.routes).containsExactly(Route.Home::class, Route.Directory::class)
    }

    @Test
    fun contentForSlot_filtersByRoute() {
        val pluginHomeOnly =
            object : Plugin {
                override val id = "home_only"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.Home::class),
                            content = {
                                PluginContent(
                                    id = "home_content",
                                    priority = Order.FIRST,
                                    content = { Text("Home Content") },
                                )
                            },
                        )
                    )
            }
        val pluginUniversal =
            object : Plugin {
                override val id = "universal"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.Home::class, Route.Directory::class),
                            content = {
                                PluginContent(
                                    id = "universal_content",
                                    priority = Order.SECOND,
                                    content = { Text("Universal Content") },
                                )
                            },
                        )
                    )
            }

        val pluginManager =
            PluginManager(setOf(pluginHomeOnly.toSpec(), pluginUniversal.toSpec()), testSession)

        var primaryRoute: Route? by mutableStateOf(Route.Home)

        composeTestRule.setContent {
            pluginManager.contentForSlot(
                SingleSlot.PrimaryTopBarSlot,
                maxItems = 1,
                primaryRoute = primaryRoute,
            )
        }

        // When the route is "home" the universal content and the home content both are registered
        // for the same route, however, home content is higher priority so it should win.
        composeTestRule.onNodeWithText("Home Content").assertExists()
        composeTestRule.onNodeWithText("Universal Content").assertDoesNotExist()

        composeTestRule.runOnUiThread { primaryRoute = Route.Directory("auth", "root", 0) }

        // Now we're on the "directory" route, the home content is not registered to show, therefore
        // the universal content should win here.
        composeTestRule.onNodeWithText("Home Content").assertDoesNotExist()
        composeTestRule.onNodeWithText("Universal Content").assertExists()
    }

    @Test
    fun generateContentForSlot_filtersByRoute() {
        val pluginHomeOnly =
            object : Plugin {
                override val id = "home_only"
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SidebarItems,
                            supportedRoutes = setOf(Route.Home::class),
                            produceContent = {
                                flowOf(
                                    listOf(
                                        PluginContent(
                                            id = "home_item",
                                            priority = Order.FIRST,
                                            content = { Text("Home Item") },
                                        )
                                    )
                                )
                            },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginHomeOnly.toSpec()), testSession)

        var primaryRoute: Route? by mutableStateOf(Route.Home)
        var items: List<PluginContent> = emptyList()

        // On "home" route
        composeTestRule.setContent {
            items =
                pluginManager.generateContentForSlot(
                    MultiSlot.SidebarItems,
                    maxItems = Int.MAX_VALUE,
                    primaryRoute = primaryRoute,
                )
        }
        composeTestRule.waitForIdle()
        assertThat(items).hasSize(1)

        // Navigate to "other" route
        composeTestRule.runOnUiThread { primaryRoute = Route.Recents }
        composeTestRule.waitForIdle()
        assertThat(items).isEmpty()
    }

    @Test
    fun testContentForSlot_isStable_whenRouteChangesToSameResult() {
        var compositionCount = 0
        val stableContent =
            PluginContent(
                id = "content",
                priority = Order.FIRST,
                content = {
                    compositionCount++
                    Text("Stable Content")
                },
            )

        val stablePlugin =
            object : Plugin {
                override val id = "stable_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.Home::class, Route.Recents::class),
                            content = { stableContent },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(stablePlugin.toSpec()), testSession)
        var primaryRoute: Route? by mutableStateOf(Route.Home)

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PrimaryTopBarSlot, 1, primaryRoute)
        }

        // Initial composition.
        composeTestRule.waitForIdle()
        val initialCount = compositionCount

        // Navigate to a new route where the same plugin is still the winner, this should not cause
        // the content to recompose as the original plugin is still visible. NOTE: recomposition is
        // not blocked here, it's just an optimization to avoid things like the sidebar from
        // recomposing when the route changes iff there's no reason (e.g. intra route navigation)
        composeTestRule.runOnUiThread { primaryRoute = Route.Recents }
        composeTestRule.waitForIdle()

        // Assert that the content block did not need to re-run (stable).
        assertThat(compositionCount).isEqualTo(initialCount)
    }

    @Test
    fun enabledPlugins_filtersByPluginSpecIsEnabled() {
        val enabledPlugin =
            object : Plugin {
                override val id = "enabled"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.Home::class),
                            content = { null },
                        )
                    )
            }
        val disabledPlugin =
            object : Plugin {
                override val id = "disabled"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.SecondaryTopBarSlot,
                            supportedRoutes = setOf(Route.Recents::class),
                            content = { null },
                        )
                    )
            }

        val specEnabled = enabledPlugin.toSpec(isEnabled = { true })
        val specDisabled = disabledPlugin.toSpec(isEnabled = { false })

        val pluginManager = PluginManager(setOf(specEnabled, specDisabled), testSession)

        assertThat(pluginManager.routes).containsExactly(Route.Home::class)
    }
}
