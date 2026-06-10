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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute
import com.android.filesapp.shared.DataSourceName
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigatorTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun navigator_initialState_isNull() = runTest {
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        assertThat(navigator.primaryRoute.value).isNull()
    }

    @Test
    fun navigator_bindsNavController_andUpdatesCurrentRoute() = runTest {
        val testRoutes = setOf(Route.Home::class, Route.Directory::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.bindNavigator(navController, navigator, testRoutes)

            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Directory>(typeMap = routeTypeMap) {}
            }
        }

        composeTestRule.waitForIdle()

        // Verify initial route is updated in Navigator
        assertThat(navigator.primaryRoute.value).isEqualTo(Route.Home)

        // Navigate using Navigator
        val dirRoute = Route.Directory(DataSourceName("auth"), "root", 0)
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
                Navigator.bindNavigator(navController, navigator, testRoutes)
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

            Navigator.bindNavigator(navController, navigator, testRoutes)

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
    fun navigator_filtersDialogRoutes() = runTest {
        val testRoutes = setOf(Route.Home::class, DialogRoute.TestDialogRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.bindNavigator(navController, navigator, testRoutes)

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
    fun navigator_updatesActiveRouteForDialogs() = runTest {
        val testRoutes = setOf(Route.Home::class, DialogRoute.TestDialogRoute::class)
        val navigator = Navigator(CoroutineScope(Dispatchers.Main))
        lateinit var navController: NavHostController

        composeTestRule.setContent {
            navController = rememberNavController()

            Navigator.bindNavigator(navController, navigator, testRoutes)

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
}
