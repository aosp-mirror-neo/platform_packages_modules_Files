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

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

/**
 * An interface that defines the navigation capabilities available to plugins and other consumers.
 * This abstracts away the underlying navigation implementation (e.g., Jetpack Navigation) to allow
 * for easier testing and mocking.
 */
interface Navigator {
    /**
     * A [StateFlow] representing the current route path.
     *
     * Using [StateFlow] instead of a cold [Flow] ensures that consumers always have access to the
     * latest state immediately upon subscription, which is particularly useful for Compose's
     * 'collectAsState' without needing to provide an explicit initial value.
     */
    val currentRoute: StateFlow<Route?>

    /**
     * Navigates to the specified [Route].
     *
     * @param route The destination route to navigate to.
     */
    fun navigate(route: Route)
}

/** A [CompositionLocal] used to provide the [Navigator] throughout the Compose tree. */
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }
