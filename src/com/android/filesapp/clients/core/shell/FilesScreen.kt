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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.android.filesapp.R
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.composables.TabPaneSwitcher
import com.android.filesapp.clients.shared.navigation.DesktopOverlayNavigator
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.desktopOverlayDialog
import com.android.filesapp.clients.shared.navigation.routeTypeMap
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalClock
import java.time.Clock
import kotlin.reflect.KClass
import kotlin.reflect.KType

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FilesScreen(pluginManager: PluginManager, navigator: Navigator) {
    val desktopOverlayNavigator = remember { DesktopOverlayNavigator() }
    val navController = rememberNavController(desktopOverlayNavigator)

    Navigator.BindRoot(
        navController,
        navigator,
        pluginManager.rootRoutes.toSet(),
        parentResolver = pluginManager.parentByChild::get,
    )

    val isDesktop = LocalAdaptiveProperties.current.isDesktop
    val windowSizeClass = LocalAdaptiveProperties.current.windowSizeClass

    val startDestination =
        if (isDesktop) {
            Route.Recents
        } else {
            Route.Home
        }

    val clock = Clock.systemDefaultZone()
    val primaryRoute = navigator.primaryRoute.collectAsStateWithLifecycle()
    val activeRoute = navigator.activeRoute.collectAsStateWithLifecycle()
    Log.d("FilesScreen", "primaryRoute ${primaryRoute.value}")
    CompositionLocalProvider(LocalNavigator provides navigator, LocalClock provides clock) {
        Box(modifier = Modifier.fillMaxSize()) {
            Skeleton(
                rootsList = { onRootClicked ->
                    val sidebarItems =
                        pluginManager.generateContentForSlot(
                            MultiSlot.SidebarItems,
                            maxItems = Int.MAX_VALUE,
                            primaryRoute = primaryRoute.value,
                        )
                    // Use "contentPadding" directly on the list here, instead of putting the
                    // padding at the Skeleton level ("padding" there equals to "margin), to make
                    // sure there's no gap between the scrolling item and the window boundary.
                    val isCompact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
                    val paddingTop =
                        when {
                            !isDesktop -> MaterialTheme.spacing.extraSmall4
                            isCompact -> MaterialTheme.spacing.small3
                            else -> MaterialTheme.spacing.small1
                        }
                    val paddingBottom =
                        if (!isDesktop) {
                            MaterialTheme.spacing.extraSmall4
                        } else {
                            MaterialTheme.spacing.small1
                        }
                    LazyColumn(
                        modifier = Modifier.fillMaxHeight(),
                        contentPadding = PaddingValues(top = paddingTop, bottom = paddingBottom),
                    ) {
                        items(
                            items = sidebarItems,
                            key = { it.id },
                            contentType = { "plugin_item" },
                        ) { item ->
                            item.content()
                        }
                    }
                },
                topBar = { showNavIcon, onNavIconClicked ->
                    TopAppBar(
                        windowInsets = WindowInsets(0.dp),
                        colors =
                            TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val isCompactMobile =
                                    !isDesktop &&
                                        windowSizeClass.widthSizeClass ==
                                            WindowWidthSizeClass.Compact
                                val searchStartPadding =
                                    if (isCompactMobile && !showNavIcon) {
                                        MaterialTheme.spacing.extraSmall4
                                    } else {
                                        0.dp
                                    }
                                Box(
                                    modifier =
                                        Modifier.weight(1f).padding(start = searchStartPadding)
                                ) {
                                    pluginManager.contentForSlot(
                                        SingleSlot.PrimaryTopBarSlot,
                                        maxItems = 1,
                                        primaryRoute = primaryRoute.value,
                                    )
                                }
                                if (
                                    LocalAdaptiveProperties.current.windowSizeClass
                                        .widthSizeClass == WindowWidthSizeClass.Expanded
                                ) {
                                    Box {
                                        pluginManager.contentForSlot(
                                            SingleSlot.SecondaryTopBarSlot,
                                            maxItems = 1,
                                            primaryRoute = primaryRoute.value,
                                        )
                                    }
                                }
                            }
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
                            } else {
                                pluginManager.contentForSlot(
                                    SingleSlot.TopBarNavigationIconSlot,
                                    maxItems = 1,
                                    primaryRoute = primaryRoute.value,
                                )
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

                            val overflowActions =
                                pluginManager.generateContentForSlot(
                                    MultiSlot.TopBarOverflowMenuItemsSlot,
                                    maxItems = Int.MAX_VALUE,
                                    primaryRoute = primaryRoute.value,
                                )
                            if (overflowActions.isNotEmpty()) {
                                TopBarOverflowMenu(overflowActions)
                            }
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
                        addRoutes(
                            pluginManager.rootRoutes,
                            pluginManager,
                            navigator,
                            routeTypeMap,
                            isDesktop,
                        )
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

            val currentActiveRoute = activeRoute.value
            if (isDesktop && currentActiveRoute is Route.OverlayRoute) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))) {
                    pluginManager.contentForSlot(
                        SingleSlot.OverlayContent,
                        maxItems = 1,
                        primaryRoute = currentActiveRoute,
                    )
                }
            }
        }
    }
}

