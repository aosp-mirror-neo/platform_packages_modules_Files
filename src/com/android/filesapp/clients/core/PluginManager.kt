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

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.navParent
import com.android.filesapp.clients.shared.plugin.AdaptiveVisibility
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.plugin.SlotRenderer
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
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

    /** A set of all routes that should be rendered as full-screen overlays. */
    val overlayRoutes: Set<KClass<out Route>>
        get() = routeGraph.overlays

    /** A set of all routes that are not dialogs or overlays. */
    val standaloneRoutes: Set<KClass<out Route>>
        get() = routeGraph.standalone

    /** A list of all routes that are supported by enabled plugins. */
    val routes: Set<KClass<out Route>>
        get() = routeGraph.allDiscovered

    /** A list of all top-level routes (those without a parent). */
    val rootRoutes: List<KClass<out Route>>
        get() = routeGraph.rootRoutes

    /** A map of navigation graph routes to their ordered children. */
    val childrenByGraph: Map<KClass<out Route>, ChildrenRoutes>
        get() = routeGraph.childrenByGraph

    /** A map of child routes to their parent route classes. */
    val parentByChild: Map<KClass<out Route>, KClass<out Route>>
        get() = routeGraph.parentByChild

    private val routeGraph by lazy {
        // Identify all routes explicitly supported by enabled plugins.
        val directlySupported = buildSet {
            singleSlotRegistry.values.flatten().forEach { it.supportedRoutes?.let(::addAll) }
            multiSlotRegistry.values.flatten().forEach { it.supportedRoutes?.let(::addAll) }
        }

        // Build the hierarchy map and identify start destinations using @NavParent annotations.
        val parentByChildMap = mutableMapOf<KClass<out Route>, KClass<out Route>>()
        val startDestinations = mutableSetOf<KClass<out Route>>()

        directlySupported.forEach { route ->
            route.navParent?.let { navInfo ->
                parentByChildMap[route] = navInfo.parent
                if (navInfo.isStartDestination) startDestinations.add(route)
            }
        }

        // Filter for active routes by ensuring each route has a fully supported ancestry. A route
        // is active if it is root OR its parent is supported AND the parent is active.
        val activeCache = mutableMapOf<KClass<out Route>, Boolean>()
        fun isRouteActive(
            route: KClass<out Route>,
            visiting: Set<KClass<out Route>> = emptySet(),
        ): Boolean {
            if (route in visiting) return false
            return activeCache.getOrPut(route) {
                if (!directlySupported.contains(route)) {
                    false
                } else {
                    val parent = parentByChildMap[route]
                    if (parent == null) true else isRouteActive(parent, visiting + route)
                }
            }
        }

        val activeRoutes = directlySupported.filterTo(mutableSetOf()) { isRouteActive(it) }

        val parentByChild =
            parentByChildMap.filter { it.key in activeRoutes && it.value in activeRoutes }

        // Construct the routing graph structures in a single pass over active routes.
        val childrenByGraph = mutableMapOf<KClass<out Route>, MutableList<KClass<out Route>>>()
        val dialogs = mutableSetOf<KClass<out Route>>()
        val overlays = mutableSetOf<KClass<out Route>>()
        val standalone = mutableSetOf<KClass<out Route>>()
        val rootRoutes = mutableListOf<KClass<out Route>>()

        activeRoutes.forEach { route ->
            // Categorize Presentation
            if (Route.DialogRoute::class.java.isAssignableFrom(route.java)) {
                dialogs.add(route)
            } else if (Route.OverlayRoute::class.java.isAssignableFrom(route.java)) {
                overlays.add(route)
            } else {
                standalone.add(route)
            }

            // Categorize Hierarchy & Build relationships incrementally
            val parent = parentByChild[route]
            if (parent != null) {
                // Add this route to its parent's list of children in O(1) time
                childrenByGraph.getOrPut(parent) { mutableListOf() }.add(route)
            } else {
                // If it has no active parent, it's a root
                rootRoutes.add(route)
            }
        }

        // Finalize the navigation graphs and categorize routes with children as NavGraphs.
        val finalizedChildrenByGraph =
            childrenByGraph.mapValues { (_, children) ->
                // Sort children to ensure the start destination comes first
                val sortedChildren = children.sortedByDescending { startDestinations.contains(it) }
                ChildrenRoutes(startDestination = sortedChildren.first(), all = sortedChildren)
            }

        // If it acts as a parent, it is a NavGraph, so remove from standalone.
        // Mutate the set outside the functional transformation to follow idiomatic principles.
        standalone.removeAll(finalizedChildrenByGraph.keys)

        RouteGraph(
            allDiscovered = activeRoutes,
            dialogs = dialogs,
            overlays = overlays,
            standalone = standalone,
            rootRoutes = rootRoutes,
            childrenByGraph = finalizedChildrenByGraph,
            parentByChild = parentByChild,
        )
    }

    @Composable
    override fun contentForSlot(slot: SingleSlot, maxItems: Int, primaryRoute: Route?) {
        val adaptiveProperties = LocalAdaptiveProperties.current
        val registrations = singleSlotRegistry[slot] ?: return

        // Use derivedStateOf to ensure we only notify Compose if the FINAL sorted list actually
        // changes. This prevents the slot from flickering during route changes if the visible
        // plugins remain the same.
        val visibleItems by
            remember(
                registrations,
                primaryRoute,
                maxItems,
                adaptiveProperties.isDesktop,
                adaptiveProperties.windowSizeClass.widthSizeClass,
            ) {
                derivedStateOf {
                    registrations
                        .filter {
                            isVisibilityMet(
                                it.visibility,
                                adaptiveProperties.isDesktop,
                                adaptiveProperties.windowSizeClass.widthSizeClass,
                            ) && isRouteSupported(it.supportedRoutes, primaryRoute)
                        }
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
        val adaptiveProperties = LocalAdaptiveProperties.current
        val registrations =
            multiSlotRegistry[slot]?.filter {
                isRouteSupported(it.supportedRoutes, primaryRoute) &&
                    isVisibilityMet(
                        it.visibility,
                        adaptiveProperties.isDesktop,
                        adaptiveProperties.windowSizeClass.widthSizeClass,
                    )
            } ?: return emptyList()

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
     * A slot can register for visibility requirements based on the form-factor and environment they
     * are on. For example a search button might appear on an extended desktop view BUT not at all
     * on the mobile view nor on the smaller desktop layouts. To avoid having plugins register for
     * slots then return empty Composables, allow the registration to declare their visibility
     * properties.
     */
    private fun isVisibilityMet(
        visibility: AdaptiveVisibility,
        isDesktop: Boolean,
        widthSizeClass: WindowWidthSizeClass,
    ): Boolean {
        val isVisibleOnPlatform =
            when (visibility) {
                is AdaptiveVisibility.Always -> true
                is AdaptiveVisibility.DesktopOnly -> isDesktop
                is AdaptiveVisibility.MobileOnly -> !isDesktop
            }
        return isVisibleOnPlatform && visibility.widthSizeClasses.contains(widthSizeClass)
    }

    /**
     * Helper to determine if a registration is active for the current route. Content is visible if
     * supportedRoutes is null (universal) or contains the current route OR any of its parents.
     */
    private fun isRouteSupported(
        supportedRoutes: Set<KClass<out Route>>?,
        primaryRoute: Route?,
    ): Boolean {
        if (supportedRoutes == null) return true
        if (primaryRoute == null) return false

        // Walk the parent relationship identifying if the route should be visible when a child is
        // currently navigated to.
        var current: KClass<out Route>? = primaryRoute::class
        while (current != null) {
            if (supportedRoutes.contains(current)) return true
            current = routeGraph.parentByChild[current]
        }
        return false
    }
}
