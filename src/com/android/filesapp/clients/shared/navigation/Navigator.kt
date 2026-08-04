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

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavOptionsBuilder
import com.android.filesapp.clients.shared.ActivityMain
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute
import com.android.filesapp.clients.shared.navigation.Route.OverlayRoute
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A [CompositionLocal] used to provide the [Navigator] throughout the Compose tree. */
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }

/**
 * A class responsible for coordinating navigation and exposing the current route state.
 *
 * It holds the current route state and directly manages multiple [NavController] instances to
 * perform navigation. By being scoped to the activity's lifecycle (via [ActivityRetainedScoped]),
 * it can be injected into other injectable classes (such as ViewModels, regardless of their scope)
 * and survives configuration changes.
 *
 * The UI layer must bind its [NavController] instances to this instance by calling
 * [Navigator.bindRoot] or [Navigator.bindNested] from within a Composable.
 */
@ActivityRetainedScoped
class Navigator @Inject constructor(@param:ActivityMain private val scope: CoroutineScope) {

    private val _activeRoute = MutableStateFlow<Route?>(null)

    /**
     * A [StateFlow] representing the currently active route, which is the "topmost" destination on
     * the navigation backstack.
     *
     * Unlike [primaryRoute], this flow updates whenever any route is navigated to, including
     * [DialogRoute]s. Logic that needs to react to the presence of a dialog (e.g., resolving dialog
     * content or tracking exact user focus) should observe this flow.
     */
    val activeRoute: StateFlow<Route?> = _activeRoute.asStateFlow()

