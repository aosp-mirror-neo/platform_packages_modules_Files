/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.core.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.android.filesapp.R
import com.android.filesapp.core.PluginManager
import com.android.filesapp.shared.navigation.LocalNavigator
import com.android.filesapp.shared.navigation.Navigator
import com.android.filesapp.shared.navigation.Route
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shared.ui.LocalClock
import java.time.Clock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FilesScreen(pluginManager: PluginManager) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val scope = rememberCoroutineScope()
    val navigator =
        remember(navController, scope) {
            object : Navigator {
                override val currentRoute: StateFlow<String?> =
                    navController.currentBackStackEntryFlow
                        .map { it.destination.route }
                        .stateIn(
                            scope = scope,
                            started = SharingStarted.WhileSubscribed(5000),
                            initialValue = navController.currentBackStackEntry?.destination?.route,
                        )

                override fun navigate(route: Route) {
                    navController.navigate(route.path) { launchSingleTop = true }
                }
            }
        }
    val clock = Clock.systemDefaultZone()

    CompositionLocalProvider(LocalNavigator provides navigator, LocalClock provides clock) {
        Skeleton(
            rootsList = { onRootClicked ->
                val sidebarItems =
                    pluginManager.generateContentForSlot(
                        MultiSlot.SIDEBAR_ITEMS,
                        maxItems = Int.MAX_VALUE,
                        currentRoute = currentRoute,
                    )
                LazyColumn(
                    modifier =
                        Modifier.fillMaxHeight().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = sidebarItems, key = { it.id }, contentType = { "plugin_item" }) {
                        item ->
                        item.content()
                    }
                }
            },
            topBar = { showNavIcon, onNavIconClicked ->
                TopAppBar(
                    title = {
                        pluginManager.contentForSlot(
                            SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            maxItems = 1,
                            currentRoute = currentRoute,
                        )
                    },
                    navigationIcon = {
                        if (showNavIcon) {
                            IconButton(onClick = onNavIconClicked) {
                                Icon(
                                    Icons.Default.Menu,
                                    contentDescription =
                                        stringResource(id = R.string.show_roots_button),
                                )
                            }
                        }
                    },
                    actions = {
                        val actions =
                            pluginManager.generateContentForSlot(
                                MultiSlot.TOP_BAR_ACTION_ITEMS_SLOT,
                                maxItems = 3,
                                currentRoute = currentRoute,
                            )
                        actions.forEach { it.content() }
                    },
                )
            },
            content = {
                pluginManager.contentForSlot(
                    SingleSlot.MAIN_CONTENT,
                    maxItems = 1,
                    currentRoute = currentRoute,
                )

                // This uses a distributed slot-based navigation pattern. Instead of the NavHost
                // switching between full screens, it coordinates which plugins show up in which UI
                // slots based on the current route.
                //
                // Individual plugins are route-aware and decide their own visibility. Because the
                // UI stays in place while the route changes, the system can reuse existing elements
                // and avoid unnecessary redraws if the plugin content remains the same.
                NavHost(navController = navController, startDestination = Route.HOME.path) {
                    composable(route = Route.HOME.path) {
                        // Default home state; content is handled by individual slots. This is a
                        // placeholder until we have a default defined (e.g. Recents).
                    }
                    pluginManager.routes.forEach { route ->
                        composable(route = route) {
                            // These destinations are registered dynamically from the routes that
                            // plugins provide.
                        }
                    }
                }
            },
            bottomBar = {
                pluginManager.contentForSlot(
                    SingleSlot.BOTTOM_BAR,
                    maxItems = 1,
                    currentRoute = currentRoute,
                )
            },
        )
    }
}
