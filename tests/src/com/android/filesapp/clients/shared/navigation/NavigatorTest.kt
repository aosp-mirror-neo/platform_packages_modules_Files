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

package com.android.filesapp.clients.shared.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.google.common.truth.Truth.assertThat
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NavigatorTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun navigator_initialState_isNull() = runTest {
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        assertThat(navigator.primaryRoute.value).isNull()
    }

    @Test
    fun navigator_bindsRootNavController_andUpdatesCurrentRoute() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.Directory::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Directory>(typeMap = routeTypeMap) {}
            }
        }

        composeTestRule.waitForIdle()

        // Verify initial route is updated in Navigator
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Navigate using Navigator
        val dirRoute = Route.Directory(ItemId(DataSourceName("auth"), "root", 0))
        composeTestRule.runOnUiThread { navigator.navigate(dirRoute) }
        composeTestRule.waitForIdle()

        // Verify route updated in NavController and synced to Navigator
        assertThat(Route.from(navController.currentBackStackEntry, testRoutes)).isEqualTo(dirRoute)
        assertThat(navigator.primaryRoute.value).isEqualTo(dirRoute)
    }

    @Test
    fun navigator_unbind_stopsUpdatesAndNavigation() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.Directory::class, Route.Recents::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController
        var isBound by mutableStateOf(true)

        composeTestRule.setContent {
            navController = rememberNavController()

            if (isBound) {
                Navigator.BindRoot(navController, navigator, testRoutes)
            }

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Directory>(typeMap = routeTypeMap) {}
                composable<Route.Recents> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Explicitly unbind by removing the navigator from composition
        isBound = false
        composeTestRule.waitForIdle()

        // Try to navigate using Navigator; should not trigger since it is unbound.
        composeTestRule.runOnUiThread { navigator.navigate(Route.Recents) }
        composeTestRule.waitForIdle()

        // Verify NavController did NOT navigate.
        assertThat(Route.from(navController.currentBackStackEntry, testRoutes))
            .isEqualTo(Route.Home)
    }

    @Test
    fun navigator_navigatesWithBuilder() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.Recents::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Recents> {}
            }
        }

        composeTestRule.waitForIdle()

        // Navigate with a builder that sets launchSingleTop = true
        composeTestRule.runOnUiThread {
            navigator.navigate(Route.Recents) { launchSingleTop = true }
        }
        composeTestRule.waitForIdle()

        // Verify we reached the destination
        assertThat(Route.from(navController.currentBackStackEntry, testRoutes))
            .isEqualTo(Route.Recents)
    }

    @Test
    fun navigator_recursiveDeferredNavigation_worksAcrossMultipleLevels() = runTest {
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        val parentResolver: (KClass<out Route>) -> KClass<out Route>? = { routeClass ->
            when (routeClass) {
                Route.TestChild::class -> Route.TestParent::class
                else -> null
            }
        }

        lateinit var rootController: NavHostController
        lateinit var nestedController: NavHostController

        composeTestRule.setContent {
            rootController = rememberNavController()
            Navigator.BindRoot(
                rootController,
                navigator,
                setOf(Route.Home::class, Route.TestParent::class),
                parentResolver = parentResolver,
            )

            NavHost(navController = rootController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.TestParent> {
                    nestedController = rememberNavController()
                    Navigator.BindNested(nestedController, navigator, setOf(Route.TestChild::class))
                    NavHost(navController = nestedController, startDestination = Route.TestChild) {
                        composable<Route.TestChild> { Text("Nested TestChild contents") }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        // The start route is Home thus the TestParent sub-graph is not attached yet. Navigate to
        // TestChild and ensure that the nested nav-graph is attached and the route contents are
        // properly composed.
        composeTestRule.runOnUiThread { navigator.navigate(Route.TestChild) }
        composeTestRule.waitForIdle()

        assertThat(navigator.activeRoute.value).isEqualTo(Route.TestChild)
        composeTestRule.onNodeWithText("Nested TestChild contents").assertExists()
    }

    @Test
    fun navigator_filtersDialogRoutes() = runTest {
        val testRoutes = setOf(Route.Home::class, DialogRoute.TestDialogRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<DialogRoute.TestDialogRoute> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Navigate to a DialogRoute
        composeTestRule.runOnUiThread { navigator.navigate(DialogRoute.TestDialogRoute) }
        composeTestRule.waitForIdle()

        // Verify NavController is at DialogRoute.TestDialogRoute route
        assertThat(Route.from(navController.currentBackStackEntry, testRoutes))
            .isEqualTo(DialogRoute.TestDialogRoute)

        // Verify Navigator primaryRoute RETAINS Home (DialogRoute was filtered)
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Pop the dialog
        composeTestRule.runOnUiThread { navigator.navigateUp() }
        composeTestRule.waitForIdle()

        // Verify we are back at Home
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
    }

    @Test
    fun navigator_filtersOverlayRoutes() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.OverlayRoute.TestOverlayRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.OverlayRoute.TestOverlayRoute> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Navigate to an OverlayRoute
        composeTestRule.runOnUiThread { navigator.navigate(Route.OverlayRoute.TestOverlayRoute) }
        composeTestRule.waitForIdle()

        // Verify NavController is at Route.OverlayRoute.TestOverlayRoute route
        assertThat(Route.from(navController.currentBackStackEntry, testRoutes))
            .isEqualTo(Route.OverlayRoute.TestOverlayRoute)

        // Verify Navigator primaryRoute RETAINS Home (OverlayRoute was filtered)
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Pop the overlay
        composeTestRule.runOnUiThread { navigator.navigateUp() }
        composeTestRule.waitForIdle()

        // Verify we are back at Home
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
    }

    @Test
    fun navigator_updatesActiveRouteForDialogs() = runTest {
        val testRoutes = setOf(Route.Home::class, DialogRoute.TestDialogRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<DialogRoute.TestDialogRoute> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        assertThat(navigator.activeRoute.value).isEqualTo(Route.Home)

        // Navigate to a DialogRoute
        composeTestRule.runOnUiThread { navigator.navigate(DialogRoute.TestDialogRoute) }
        composeTestRule.waitForIdle()

        // Verify Navigator primaryRoute RETAINS Home
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        // Verify Navigator activeRoute UPDATES to DialogRoute.TestDialogRoute
        assertThat(navigator.activeRoute.value).isEqualTo(DialogRoute.TestDialogRoute)
    }

    @Test
    fun navigator_updatesActiveRouteForOverlays() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.OverlayRoute.TestOverlayRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.OverlayRoute.TestOverlayRoute> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        assertThat(navigator.activeRoute.value).isEqualTo(Route.Home)

        // Navigate to an OverlayRoute
        composeTestRule.runOnUiThread { navigator.navigate(Route.OverlayRoute.TestOverlayRoute) }
        composeTestRule.waitForIdle()

        // Verify Navigator primaryRoute RETAINS Home
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        // Verify Navigator activeRoute UPDATES to Route.OverlayRoute.TestOverlayRoute
        assertThat(navigator.activeRoute.value).isEqualTo(Route.OverlayRoute.TestOverlayRoute)
    }

    @Test
    fun navigator_navigate_toRouteWithArguments_preservesArguments() = runTest {
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))

        // Define a hierarchy: Home -> TestParent -> Directory(arg)
        val parentResolver: (KClass<out Route>) -> KClass<out Route>? = { routeClass ->
            when (routeClass) {
                Route.Directory::class -> Route.TestParent::class
                else -> null
            }
        }

        lateinit var rootController: NavHostController
        lateinit var nestedController: NavHostController
        // We include Directory in the set of routes to resolve, but we won't bind it
        // to a NavController initially.
        val testRoutes = setOf(Route.Home::class, Route.TestParent::class, Route.Directory::class)

        composeTestRule.setContent {
            rootController = rememberNavController()
            Navigator.BindRoot(
                rootController,
                navigator,
                setOf(Route.Home::class, Route.TestParent::class),
                parentResolver = parentResolver,
            )

            NavHost(navController = rootController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.TestParent> {
                    nestedController = rememberNavController()
                    // Bind Directory (the child route) to the nested controller.
                    Navigator.BindNested(nestedController, navigator, setOf(Route.Directory::class))
                    NavHost(
                        navController = nestedController,
                        startDestination =
                            Route.Directory(ItemId(DataSourceName("start"), "start", 0)),
                        typeMap = routeTypeMap,
                    ) {
                        composable<Route.Directory>(typeMap = routeTypeMap) {
                            Text("Nested Directory contents")
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        // Navigate to Directory with specific arguments. Directory is the final destination and is
        // managed by nestedController's graph which is not bound as [Route.Home] is the start
        // destination to the root [NavHost].
        val targetRoute = Route.Directory(ItemId(DataSourceName("auth"), "root", 42))
        composeTestRule.runOnUiThread { navigator.navigate(targetRoute) }
        composeTestRule.waitForIdle()

        // Verify route updated in NavController with CORRECT arguments.
        val actualRoute = Route.from(nestedController.currentBackStackEntry, testRoutes)
        assertThat(actualRoute).isEqualTo(targetRoute)
        assertThat(navigator.activeRoute.value).isEqualTo(targetRoute)
        composeTestRule.onNodeWithText("Nested Directory contents").assertExists()
    }

    @Test
    fun navigator_navigate_toUnknownRoute_fallsBackToStartDestination() = runTest {
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))

        lateinit var navController: NavHostController
        val testRoutes = setOf(Route.Home::class, Route.Recents::class)

        composeTestRule.setContent {
            navController = rememberNavController()
            // Bind both routes so they can be resolved by Navigator
            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> { Text("Home Screen") }
                // Route.Recents is NOT in the NavGraph
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.activeRoute.value).isEqualTo(Route.Home)

        // Navigate to a route (Recents) that is NOT in the NavGraph.
        // It should fallback to the start destination (Home).
        composeTestRule.runOnUiThread { navigator.navigate(Route.Recents) }
        composeTestRule.waitForIdle()

        // Still at Home because Recents was not found in the graph
        assertThat(navigator.activeRoute.value).isEqualTo(Route.Home)
        composeTestRule.onNodeWithText("Home Screen").assertExists()
    }

    @Test
    fun navigator_desktopOverlayDialog_updatesActiveRouteButNotPrimaryRoute() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.OverlayRoute.TestOverlayRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            val desktopOverlayNavigator = remember { DesktopOverlayNavigator() }
            navController = rememberNavController(desktopOverlayNavigator)

            Navigator.BindRoot(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                desktopOverlayDialog<Route.OverlayRoute.TestOverlayRoute>()
            }
        }

        composeTestRule.waitForIdle()
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        assertThat(navigator.activeRoute.value).isEqualTo(Route.Home)

        // Navigate to an OverlayRoute via a desktopOverlayDialog destination
        composeTestRule.runOnUiThread { navigator.navigate(Route.OverlayRoute.TestOverlayRoute) }
        composeTestRule.waitForIdle()

        // Verify Navigator primaryRoute RETAINS Home
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)
        // Verify Navigator activeRoute UPDATES to Route.OverlayRoute.TestOverlayRoute
        assertThat(navigator.activeRoute.value).isEqualTo(Route.OverlayRoute.TestOverlayRoute)
    }

    @Test
    fun onLeavePrimaryRoute_triggersOnExit() =
        runTest(UnconfinedTestDispatcher()) {
            val testRoutes = setOf(Route.Home::class, Route.Search::class)
            val navigator = Navigator(CoroutineScope(Dispatchers.Main))
            lateinit var navController: NavHostController
            var leaveTriggered = false

            composeTestRule.setContent {
                navController = rememberNavController()
                Navigator.BindRoot(navController, navigator, testRoutes)
                NavHost(navController = navController, startDestination = Route.Search) {
                    composable<Route.Home> {}
                    composable<Route.Search> {}
                }
            }
            composeTestRule.waitForIdle()

            val job =
                navigator.onLeavePrimaryRoute(Route.Search::class, scope = this) {
                    leaveTriggered = true
                }
            composeTestRule.waitForIdle()

            // Navigate to Home (leaves Search)
            composeTestRule.runOnUiThread { navigator.navigate(Route.Home) }
            composeTestRule.waitForIdle()

            assertThat(leaveTriggered).isTrue()
            job.cancel()
        }

    @Test
    fun onLeavePrimaryRoute_transitionBetweenMonitoredRoutes_doesNotTrigger() =
        runTest(UnconfinedTestDispatcher()) {
            val testRoutes = setOf(Route.Home::class, Route.Search::class)
            val navigator = Navigator(CoroutineScope(Dispatchers.Main))
            lateinit var navController: NavHostController
            var leaveTriggered = false

            composeTestRule.setContent {
                navController = rememberNavController()
                Navigator.BindRoot(navController, navigator, testRoutes)
                NavHost(navController = navController, startDestination = Route.Search) {
                    composable<Route.Home> {}
                    composable<Route.Search> {}
                }
            }
            composeTestRule.waitForIdle()

            val job =
                navigator.onLeavePrimaryRoute(
                    Route.Search::class,
                    Route.Home::class,
                    scope = this,
                ) {
                    leaveTriggered = true
                }
            composeTestRule.waitForIdle()

            // Navigate to Home (still monitored)
            composeTestRule.runOnUiThread { navigator.navigate(Route.Home) }
            composeTestRule.waitForIdle()

            assertThat(leaveTriggered).isFalse()
            job.cancel()
        }

    @Test
    fun onLeavePrimaryRoute_dialogOverlay_doesNotTrigger() =
        runTest(UnconfinedTestDispatcher()) {
            val testRoutes = setOf(Route.Search::class, DialogRoute.TestDialogRoute::class)
            val navigator = Navigator(CoroutineScope(Dispatchers.Main))
            lateinit var navController: NavHostController
            var leaveTriggered = false

            composeTestRule.setContent {
                navController = rememberNavController()
                Navigator.BindRoot(navController, navigator, testRoutes)
                NavHost(navController = navController, startDestination = Route.Search) {
                    composable<Route.Search> {}
                    dialog<DialogRoute.TestDialogRoute> {}
                }
            }
            composeTestRule.waitForIdle()

            val job =
                navigator.onLeavePrimaryRoute(Route.Search::class, scope = this) {
                    leaveTriggered = true
                }
            composeTestRule.waitForIdle()

            // Navigate to Dialog (Search is still primary)
            composeTestRule.runOnUiThread { navigator.navigate(DialogRoute.TestDialogRoute) }
            composeTestRule.waitForIdle()

            assertThat(leaveTriggered).isFalse()
            job.cancel()
        }

    @Test
    fun navigator_flowWhileOnRoute_vararg_activeRoutes() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.Recents::class, Route.Directory::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()
            Navigator.BindRoot(navController, navigator, testRoutes)
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Recents> {}
                composable<Route.Directory>(typeMap = routeTypeMap) {}
            }
        }
        composeTestRule.waitForIdle()

        var isFlowActive = false
        val testFlow = flow {
            isFlowActive = true
            try {
                emit("Active")
                awaitCancellation()
            } finally {
                isFlowActive = false
            }
        }

        val scopedFlow = navigator.flowWhileOnRoute(Route.Home, Route.Recents) { testFlow }

        val job = launch(Dispatchers.Main) { scopedFlow.collect {} }
        composeTestRule.waitForIdle()

        // Initially at Home, flow should be active
        assertThat(isFlowActive).isTrue()

        // Navigate to Recents, flow should remain active
        composeTestRule.runOnUiThread { navigator.navigate(Route.Recents) }
        composeTestRule.waitForIdle()
        assertThat(isFlowActive).isTrue()

        // Navigate to Directory, flow should become inactive
        val dirRoute = Route.Directory(ItemId(DataSourceName("auth"), "root", 0))
        composeTestRule.runOnUiThread { navigator.navigate(dirRoute) }
        composeTestRule.waitForIdle()
        assertThat(isFlowActive).isFalse()

        // Navigate back to Home, flow should become active again
        composeTestRule.runOnUiThread { navigator.navigate(Route.Home) }
        composeTestRule.waitForIdle()
        assertThat(isFlowActive).isTrue()

        job.cancel()
    }

    @Test
    fun navigator_flowWhileOnRoute_parentRoute() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.TestParent::class, Route.TestChild::class)
        val parentResolver: (KClass<out Route>) -> KClass<out Route>? = { routeClass ->
            when (routeClass) {
                Route.TestChild::class -> Route.TestParent::class
                else -> null
            }
        }
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var rootController: NavHostController
        lateinit var nestedController: NavHostController

        composeTestRule.setContent {
            rootController = rememberNavController()
            Navigator.BindRoot(
                rootController,
                navigator,
                setOf(Route.Home::class, Route.TestParent::class),
                parentResolver = parentResolver,
            )

            NavHost(navController = rootController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.TestParent> {
                    nestedController = rememberNavController()
                    Navigator.BindNested(nestedController, navigator, setOf(Route.TestChild::class))
                    NavHost(navController = nestedController, startDestination = Route.TestChild) {
                        composable<Route.TestChild> {}
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        var isFlowActive = false
        val testFlow = flow {
            isFlowActive = true
            try {
                emit("Active")
                awaitCancellation()
            } finally {
                isFlowActive = false
            }
        }

        // Scope to TestParent
        val scopedFlow = navigator.flowWhileOnRoute(Route.TestParent) { testFlow }

        val job = launch(Dispatchers.Main) { scopedFlow.collect {} }
        composeTestRule.waitForIdle()

        // Initially at Home, flow should not be active
        assertThat(isFlowActive).isFalse()

        // Navigate to TestChild (which is nested under TestParent)
        composeTestRule.runOnUiThread { navigator.navigate(Route.TestChild) }
        composeTestRule.waitForIdle()

        // Flow should become active because TestChild is nested under TestParent
        assertThat(isFlowActive).isTrue()

        // Navigate back to Home
        composeTestRule.runOnUiThread { navigator.navigate(Route.Home) }
        composeTestRule.waitForIdle()

        // Flow should become inactive
        assertThat(isFlowActive).isFalse()

        job.cancel()
    }
}
