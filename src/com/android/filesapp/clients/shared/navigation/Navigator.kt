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
import com.android.filesapp.clients.shared.ActivityCoroutineScope
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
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
class Navigator
@Inject
constructor(@param:ActivityCoroutineScope private val scope: CoroutineScope) {

    private val _currentRoute = MutableStateFlow<Route?>(null)

    /**
     * A [StateFlow] representing the current route path.
     *
     * Using [StateFlow] instead of a cold [Flow] ensures that consumers always have access to the
     * latest state immediately upon subscription, which is particularly useful for Compose's
     * 'collectAsState' without needing to provide an explicit initial value.
     */
    val currentRoute: StateFlow<Route?> = _currentRoute.asStateFlow()

    private var navController: NavController? = null
    private var syncJob: Job? = null

    /**
     * Binds the [NavController] to the Navigator. This should be called by the UI layer (e.g.,
     * inside a DisposableEffect).
     */
    internal fun bind(navController: NavController, coroutineScope: CoroutineScope) {
        this.navController = navController
        syncJob?.cancel()
        syncJob =
            coroutineScope.launch {
                navController.currentBackStackEntryFlow.collect { entry ->
                    _currentRoute.value = Route.from(entry)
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
        // Use the injected activity scope to ensure navigation happens on the main thread.
        scope.launch { navController?.navigate(route, builder) }
    }

    companion object {
        /**
         * Binds the provided [NavController] to the given [Navigator] for the lifetime of this
         * Composable. This enables the [Navigator] to observe the current route and execute
         * navigation commands.
         *
         * @param navController The Jetpack Navigation controller.
         * @param navigator The application's navigation coordinator.
         */
        @Composable
        fun bindNavigator(navController: NavController, navigator: Navigator) {
            val scope = rememberCoroutineScope()
            DisposableEffect(navController, navigator) {
                navigator.bind(navController, scope)
                onDispose { navigator.unbind() }
            }
        }
    }
}
