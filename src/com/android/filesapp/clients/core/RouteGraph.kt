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

package com.android.filesapp.clients.core

import com.android.filesapp.clients.shared.navigation.Route
import kotlin.reflect.KClass

/**
 * A wrapper class that explicitly identifies the [startDestination] for a given set of [all] child
 * routes.
 */
data class ChildrenRoutes(val startDestination: KClass<out Route>, val all: List<KClass<out Route>>)

/** A container holding the computed routing graph. */
internal class RouteGraph(
    val allDiscovered: Set<KClass<out Route>>,
    val dialogs: Set<KClass<out Route>>,
    val overlays: Set<KClass<out Route>>,
    val standalone: Set<KClass<out Route>>,
    val rootRoutes: List<KClass<out Route>>,
    val childrenByGraph: Map<KClass<out Route>, ChildrenRoutes>,
    val parentByChild: Map<KClass<out Route>, KClass<out Route>>,
)
