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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import com.android.filesapp.clients.shared.ActivityMain
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A [CompositionLocal] used to provide the [Navigator] throughout the Compose tree. */
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }

/**
 * A class responsible for coordinating navigation and exposing the current route state.
 *
 * It holds the current route state and directly manages a [NavController] to perform navigation. By
 * being scoped to the activity's lifecycle (via [ActivityRetainedScoped]), it can be injected into
 * other injectable classes (such as ViewModels, regardless of their scope) and survives
 * configuration changes.
 *
 * The UI layer must bind its [NavController] to this instance by calling [Navigator.bindNavigator]
 * from within a Composable.
 */
@ActivityRetainedScoped
class Navigator @Inject constructor(@param:ActivityMain private val scope: CoroutineScope) {

    private val _currentRoute = MutableStateFlow<Route?>(null)

    /**
     * A [StateFlow] representing the current primary route path.
     *
     * This flow filters out [DialogRoute]s to ensure that background UI slots remain stable while a
     * dialog is being shown.
     */
    val currentRoute: StateFlow<Route?> = _currentRoute.asStateFlow()

    private val _activeRoute = MutableStateFlow<Route?>(null)

    /**
     * A [StateFlow] representing the currently active route path, including [DialogRoute]s.
     *
     * Unlike [currentRoute], this flow updates even when a dialog is shown, allowing dialog-aware
     * logic (like resolving dialog content) to function correctly.
     */
    val activeRoute: StateFlow<Route?> = _activeRoute.asStateFlow()

    private var navController: NavController? = null
    private var syncJob: Job? = null

    /**
     * Binds the [NavController] to the Navigator. This should be called by the UI layer (e.g.,
     * inside a DisposableEffect).
     */
    internal fun bind(
        navController: NavController,
        coroutineScope: CoroutineScope,
        routes: Set<KClass<out Route>>,
    ) {
        this.navController = navController
        syncJob?.cancel()
        syncJob =
            coroutineScope.launch {
                navController.currentBackStackEntryFlow.collect { entry ->
                    val nextRoute = Route.from(entry, routes)
                    _activeRoute.value = nextRoute

                    // Dialogs are typically scrim overlays on top of the current route. If we were
                    // to update the currentRoute state when a dialog is shown, it would cause the
                    // background content (which is route-aware) to change or disappear.
                    //
                    // By filtering out dialog routes, we ensure the background slots remain on the
                    // previous route while the dialog is visible. This allows the backstack to stay
                    // intact (e.g., back swipe works) while the underlying UI stays consistent.
                    if (nextRoute !is DialogRoute) {
                        _currentRoute.value = nextRoute
                    }
                }
            }
    }

    /** Unbinds the [NavController] to prevent memory leaks. */
    internal fun unbind() {
        this.navController = null
        syncJob?.cancel()
        syncJob = null
    }

    /**
     * Navigates to the specified [Route].
     *
     * @param route The destination route to navigate to.
     * @param builder Optional [NavOptionsBuilder] to configure the navigation.
     */
    fun navigate(route: Route, builder: NavOptionsBuilder.() -> Unit = {}) {
        // Navigation commands must be executed on the main dispatcher to ensure consistency with
        // the NavController's internal state.
        scope.launch { navController?.navigate(route, builder) }
    }

    /** Navigates back in the navigation stack. */
    fun navigateUp() {
        // Navigation commands must be executed on the main dispatcher to ensure consistency with
        // the NavController's internal state.
        scope.launch { navController?.navigateUp() }
    }

    companion object {
        /**
         * Binds the provided [NavController] to the given [Navigator] for the lifetime of this
         * Composable. This enables the [Navigator] to observe the current route and execute
         * navigation commands.
         *
         * @param navController The Jetpack Navigation controller.
         * @param navigator The application's navigation coordinator.
         * @param routes The set of all routes supported by the application.
         */
        @Composable
        fun bindNavigator(
            navController: NavController,
            navigator: Navigator,
            routes: Set<KClass<out Route>>,
        ) {
            val scope = rememberCoroutineScope()
            DisposableEffect(navController, navigator, routes) {
                navigator.bind(navController, scope, routes)
                onDispose { navigator.unbind() }
            }
        }
    }
}
