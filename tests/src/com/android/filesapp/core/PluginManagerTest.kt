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

package com.android.filesapp.core

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.navigation.LocalNavController
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.MultiSlotRegistration
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shared.plugin.SlotRegistration
import com.android.filesapp.tests.FilesAppTestModule
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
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

        val pluginManager = PluginManager(setOf(testPlugin))

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT, maxItems = Int.MAX_VALUE)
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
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

        val pluginManager = PluginManager(setOf(pluginFirst, pluginSecond))

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT, maxItems = 1)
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            supportedRoutes = setOf("route_a"),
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
                            type = MultiSlot.SIDEBAR_ITEMS,
                            supportedRoutes = setOf("route_b"),
                            produceContent = { flowOf(emptyList()) },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginA, pluginB))

        assertThat(pluginManager.routes).containsExactly("route_a", "route_b")
    }

    @Test
    fun contentForSlot_filtersByRoute() {
        val pluginHomeOnly =
            object : Plugin {
                override val id = "home_only"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            supportedRoutes = setOf("home"),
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            supportedRoutes = setOf("home", "other"),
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

        val pluginManager = PluginManager(setOf(pluginHomeOnly, pluginUniversal))

        lateinit var navController: NavController

        composeTestRule.setContent {
            navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            // Setup a slot that takes only advertises a single item.
            CompositionLocalProvider(LocalNavController provides navController) {
                pluginManager.contentForSlot(
                    SingleSlot.PRIMARY_TOP_BAR_SLOT,
                    maxItems = 1,
                    currentRoute = currentRoute,
                )

                NavHost(
                    navController = navController as NavHostController,
                    startDestination = "home",
                ) {
                    pluginManager.routes.forEach { route ->
                        composable(route = route) { /* No explicit route content */ }
                    }
                }
            }
        }

        // When the route is "home" the universal content and the home content both are registered
        // for the same route, however, home content is higher priority so it should win.
        composeTestRule.onNodeWithText("Home Content").assertExists()
        composeTestRule.onNodeWithText("Universal Content").assertDoesNotExist()

        composeTestRule.runOnUiThread { navController.navigate("other") }

        // Now we're on the "other" route, the home content is not registered to show, therefore the
        // universal content should win here.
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
                            type = MultiSlot.SIDEBAR_ITEMS,
                            supportedRoutes = setOf("home"),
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
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            supportedRoutes = setOf("home", "other"),
                            content = { null },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginHomeOnly))

        lateinit var navController: NavController
        var items: List<PluginContent> = emptyList()

        // On "home" route
        composeTestRule.setContent {
            navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            CompositionLocalProvider(LocalNavController provides navController) {
                items =
                    pluginManager.generateContentForSlot(
                        MultiSlot.SIDEBAR_ITEMS,
                        maxItems = Int.MAX_VALUE,
                        currentRoute = currentRoute,
                    )

                NavHost(
                    navController = navController as NavHostController,
                    startDestination = "home",
                ) {
                    pluginManager.routes.forEach { route ->
                        composable(route = route) { /* No explicit content */ }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(items).hasSize(1)

        // Navigate to "other" route
        composeTestRule.runOnUiThread { navController.navigate("other") }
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
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            supportedRoutes = setOf("home", "settings"),
                            content = { stableContent },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(stablePlugin))
        lateinit var navController: NavController

        composeTestRule.setContent {
            navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()

            pluginManager.contentForSlot(
                SingleSlot.PRIMARY_TOP_BAR_SLOT,
                1,
                navBackStackEntry?.destination?.route,
            )

            NavHost(navController, startDestination = "home") {
                composable("home") {}
                composable("settings") {}
            }
        }

        // Initial composition.
        composeTestRule.waitForIdle()
        val initialCount = compositionCount

        // Navigate to a new route where the same plugin is still the winner, this should not cause
        // the content to recompose as the original plugin is still visible. NOTE: recomposition is
        // not blocked here, it's just an optimization to avoid things like the sidebar from
        // recomposing when the route changes iff there's no reason (e.g. intra route navigation)
        composeTestRule.runOnUiThread { navController.navigate("settings") }
        composeTestRule.waitForIdle()

        // Assert that the content block did not need to re-run (stable).
        assertThat(compositionCount).isEqualTo(initialCount)
    }
}