/**
 * Recursively adds routes to the [NavGraphBuilder] based on the hierarchy defined in
 * [PluginManager].
 *
 * Parent routes (those with children) are rendered as standard composable leaf nodes that
 * themselves host a nested [NavHost]. This architecture ensures synchronized animations and
 * isolated navigation lifecycles for nested UI components, which is critical for maintaining UI
 * state consistency when performing transitions between root routes.
 */
private fun NavGraphBuilder.addRoutes(
    routes: List<KClass<out Route>>,
    pluginManager: PluginManager,
    navigator: Navigator,
    routeTypeMap: Map<KType, NavType<*>>,
    isDesktop: Boolean,
) {
    routes.forEach { routeClass ->
        val children = pluginManager.childrenByGraph[routeClass]

        // Dialog routes are validated and enforced first to ensure consistent UI overlay behavior
        // even if a plugin inadvertently assigns a child graph to a dialog.
        if (routeClass in pluginManager.dialogRoutes) {
            dialog(routeClass, typeMap = routeTypeMap) {
                pluginManager.contentForSlot(
                    SingleSlot.DialogContent,
                    maxItems = 1,
                    primaryRoute = it.toRoute(routeClass),
                )
            }
        } else if (routeClass in pluginManager.overlayRoutes) {
            if (isDesktop) {
                // The route is registered here to ensure it is navigable by the navController,
                // but the actual visual contents are handled and rendered higher up in the
                // layout tree by observing the `activeRoute`.
                desktopOverlayDialog(routeClass, typeMap = routeTypeMap)
            } else {
                dialog(
                    routeClass,
                    typeMap = routeTypeMap,
                    dialogProperties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        pluginManager.contentForSlot(
                            SingleSlot.OverlayContent,
                            maxItems = 1,
                            primaryRoute = it.toRoute(routeClass),
                        )
                    }
                }
            }
        } else if (children != null) {
            // Parent routes are defined as standard composables that host a nested NavHost. This
            // allows for the parent route to host navigation controls (e.g. a tabbed navigation)
            // while the child routes host the content. Having this setup ensures that the UI
            // transitions are synchronized in a way that the [navigation] DSL does not provide.
            composable(routeClass, typeMap = routeTypeMap) {
                val desktopOverlayNavigator = remember { DesktopOverlayNavigator() }
                val innerNavController = rememberNavController(desktopOverlayNavigator)

                // Bind this nested controller to the global Navigator.
                Navigator.BindNested(innerNavController, navigator, children.all.toSet())

                Column(modifier = Modifier.fillMaxSize()) {
                    val switcherItems =
                        pluginManager.generateContentForSlot(
                            MultiSlot.TabGroupItems,
                            maxItems = 2,
                            primaryRoute = it.toRoute(routeClass),
                        )
                    if (switcherItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall2))
                        TabPaneSwitcher {
                            switcherItems.forEach { item ->
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    item.content()
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall4))
                    }

                    // Render the nested NavHost for the children.
                    NavHost(
                        navController = innerNavController,
                        startDestination = children.startDestination,
                        modifier = Modifier.weight(1f),
                    ) {
                        addRoutes(children.all, pluginManager, navigator, routeTypeMap, isDesktop)
                    }
                }
            }
        } else {
            composable(routeClass, typeMap = routeTypeMap) {
                if (isDesktop) {
                    // On Desktop the Box wrapper fills the whole screen height.
                    Box(
                        modifier =
                            Modifier.clip(RoundedCornerShape(MaterialTheme.radii.large1))
                                .background(MaterialTheme.colorScheme.surfaceBright)
                    ) {
                        pluginManager.contentForSlot(
                            SingleSlot.MainContent,
                            maxItems = 1,
                            primaryRoute = it.toRoute(routeClass),
                        )
                    }
                } else {
                    pluginManager.contentForSlot(
                        SingleSlot.MainContent,
                        maxItems = 1,
                        primaryRoute = it.toRoute(routeClass),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBarOverflowMenu(overflowActions: List<PluginContent>) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(id = R.string.overflow_menu),
            )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            overflowActions.forEach { it.content() }
        }
    }
}
