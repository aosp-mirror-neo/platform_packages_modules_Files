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

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavType
import androidx.navigation.toRoute
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import kotlin.reflect.KClass
import kotlin.reflect.typeOf
import kotlinx.serialization.Serializable

private const val TAG = "Route"

/**
 * Custom [NavType] for [ItemId] to serialize and deserialize [ItemId] arguments.
 *
 * For route URI serialization ([serializeAsValue] and [parseValue]), it formats the ID as a
 * colon-separated string: `"<encodedSource>:<encodedInternalId>:<userId>"`. Because source names
 * (such as [DocumentsAuthority] authority names) and internal document IDs could potentially
 * contain literal colons (`:`) or slashes (`/`), both `source` and `internalId` are encoded using
 * [Uri.encode] when serializing and decoded using [Uri.decode] when parsing. This ensures colons in
 * authority names or IDs never collide with the colon delimiter or break URI path matching.
 */
private val itemIdNavType =
    object : NavType<ItemId>(isNullableAllowed = false) {
        override fun get(bundle: Bundle, key: String): ItemId? {
            return bundle.getParcelable(key, ItemId::class.java)
        }

        override fun parseValue(value: String): ItemId {
            val firstColon = value.indexOf(':')
            val lastColon = value.lastIndexOf(':')
            require(firstColon != -1 && lastColon != -1 && firstColon != lastColon) {
                "Invalid ItemId format: $value"
            }
            val sourceStr = Uri.decode(value.substring(0, firstColon))
            val internalId = Uri.decode(value.substring(firstColon + 1, lastColon))
            val userId = value.substring(lastColon + 1).toInt()
            return ItemId(DataSourceName(sourceStr), internalId, userId)
        }

        override fun put(bundle: Bundle, key: String, value: ItemId) {
            bundle.putParcelable(key, value)
        }

        override fun serializeAsValue(value: ItemId): String {
            val encodedSource = Uri.encode(value.source.value)
            val encodedInternalId = Uri.encode(value.internalId)
            return Uri.encode("$encodedSource:$encodedInternalId:${value.userId}")
        }
    }

val routeTypeMap = mapOf(typeOf<ItemId>() to itemIdNavType)

/**
 * Annotation used to define a route's parent in the navigation hierarchy.
 *
 * @param parent The route class that acts as the host/parent for this route.
 * @param isStartDestination Whether this route should be used as the start destination when the
 *   parent is used as a navigation graph. Only one Route should be true for any given parent.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class NavParent(val parent: KClass<out Route>, val isStartDestination: Boolean = false)

/** Returns the [NavParent] annotation for this route, if present. */
val KClass<out Route>.navParent: NavParent?
    get() = java.getAnnotation(NavParent::class.java)

/**
 * Route.* are route objects used across the app by plugins and compose navigation. They are
 * automatically serialised when used in [NavController.navigate] and deserialised in
 * [NavBackStackEntry.toRoute].
 */
@Serializable
sealed interface Route {

    /**
     * Custom route matching used by [SidebarItem]. By default it's full equality but subclasses can
     * implement custom logic to allow for deep link routes that all match the same [SidebarItem],
     * e.g. Directory matches on authority and rootId but ignores documentId.
     */
    fun matchesSelectedRoute(selectedRoute: Route?): Boolean {
        return this == selectedRoute
    }

    @Serializable data object Home : Route

    @NavParent(parent = Home::class) @Serializable data object Suggested : Route

    @NavParent(parent = Home::class, isStartDestination = true)
    @Serializable
    data object Browse : Route

    @Serializable data object Recents : Route

    @Serializable data object Search : Route

    @Serializable
    data class Directory(val itemId: ItemId) : Route {
        override fun matchesSelectedRoute(selectedRoute: Route?): Boolean {
            if (selectedRoute !is Directory) return false
            // Match on source and internalId (ignore userId for selection matching)
            return itemId.source == selectedRoute.itemId.source &&
                itemId.internalId == selectedRoute.itemId.internalId
        }
    }

    /** A parent [Route] used for testing hierarchical navigation logic. */
    @VisibleForTesting @Serializable data object TestParent : Route

    /** A child [Route] used for testing hierarchical navigation logic. */
    @NavParent(parent = TestParent::class, isStartDestination = true)
    @VisibleForTesting
    @Serializable
    data object TestChild : Route

    /**
     * A specialized [Route] that should be rendered as a dialog in the navigation graph.
     *
     * When a [DialogRoute] is registered by a plugin, the [FilesScreen] will register it using the
     * `dialog` DSL in the [NavHost], and render content from the [SingleSlot.DialogContent] slot.
     */
    @Serializable
    sealed interface DialogRoute : Route {

        @Serializable data object Delete : DialogRoute

        @Serializable data class ProfileUnavailable(val userId: Int) : DialogRoute

        /**
         * A [DialogRoute] used for testing navigation logic. Defined here to satisfy the sealed
         * interface constraint whilst keeping the navigation graph isolated.
         */
        @VisibleForTesting @Serializable data object TestDialogRoute : DialogRoute
    }

    /**
     * A specialized [Route] that should be rendered as a full-screen overlay in the navigation
     * graph.
     */
    @Serializable
    sealed interface OverlayRoute : Route {
        @Serializable data object Preview : OverlayRoute

        /**
         * An [OverlayRoute] used for testing navigation logic. Defined here to satisfy the sealed
         * interface constraint whilst keeping the navigation graph isolated.
         */
        @VisibleForTesting @Serializable data object TestOverlayRoute : OverlayRoute
    }

    /** [Route] used for testing cycle detection. */
    @NavParent(parent = RouteCycleB::class)
    @VisibleForTesting
    @Serializable
    data object RouteCycleA : Route

    /** [Route] used for testing cycle detection. */
    @NavParent(parent = RouteCycleA::class)
    @VisibleForTesting
    @Serializable
    data object RouteCycleB : Route

    companion object {
        /**
         * Resolves a [Route] from a [NavBackStackEntry].
         *
         * Why is this needed? [NavBackStackEntry.toRoute<T>] requires you to provide a [T] that has
         * the correct fields to match [NavDestination.arguments] but it doesn't verify [T] matches
         * the current route. e.g. with Recents selected, entry.toRoute<Home> would work because
         * both routes have no arguments.
         *
         * For normal use-cases (where NavGraph is doing the navigation) this is fine, but since we
         * use [NavBackStackEntry] to find the current route, we need to match [NavDestination] and
         * then use [NavBackStackEntry.toRoute<T>] with the correct [T].
         */
        fun from(entry: NavBackStackEntry?, routes: Set<KClass<out Route>>): Route? {
            try {
                val dest = entry?.destination ?: return null
                val kClass = routes.find { dest.hasRoute(it) } ?: return null
                return entry.toRoute(kClass)
            } catch (e: Exception) {
                Log.wtf(TAG, "Could not parse the route from $entry", e)
                return null
            }
        }
    }
}
