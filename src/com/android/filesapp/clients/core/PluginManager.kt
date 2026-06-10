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

package com.android.filesapp.clients.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.plugin.SlotRenderer
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * The [PluginManager] is responsible for collating all the plugins registered in the system and is
 * responsible for rendering the UI for any given [Slot].
 */
@ActivityRetainedScoped
class PluginManager
@Inject
constructor(
    @param:PluginRegistry private val pluginSpecs: Set<PluginSpec>,
    private val session: Session,
) : SlotRenderer {

    private val enabledPlugins: List<Plugin> by lazy {
        // The RuntimeConfiguration (session.state) is immutable for the lifetime of the session.
        // We filter plugins once here to avoid instantiating (via it.plugin) any features that
        // are not relevant to the specific mode/view the application was started in.
        pluginSpecs.filter { it.isEnabled(session.state) }.map { it.plugin }
    }

    /** A registry of [SingleSlot] to the [SlotRegistration]s that support it. */
    private val singleSlotRegistry: Map<SingleSlot, List<SlotRegistration>> by lazy {
        enabledPlugins.flatMap { it.slotRegistrations }.groupBy { it.type }
    }

    /** A registry of [MultiSlot] to the [MultiSlotRegistration]s that support it. */
    private val multiSlotRegistry: Map<MultiSlot, List<MultiSlotRegistration>> by lazy {
        enabledPlugins.flatMap { it.multiSlotRegistrations }.groupBy { it.type }
    }

    /** A set of all routes that should be rendered as dialogs. */
    val dialogRoutes: Set<KClass<out Route>>
        get() = routeGraph.dialogs

    /** A set of all routes that are not dialogs. */
    val standaloneRoutes: Set<KClass<out Route>>
        get() = routeGraph.standalone

    /** A list of all routes that are supported by enabled plugins. */
    val routes: Set<KClass<out Route>>
        get() = routeGraph.allDiscovered

    /** A private container holding the computed routing graph. */
    private class RouteGraph(
        val allDiscovered: Set<KClass<out Route>>,
        val dialogs: Set<KClass<out Route>>,
        val standalone: Set<KClass<out Route>>,
    )

    private val routeGraph by lazy {
        val singleRoutes =
            singleSlotRegistry.values.asSequence().flatten().flatMap {
                it.supportedRoutes ?: emptySet()
            }
        val multiRoutes =
            multiSlotRegistry.values.asSequence().flatten().flatMap {
                it.supportedRoutes ?: emptySet()
            }

        val allDiscovered = (singleRoutes + multiRoutes).toSet()

        val dialogs = mutableSetOf<KClass<out Route>>()
        val standalone = mutableSetOf<KClass<out Route>>()

        allDiscovered.forEach { route ->
            if (Route.DialogRoute::class.java.isAssignableFrom(route.java)) {
                dialogs.add(route)
            } else {
                standalone.add(route)
            }
        }

        RouteGraph(allDiscovered, dialogs, standalone)
    }

    @Composable
    override fun contentForSlot(slot: SingleSlot, maxItems: Int, primaryRoute: Route?) {
        val registrations = singleSlotRegistry[slot] ?: return

        // Use derivedStateOf to ensure we only notify Compose if the FINAL sorted list actually
        // changes. This prevents the slot from flickering during route changes if the visible
        // plugins remain the same.
        val visibleItems by
            remember(registrations, primaryRoute, maxItems) {
                derivedStateOf {
                    registrations
                        .filter { isRouteSupported(it.supportedRoutes, primaryRoute) }
                        .mapNotNull { it.content() }
                        .sortedWith(compareBy<PluginContent> { it.priority }.thenBy { it.id })
                        .take(maxItems)
                }
            }

        visibleItems.forEach { item ->
            // Use key(item.id) to prevent the plugin from re-initializing if it stays in the slot
            // during a route change.
            key(item.id) { item.content() }
        }
    }

    @Composable
    override fun generateContentForSlot(
        slot: MultiSlot,
        maxItems: Int,
        primaryRoute: Route?,
    ): List<PluginContent> {
        val registrations =
            multiSlotRegistry[slot]?.filter { isRouteSupported(it.supportedRoutes, primaryRoute) }
                ?: return emptyList()

        val combinedFlow =
            remember(slot, registrations) {
                if (registrations.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(registrations.map { it.produceContent() }) { arrays ->
                        arrays.flatMap { it }
                    }
                }
            }

        val allItems by combinedFlow.collectAsStateWithLifecycle(initialValue = emptyList())

        // Apply derivedStateOf here so that callers of this function don't recompose unless the
        // resulting list is different.
        return remember(allItems, maxItems) {
                derivedStateOf {
                    allItems
                        .sortedWith(compareBy<PluginContent> { it.priority }.thenBy { it.id })
                        .take(maxItems)
                }
            }
            .value
    }

    /**
     * Helper to determine if a registration is active for the current route. Content is visible if
     * supportedRoutes is null (universal) or contains the current route.
     */
    private fun isRouteSupported(
        supportedRoutes: Set<KClass<out Route>>?,
        primaryRoute: Route?,
    ): Boolean {
        return supportedRoutes == null ||
            (primaryRoute != null && supportedRoutes.contains(primaryRoute::class))
    }
}
