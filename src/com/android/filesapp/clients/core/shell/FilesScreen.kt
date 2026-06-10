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

package com.android.filesapp.clients.core.shell

import android.util.Log
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.android.filesapp.R
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.routeTypeMap
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.ui.LocalClock
import java.time.Clock

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FilesScreen(pluginManager: PluginManager, navigator: Navigator) {
    val navController = rememberNavController()
    Navigator.bindNavigator(navController, navigator, pluginManager.routes)
    val startDestination = Route.Recents

    val clock = Clock.systemDefaultZone()
    val primaryRoute = navigator.primaryRoute.collectAsStateWithLifecycle()
    Log.d("FilesScreen", "primaryRoute ${primaryRoute.value}")
    CompositionLocalProvider(LocalNavigator provides navigator, LocalClock provides clock) {
        Skeleton(
            rootsList = { onRootClicked ->
                val sidebarItems =
                    pluginManager.generateContentForSlot(
                        MultiSlot.SidebarItems,
                        maxItems = Int.MAX_VALUE,
                        primaryRoute = primaryRoute.value,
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
                    windowInsets = WindowInsets(0.dp),
                    title = {
                        pluginManager.contentForSlot(
                            SingleSlot.PrimaryTopBarSlot,
                            maxItems = 1,
                            primaryRoute = primaryRoute.value,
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
                                MultiSlot.TopBarActionItemsSlot,
                                maxItems = 3,
                                primaryRoute = primaryRoute.value,
                            )
                        actions.forEach { it.content() }
                    },
                )
            },
            content = {
                // This uses a distributed slot-based navigation pattern where most UI slots
                // remain route-aware. However, the main content and dialogs are now explicitly
                // parented within the NavHost.
                //
                // Individual plugins decide their own visibility based on the current route.
                // Because much of the UI stays in place while the route changes, the system can
                // reuse existing elements and avoid unnecessary redraws.
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) {
                    // Dialog routes use a different composable, so treat them separately.
                    pluginManager.dialogRoutes.forEach { routeClass ->
                        dialog(routeClass, typeMap = routeTypeMap) {
                            pluginManager.contentForSlot(
                                SingleSlot.DialogContent,
                                maxItems = 1,
                                primaryRoute = it.toRoute(routeClass),
                            )
                        }
                    }

                    // The remaining routes are not special, so just implement them normally here.
                    pluginManager.standaloneRoutes.forEach { routeClass ->
                        composable(routeClass, typeMap = routeTypeMap) {
                            pluginManager.contentForSlot(
                                SingleSlot.MainContent,
                                maxItems = 1,
                                primaryRoute = it.toRoute(routeClass),
                            )
                        }
                    }
                }
            },
            bottomBar = {
                pluginManager.contentForSlot(
                    SingleSlot.BottomBar,
                    maxItems = 1,
                    primaryRoute = primaryRoute.value,
                )
            },
        )
    }
}