    /**
     * A [StateFlow] representing the current "primary" content route (e.g., Home, Recents, or a
     * specific Directory).
     *
     * This route remains stable even when a [DialogRoute] or [OverlayRoute] is active. UI
     * components that represent the main application state or background content should observe
     * this flow to avoid unnecessary re-compositions or state resets when dialogs or overlays are
     * shown or dismissed.
     *
     * Dialogs and overlays are typically scrim overlays on top of the primary route content. If we
     * were to update the primaryRoute state when a dialog or overlay is shown, it would cause the
     * background content (which is route-aware) to change or disappear. By filtering out dialog and
     * overlay routes, we ensure the background slots remain on the previous primary route while the
     * dialog or overlay is visible.
     */
    val primaryRoute: StateFlow<Route?> =
        _activeRoute
            .filter { it !is DialogRoute && it !is OverlayRoute }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = _activeRoute.value,
            )

    private val routeToNavController = mutableMapOf<KClass<out Route>, NavController>()
    private val syncJobs = mutableMapOf<NavController, Job>()

    /** The main [NavController] that should always be attached to the Compose tree. */
    private var rootNavController: NavController? = null

    /**
     * When a nested route is navigated to, the [Navigator] knows about the route, however, if the
     * [NavHost] which hosts the child sub-route is not attached to the current Compose tree, there
     * will be no corresponding [NavController] to call navigate on. To avoid this, store the route
     * here whilst we navigate up the parent [NavController] until the correct [NavHost] is attached
     * and navigation becomes possible.
     */
    private var pendingRoute: Route? = null
    private var pendingNavOptions: (NavOptionsBuilder.() -> Unit)? = null

    /**
     * A resolver used to find the parent route class for a given route class.
     *
     * This is used during navigation when the target route is not yet present in any active
     * [NavHost]. The Navigator will use this resolver to recursively traverse the hierarchy until
     * it finds a bound controller, navigating it toward the target.
     */
    internal var parentResolver: ((KClass<out Route>) -> KClass<out Route>?)? = null

    internal fun bindRoot(
        navController: NavController,
        coroutineScope: CoroutineScope,
        routes: Set<KClass<out Route>>,
        parentResolver: ((KClass<out Route>) -> KClass<out Route>?)? = null,
    ) {
        this.rootNavController = navController
        this.parentResolver = parentResolver
        bind(navController, coroutineScope, routes)
    }

    internal fun bindNested(
        navController: NavController,
        coroutineScope: CoroutineScope,
        routes: Set<KClass<out Route>>,
    ) {
        bind(navController, coroutineScope, routes)

        val pending = pendingRoute ?: return
        val path = getPathToRoute(pending::class)
        val managedAncestorIndex = path.indexOfLast { routes.contains(it) }

        if (managedAncestorIndex == -1) return

        if (managedAncestorIndex == path.lastIndex) {
            val options = pendingNavOptions
            pendingRoute = null
            pendingNavOptions = null
            navController.navigate(pending) { options?.invoke(this) }
            return
        }

        val targetIndex = managedAncestorIndex + 1
        val nextStepClass = path[targetIndex]

        val foundIndex =
            (targetIndex downTo 0).firstOrNull { index ->
                navController.graph.findDestination(path[index]) != null
            }

        if (foundIndex == null) {
            navController.navigate(navController.graph.startDestinationId)
            return
        }

        if (foundIndex == path.lastIndex) {
            val options = pendingNavOptions
            pendingRoute = null
            pendingNavOptions = null
            navController.navigate(pending) { options?.invoke(this) }
        } else {
            val destination = navController.graph.findDestination(path[foundIndex])!!
            navController.navigate(destination.id)
        }
    }

    private fun bind(
        navController: NavController,
        coroutineScope: CoroutineScope,
        routes: Set<KClass<out Route>>,
    ) {
        routes.forEach { routeToNavController[it] = navController }

        syncJobs[navController]?.cancel()
        syncJobs[navController] = coroutineScope.launch {
            navController.currentBackStackEntryFlow.collect {
                // Ignore the emitted entry. Always evaluate strictly top-down to prevent
                // flow collection race conditions.
                resolveActiveRouteTopDown()
            }
        }
    }

    internal fun unbind(navController: NavController) {
        if (rootNavController == navController) {
            rootNavController = null
        }
        routeToNavController.values.removeAll { it == navController }
        syncJobs.remove(navController)?.cancel()
        resolveActiveRouteTopDown()
    }

    /**
     * Re-evaluates the active route synchronously by traversing from the root controller down to
     * the deepest bound leaf controller.
     */
    private fun resolveActiveRouteTopDown() {
        val leafController = getActiveControllerChain().lastOrNull() ?: return
        val entry = leafController.currentBackStackEntry ?: return
        _activeRoute.value = Route.from(entry, routeToNavController.keys)
    }

    /**
     * Traverses the active controller hierarchy synchronously. Starts at the root and uses the
     * parentResolver to dynamically discover which active nested controllers belong to the current
     * destination.
     */
    private fun getActiveControllerChain(): List<NavController> {
        val root = rootNavController ?: return emptyList()
        val chain = mutableListOf(root)
        var current = root

        while (true) {
            val entry = current.currentBackStackEntry ?: break
            val currentRoute = Route.from(entry, routeToNavController.keys) ?: break

            // Find if there is a bound nested controller managing a child of this route
            val childRouteClass =
                routeToNavController.keys.find { parentResolver?.invoke(it) == currentRoute::class }
            val childController = childRouteClass?.let { routeToNavController[it] }

            if (childController != null && childController != current) {
                chain.add(childController)
                current = childController
            } else {
                break
            }
        }
        return chain
    }

    fun navigate(route: Route, builder: NavOptionsBuilder.() -> Unit = {}) {
        scope.launch {
            val path = getPathToRoute(route::class)

            // Find the deepest available NavController in the hierarchy. If the route or an
            // ancestor is already bound to a controller, use it.
            val boundIndex = path.indexOfLast { routeToNavController.containsKey(it) }

            // If no parent controller is found in the hierarchy, try the root controller.
            val controller =
                if (boundIndex != -1) {
                    routeToNavController[path[boundIndex]]
                } else {
                    rootNavController
                }

            if (controller == null) return@launch

            // Find the nearest ancestor (or the route itself) that the controller manages.
            val knownIndex = path.indexOfLast { controller.graph.findDestination(it) != null }

            when {
                knownIndex == path.lastIndex -> {
                    // The target route is directly managed by this controller; navigate using the
                    // Route object to preserve arguments.
                    controller.navigate(route, builder)
                }

                knownIndex != -1 -> {
                    pendingRoute = route
                    pendingNavOptions = builder

                    // Navigate to the nearest ancestor's ID to trigger the attachment of nested
                    // NavHosts.
                    val destination = controller.graph.findDestination(path[knownIndex])!!
                    controller.navigate(destination.id)
                }

                else -> {
                    // Fallback: If the controller doesn't recognize the route hierarchy (bound but
                    // missing from the graph), go to its start destination.
                    Log.e(TAG, "Destination is missing but bound, going to start destination")
                    controller.navigate(controller.graph.startDestinationId)
                }
            }
        }
    }

    private fun getPathToRoute(target: KClass<out Route>): List<KClass<out Route>> {
        return generateSequence<KClass<out Route>>(target) { current ->
                val parent = parentResolver?.invoke(current)
                if (parent == current) null else parent
            }
            .toList()
            .reversed()
    }

    fun navigateUp() {
        scope.launch {
            val chain = getActiveControllerChain()

            // Pop the deepest active controller first, cascading upwards if empty.
            for (controller in chain.reversed()) {
                if (controller.navigateUp()) {
                    return@launch
                }
            }
        }
    }

    companion object {
        const val TAG = "Navigator"

        /**
         * Binds the root [NavController] to the given [Navigator] for the lifetime of this
         * Composable. This enables the [Navigator] to observe the global backstack and execute
         * top-level navigation commands.
         *
         * @param navController The root Jetpack Navigation controller.
         * @param navigator The application's navigation coordinator.
         * @param routes The set of routes directly managed by the root controller.
         * @param parentResolver Optional resolver for finding route ancestors.
         */
        @Composable
        fun BindRoot(
            navController: NavController,
            navigator: Navigator,
            routes: Set<KClass<out Route>>,
            parentResolver: ((KClass<out Route>) -> KClass<out Route>?)? = null,
        ) {
            val scope = rememberCoroutineScope()
            DisposableEffect(navController, navigator, routes, parentResolver) {
                navigator.bindRoot(navController, scope, routes, parentResolver)
                onDispose {
                    navigator.parentResolver = null
                    navigator.unbind(navController)
                }
            }
        }

        /**
         * Binds a nested [NavController] to the given [Navigator] for the lifetime of this
         * Composable. This enables the [Navigator] to coordinate navigation within nested graphs
         * (e.g., Tab Groups) and resolve pending deferred navigation requests.
         *
         * @param navController The nested Jetpack Navigation controller.
         * @param navigator The application's navigation coordinator.
         * @param routes The set of routes managed by this nested controller.
         */
        @Composable
        fun BindNested(
            navController: NavController,
            navigator: Navigator,
            routes: Set<KClass<out Route>>,
        ) {
            val scope = rememberCoroutineScope()
            DisposableEffect(navController, navigator, routes) {
                navigator.bindNested(navController, scope, routes)
                onDispose { navigator.unbind(navController) }
            }
        }
    }

    private fun NavGraph.findDestination(route: KClass<out Route>): NavDestination? {
        for (node in this) {
            if (node.hasRoute(route)) return node
            if (node is NavGraph) {
                val found = node.findDestination(route)
                if (found != null) return found
            }
        }
        return null
    }
}

