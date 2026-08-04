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

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.serialization.Serializable
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class RouteTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun routeFromEntry_resolvesCorrectRouteAfterNavigation() {
        val allRoutes = setOf(Route.Home::class, Route.Directory::class, Route.Recents::class)
        lateinit var navController: NavHostController
        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Directory>(typeMap = routeTypeMap) {}
                composable<Route.Recents> {}
            }
        }

        // initially start with Home
        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes)).isEqualTo(Route.Home)

        // navigate to Directory (colons added to IDs to test custom NavType<ItemId>)
        val dirRoute = Route.Directory(ItemId(DataSourceName("auth:1"), "root:1", 0))
        composeTestRule.runOnUiThread { navController.navigate(dirRoute) }
        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes)).isEqualTo(dirRoute)

        // navigate to Recents
        composeTestRule.runOnUiThread { navController.navigate(Route.Recents) }
        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes))
            .isEqualTo(Route.Recents)
    }

    @Test
    fun routeFromEntry_resolvesPreviewOverlayRoute() {
        val allRoutes = setOf(Route.Home::class, Route.OverlayRoute.Preview::class)
        lateinit var navController: NavHostController
        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.OverlayRoute.Preview> {}
            }
        }

        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes)).isEqualTo(Route.Home)

        composeTestRule.runOnUiThread { navController.navigate(Route.OverlayRoute.Preview) }
        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes))
            .isEqualTo(Route.OverlayRoute.Preview)
    }

    @Serializable data object UnknownRoute

    @Test
    fun routeFromEntry_handlesUnknownRoute() {
        val allRoutes = setOf(Route.Home::class)
        lateinit var navController: NavHostController
        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<UnknownRoute> {}
            }
        }

        // navigating to Home works
        composeTestRule.runOnUiThread { navController.navigate(Route.Home) }
        composeTestRule.waitForIdle()
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes)).isEqualTo(Route.Home)

        // navigate to UnknownRoute
        composeTestRule.runOnUiThread { navController.navigate(UnknownRoute) }
        composeTestRule.waitForIdle()

        // Route.from should handle a previously unknown route and return null
        assertThat(Route.from(navController.currentBackStackEntry, allRoutes)).isNull()
    }

    @Test
    fun testMatchesSelectedRoute_directory_matchesAuthorityAndRootId() {
        val route1 = Route.Directory(ItemId(DataSourceName("auth"), "root1", 0))
        val route2 = Route.Directory(ItemId(DataSourceName("auth"), "root1", 1))

        assertThat(route1.matchesSelectedRoute(route2)).isTrue()
    }

    @Test
    fun testMatchesSelectedRoute_directory_differentRootId_doesNotMatch() {
        val route1 = Route.Directory(ItemId(DataSourceName("auth"), "root1", 0))
        val route2 = Route.Directory(ItemId(DataSourceName("auth"), "root2", 0))

        assertThat(route1.matchesSelectedRoute(route2)).isFalse()
    }

    @Test
    fun testMatchesSelectedRoute_otherRoutes_exactMatch() {
        assertThat(Route.Home.matchesSelectedRoute(Route.Home)).isTrue()
        assertThat(Route.Recents.matchesSelectedRoute(Route.Recents)).isTrue()
        assertThat(Route.OverlayRoute.Preview.matchesSelectedRoute(Route.OverlayRoute.Preview))
            .isTrue()
        assertThat(Route.Home.matchesSelectedRoute(Route.Recents)).isFalse()
    }
}
