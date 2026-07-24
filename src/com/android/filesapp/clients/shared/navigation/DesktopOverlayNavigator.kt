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

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestinationBuilder
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.NavType
import androidx.navigation.Navigator
import androidx.navigation.get
import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * A custom navigator designed for desktop overlay routes that must preserve the background
 * composable without using a dialog.
 *
 * NavController keeps the canonical backStackEntries and each Navigator keeps its own
 * backStackEntries. Using DesktopOverlayNavigator alongside ComposeNavigator allows us to push
 * desktopOverlay backStackEntries to the NavHost without changing the top-most backStackEntry for
 * the ComposeNavigator. NavHost renders the top-most backStackEntry for each Navigator which means
 * the desktopOverlay is displayed while still keeping the underlying composable.
 */
@Navigator.Name("desktop_overlay")
class DesktopOverlayNavigator : Navigator<DesktopOverlayNavigator.Destination>() {
    override fun createDestination(): Destination = Destination(this)

    override fun navigate(
        entries: List<NavBackStackEntry>,
        navOptions: NavOptions?,
        navigatorExtras: Extras?,
    ) {
        entries.forEach { state.push(it) }
    }

    override fun popBackStack(popUpTo: NavBackStackEntry, savedState: Boolean) {
        state.pop(popUpTo, savedState)
    }

    @NavDestination.ClassType(Route::class)
    class Destination(navigator: DesktopOverlayNavigator) : NavDestination(navigator)
}

/** Builder for [DesktopOverlayNavigator.Destination]. */
class DesktopOverlayNavigatorDestinationBuilder(
    navigator: DesktopOverlayNavigator,
    route: KClass<out Any>,
    typeMap: Map<KType, @JvmSuppressWildcards NavType<*>>,
) : NavDestinationBuilder<DesktopOverlayNavigator.Destination>(navigator, route, typeMap)

/**
 * Equivalent of NavGraphBuilder.composable but for the [DesktopOverlayNavigator].
 *
 * Registers a route to the [DesktopOverlayNavigator].
 */
fun <T : Route> NavGraphBuilder.desktopOverlayDialog(
    route: KClass<T>,
    typeMap: Map<KType, @JvmSuppressWildcards NavType<*>> = emptyMap(),
) {
    destination(
        DesktopOverlayNavigatorDestinationBuilder(
            provider[DesktopOverlayNavigator::class],
            route,
            typeMap,
        )
    )
}

/**
 * Equivalent of NavGraphBuilder.composable but for the [DesktopOverlayNavigator].
 *
 * Registers a route to the [DesktopOverlayNavigator].
 */
inline fun <reified T : Route> NavGraphBuilder.desktopOverlayDialog(
    typeMap: Map<KType, @JvmSuppressWildcards NavType<*>> = emptyMap()
) {
    desktopOverlayDialog(T::class, typeMap)
}
