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
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.Route.RouteCycleA
import com.android.filesapp.clients.shared.navigation.Route.RouteCycleB
import com.android.filesapp.clients.shared.plugin.AdaptiveVisibility
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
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

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    private fun setPluginContentOnDesktopScreen(block: @Composable () -> Unit) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAdaptiveProperties provides
                    AdaptiveProperties(
                        windowSizeClass =
                            WindowSizeClass.calculateFromSize(DpSize(1200.dp, 800.dp)),
                        isDesktop = true,
                    )
            ) {
                block()
            }
        }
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

        setPluginContentOnDesktopScreen {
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

        setPluginContentOnDesktopScreen {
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

        setPluginContentOnDesktopScreen {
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

        composeTestRule.runOnUiThread {
            primaryRoute = Route.Directory(ItemId(DataSourceName("auth"), "root", 0))
        }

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
        setPluginContentOnDesktopScreen {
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

        setPluginContentOnDesktopScreen {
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
    fun standaloneRoutes_excludesDialogs() {
        val standalone = Route.Recents::class
        val dialog = Route.DialogRoute.Delete::class

        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(standalone),
                            content = { null },
                        ),
                        SlotRegistration(
                            type = SingleSlot.DialogContent,
                            supportedRoutes = setOf(dialog),
                            content = { null },
                        ),
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        assertThat(pluginManager.standaloneRoutes).containsExactly(standalone)
        assertThat(pluginManager.dialogRoutes).containsExactly(dialog)
        assertThat(pluginManager.routes).containsExactly(standalone, dialog)
    }

    @Test
    fun routeGraph_categorizesOverlayRoutes() {
        val standalone = Route.Recents::class
        val overlay = Route.OverlayRoute.TestOverlayRoute::class

        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(standalone),
                            content = { null },
                        ),
                        SlotRegistration(
                            type = SingleSlot.OverlayContent,
                            supportedRoutes = setOf(overlay),
                            content = { null },
                        ),
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        assertThat(pluginManager.standaloneRoutes).containsExactly(standalone)
        assertThat(pluginManager.overlayRoutes).containsExactly(overlay)
        assertThat(pluginManager.dialogRoutes).isEmpty()
        assertThat(pluginManager.routes).containsExactly(standalone, overlay)
    }

    @Test
    fun routeGraph_collectsFromBothSingleAndMultiSlots() {
        val standaloneSingle = Route.Home::class
        val standaloneMulti = Route.Directory::class
        val dialogSingle = Route.DialogRoute.Delete::class
        val dialogMulti = Route.DialogRoute.ProfileUnavailable::class

        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(standaloneSingle),
                            content = { null },
                        ),
                        SlotRegistration(
                            type = SingleSlot.DialogContent,
                            supportedRoutes = setOf(dialogSingle),
                            content = { null },
                        ),
                    )
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SidebarItems,
                            supportedRoutes = setOf(standaloneMulti),
                            produceContent = { flowOf(emptyList()) },
                        ),
                        MultiSlotRegistration(
                            type = MultiSlot.TopBarActionItemsSlot,
                            supportedRoutes = setOf(dialogMulti),
                            produceContent = { flowOf(emptyList()) },
                        ),
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        assertThat(pluginManager.standaloneRoutes)
            .containsExactly(standaloneSingle, standaloneMulti)
        assertThat(pluginManager.dialogRoutes).containsExactly(dialogSingle, dialogMulti)
        assertThat(pluginManager.routes)
            .containsExactly(standaloneSingle, standaloneMulti, dialogSingle, dialogMulti)
    }

    @Test
    fun routeGraph_handlesEmptyRegistrations() {
        val plugin =
            object : Plugin {
                override val id = "empty"
            }
        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        assertThat(pluginManager.standaloneRoutes).isEmpty()
        assertThat(pluginManager.dialogRoutes).isEmpty()
        assertThat(pluginManager.routes).isEmpty()
    }

    @Test
    fun routeGraph_deduplicatesRoutes() {
        val route = Route.Home::class
        val pluginA =
            object : Plugin {
                override val id = "a"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(route),
                            content = { null },
                        )
                    )
            }
        val pluginB =
            object : Plugin {
                override val id = "b"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(route),
                            content = { null },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginA.toSpec(), pluginB.toSpec()), testSession)

        assertThat(pluginManager.standaloneRoutes).containsExactly(route)
        assertThat(pluginManager.routes).containsExactly(route)
    }

    @Test
    fun routeGraph_isConsistentAcrossProperties() {
        val home = Route.Home::class
        val recents = Route.Recents::class
        val delete = Route.DialogRoute.Delete::class

        val plugin1 =
            object : Plugin {
                override val id = "p1"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(home),
                            content = { null },
                        )
                    )
            }
        val plugin2 =
            object : Plugin {
                override val id = "p2"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.DialogContent,
                            supportedRoutes = setOf(delete),
                            content = { null },
                        )
                    )
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SidebarItems,
                            supportedRoutes = setOf(recents),
                            produceContent = { flowOf(emptyList()) },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(plugin1.toSpec(), plugin2.toSpec()), testSession)

        // All discovered routes
        assertThat(pluginManager.routes).containsExactly(home, recents, delete)

        // Standalone routes (not dialogs)
        assertThat(pluginManager.standaloneRoutes).containsExactly(home, recents)

        // Dialog routes
        assertThat(pluginManager.dialogRoutes).containsExactly(delete)

        // Consistency: routes == standalone + dialog
        assertThat(pluginManager.routes)
            .containsExactlyElementsIn(pluginManager.standaloneRoutes + pluginManager.dialogRoutes)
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

    @Test
    fun contentForSlot_resolvesParentContent() {
        val pluginParent =
            object : Plugin {
                override val id = "plugin_parent"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.TestParent::class),
                            content = {
                                PluginContent(
                                    id = "parent_content",
                                    priority = Order.FIRST,
                                    content = { Text("Parent Content") },
                                )
                            },
                        )
                    )
            }
        val pluginChild =
            object : Plugin {
                override val id = "plugin_parent"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.TestChild::class),
                            content = {
                                PluginContent(
                                    id = "parent_content",
                                    priority = Order.FIRST,
                                    content = { Text("Child Content") },
                                )
                            },
                        )
                    )
            }

        val pluginManager =
            PluginManager(setOf(pluginParent.toSpec(), pluginChild.toSpec()), testSession)

        // Navigate to "TestChild", which is a child of "TestParent"
        setPluginContentOnDesktopScreen {
            pluginManager.contentForSlot(
                SingleSlot.PrimaryTopBarSlot,
                maxItems = 2,
                primaryRoute = Route.TestChild,
            )
        }

        // Even though we are on TestChild, TestParent's content should be visible.
        composeTestRule.onNodeWithText("Parent Content").assertExists()
    }

    @Test
    fun routes_buildsHierarchy() {
        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(Route.TestChild::class),
                            content = { null },
                        ),
                        SlotRegistration(
                            type = SingleSlot.PrimaryTopBarSlot,
                            supportedRoutes = setOf(Route.TestParent::class),
                            content = { null },
                        ),
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        // TestChild has TestParent as parent. Both must be supported for the hierarchy to build.
        assertThat(pluginManager.routes)
            .containsAtLeast(Route.TestParent::class, Route.TestChild::class)
        assertThat(pluginManager.rootRoutes).contains(Route.TestParent::class)
        assertThat(pluginManager.childrenByGraph[Route.TestParent::class]?.all)
            .containsExactly(Route.TestChild::class)
    }

    @Test
    fun routes_excludesChildIfHostNotSupported() {
        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(Route.TestChild::class),
                            content = { null },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        // TestChild's host (TestParent) is not supported, so TestChild is excluded.
        assertThat(pluginManager.routes).isEmpty()
    }

    @Test
    fun routes_fallsBackToStandaloneIfChildrenNotSupported() {
        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(Route.TestParent::class),
                            content = { null },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        // TestParent is supported but none of its children are, so it's a standalone route.
        assertThat(pluginManager.routes).containsExactly(Route.TestParent::class)
        assertThat(pluginManager.standaloneRoutes).contains(Route.TestParent::class)
        assertThat(pluginManager.childrenByGraph).doesNotContainKey(Route.TestParent::class)
    }

    @Test
    fun routes_handlesCyclesGracefully() {
        val plugin =
            object : Plugin {
                override val id = "plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.MainContent,
                            supportedRoutes = setOf(RouteCycleA::class, RouteCycleB::class),
                            content = { null },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(plugin.toSpec()), testSession)

        // The cycle A -> B -> A should be detected. isRouteActive will return false for both
        // because they never reach a root.
        assertThat(pluginManager.routes).isEmpty()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    private fun getWindowSizeClassForWidth(widthSizeClass: WindowWidthSizeClass): WindowSizeClass {
        return when (widthSizeClass) {
            WindowWidthSizeClass.Compact -> {
                WindowSizeClass.calculateFromSize(DpSize(300.dp, 800.dp))
            }
            WindowWidthSizeClass.Medium -> {
                WindowSizeClass.calculateFromSize(DpSize(600.dp, 800.dp))
            }
            WindowWidthSizeClass.Expanded -> {
                WindowSizeClass.calculateFromSize(DpSize(1200.dp, 800.dp))
            }
            else -> {
                throw IllegalArgumentException("Unknown WindowWidthSizeClass supplied")
            }
        }
    }

    private fun runVisibilityTest(
        pluginManager: PluginManager,
        isDesktop: Boolean,
        widthSizeClass: WindowWidthSizeClass,
        expectedContent: Set<String>,
        possibleContent: Set<String>,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAdaptiveProperties provides
                    AdaptiveProperties(
                        windowSizeClass = getWindowSizeClassForWidth(widthSizeClass),
                        isDesktop = isDesktop,
                    )
            ) {
                pluginManager.contentForSlot(SingleSlot.PrimaryTopBarSlot, maxItems = Int.MAX_VALUE)
            }
        }

        possibleContent.forEach { contentText ->
            if (expectedContent.contains(contentText)) {
                composeTestRule.onNodeWithText(contentText).assertExists()
            } else {
                composeTestRule.onNodeWithText(contentText).assertDoesNotExist()
            }
        }
    }

    private fun createAdaptiveVisibilityPlugin(): Plugin {
        return object : Plugin {
            override val id = "test_plugin"
            override val slotRegistrations =
                listOf(
                    SlotRegistration(
                        type = SingleSlot.PrimaryTopBarSlot,
                        visibility = AdaptiveVisibility.DesktopOnly(),
                        content = {
                            PluginContent(
                                id = "desktop_only_content",
                                priority = Order.FIRST,
                                content = { Text("Desktop Only") },
                            )
                        },
                    ),
                    SlotRegistration(
                        type = SingleSlot.PrimaryTopBarSlot,
                        visibility = AdaptiveVisibility.MobileOnly(),
                        content = {
                            PluginContent(
                                id = "mobile_only_content",
                                priority = Order.FIRST,
                                content = { Text("Mobile Only") },
                            )
                        },
                    ),
                    SlotRegistration(
                        type = SingleSlot.PrimaryTopBarSlot,
                        visibility =
                            AdaptiveVisibility.Always(
                                widthSizeClasses = setOf(WindowWidthSizeClass.Compact)
                            ),
                        content = {
                            PluginContent(
                                id = "compact_only_content",
                                priority = Order.FIRST,
                                content = { Text("Compact Only") },
                            )
                        },
                    ),
                )
        }
    }

    @Test
    fun contentForSlot_respectsAdaptiveVisibility_desktopExpanded() {
        val pluginManager =
            PluginManager(setOf(createAdaptiveVisibilityPlugin().toSpec()), testSession)
        runVisibilityTest(
            pluginManager = pluginManager,
            isDesktop = true,
            widthSizeClass = WindowWidthSizeClass.Expanded,
            expectedContent = setOf("Desktop Only"),
            possibleContent = setOf("Desktop Only", "Mobile Only", "Compact Only"),
        )
    }

    @Test
    fun contentForSlot_respectsAdaptiveVisibility_desktopCompact() {
        val pluginManager =
            PluginManager(setOf(createAdaptiveVisibilityPlugin().toSpec()), testSession)
        runVisibilityTest(
            pluginManager = pluginManager,
            isDesktop = true,
            widthSizeClass = WindowWidthSizeClass.Compact,
            expectedContent = setOf("Desktop Only", "Compact Only"),
            possibleContent = setOf("Desktop Only", "Mobile Only", "Compact Only"),
        )
    }

    @Test
    fun contentForSlot_respectsAdaptiveVisibility_mobileExpanded() {
        val pluginManager =
            PluginManager(setOf(createAdaptiveVisibilityPlugin().toSpec()), testSession)
        runVisibilityTest(
            pluginManager = pluginManager,
            isDesktop = false,
            widthSizeClass = WindowWidthSizeClass.Expanded,
            expectedContent = setOf("Mobile Only"),
            possibleContent = setOf("Desktop Only", "Mobile Only", "Compact Only"),
        )
    }

    @Test
    fun contentForSlot_respectsAdaptiveVisibility_mobileCompact() {
        val pluginManager =
            PluginManager(setOf(createAdaptiveVisibilityPlugin().toSpec()), testSession)
        runVisibilityTest(
            pluginManager = pluginManager,
            isDesktop = false,
            widthSizeClass = WindowWidthSizeClass.Compact,
            expectedContent = setOf("Mobile Only", "Compact Only"),
            possibleContent = setOf("Desktop Only", "Mobile Only", "Compact Only"),
        )
    }

    @Test
    fun generateContentForSlot_doesNotRecomposeRemainingContent() {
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

        var compositionCountUniversal = 0
        val pluginUniversal =
            object : Plugin {
                override val id = "universal"
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SidebarItems,
                            supportedRoutes = setOf(Route.Home::class, Route.Recents::class),
                            produceContent = {
                                flowOf(
                                    listOf(
                                        PluginContent(
                                            id = "universal_item",
                                            priority = Order.SECOND,
                                            content = {
                                                compositionCountUniversal++
                                                Text("Universal Item")
                                            },
                                        )
                                    )
                                )
                            },
                        )
                    )
            }

        val pluginManager =
            PluginManager(setOf(pluginHomeOnly.toSpec(), pluginUniversal.toSpec()), testSession)
        var primaryRoute: Route? by mutableStateOf(Route.Home)

        setPluginContentOnDesktopScreen {
            val items =
                pluginManager.generateContentForSlot(
                    MultiSlot.SidebarItems,
                    maxItems = Int.MAX_VALUE,
                    primaryRoute = primaryRoute,
                )
            items.forEach { item -> key(item.id) { item.content() } }
        }

        composeTestRule.waitForIdle()
        // Universal Item should be composed once initially.
        assertThat(compositionCountUniversal).isEqualTo(1)
        composeTestRule.onNodeWithText("Home Item").assertExists()
        composeTestRule.onNodeWithText("Universal Item").assertExists()

        // Navigate to Recents (Home Item should be removed, Universal Item should remain).
        composeTestRule.runOnIdle { primaryRoute = Route.Recents }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Home Item").assertDoesNotExist()
        composeTestRule.onNodeWithText("Universal Item").assertExists()

        // Universal Item should not have recomposed, preserving its state.
        assertThat(compositionCountUniversal).isEqualTo(1)
    }
}