private data class RouteTransition(val wasActive: Boolean, val isActive: Boolean)

/**
 * Execute the given [action] when entering any of the specified [routeClasses], observing the
 * [activeRoute] (which includes dialogs and overlays).
 */
fun Navigator.onEnterActiveRoute(
    vararg routeClasses: KClass<out Route>,
    scope: CoroutineScope,
    action: suspend () -> Unit,
): Job {
    return activeRoute
        .map { route -> route != null && routeClasses.any { it.isInstance(route) } }
        .distinctUntilChanged()
        .scan(RouteTransition(wasActive = false, isActive = false)) { prev, current ->
            RouteTransition(wasActive = prev.isActive, isActive = current)
        }
        .filter { !it.wasActive && it.isActive }
        .onEach { action() }
        .launchIn(scope)
}

/**
 * Execute the given [action] when leaving any of the specified primary [routeClasses].
 *
 * Observe [Navigator.primaryRoute]; does not trigger for temporary dialogs or overlays.
 */
fun Navigator.onLeavePrimaryRoute(
    vararg routeClasses: KClass<out Route>,
    scope: CoroutineScope,
    action: suspend () -> Unit,
): Job {
    return primaryRoute
        .map { route -> route != null && routeClasses.any { it.isInstance(route) } }
        .distinctUntilChanged()
        .scan(RouteTransition(wasActive = false, isActive = false)) { prev, current ->
            RouteTransition(wasActive = prev.isActive, isActive = current)
        }
        .filter { it.wasActive && !it.isActive }
        .onEach { action() }
        .launchIn(scope)
}

/**
 * Scope the [flowProvider] to be active only when [primaryRoute] matches any [routesToRunOn]
 * (hierarchically). Emit [inactiveFlow] (default [emptyFlow]) when inactive.
 *
 * Use this variant for static/singleton routes where the flow does not depend on route-specific
 * parameters. Supports nested child routes (e.g., active on `Route.Home` remains active on
 * `Route.Suggested`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Navigator.flowWhileOnRoute(
    vararg routesToRunOn: Route,
    inactiveFlow: Flow<T> = emptyFlow(),
    flowProvider: () -> Flow<T>,
): Flow<T> =
    primaryRoute
        .map { route ->
            route != null &&
                routesToRunOn.any { expected -> isRouteActive(parentResolver, expected, route) }
        }
        .distinctUntilChanged()
        .flatMapLatest { isActive -> if (isActive) flowProvider() else inactiveFlow }

/**
 * Helper to check if [expected] route is active, either directly or as a parent of [current] route.
 */
private fun isRouteActive(
    parentResolver: ((KClass<out Route>) -> KClass<out Route>?)?,
    expected: Route,
    current: Route,
): Boolean {
    if (expected.matchesSelectedRoute(current)) return true

    var parentClass = parentResolver?.invoke(current::class)
    while (parentClass != null) {
        if (parentClass == expected::class) {
            return true
        }
        val nextParent = parentResolver?.invoke(parentClass)
        if (nextParent == parentClass) break // avoid infinite loop
        parentClass = nextParent
    }
    return false
}
