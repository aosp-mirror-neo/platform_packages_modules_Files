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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.android.filesapp.shared.ItemId
import kotlinx.serialization.Serializable

private const val TAG = "Route"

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

    @Serializable data object Recents : Route

    @Serializable
    data class Directory(val source: String, val internalId: String, val userId: Int) : Route {
        /** Reconstructs an [ItemId] from the flattened route fields. */
        val itemId: ItemId
            get() = ItemId(source, internalId, userId)

        override fun matchesSelectedRoute(selectedRoute: Route?): Boolean {
            if (selectedRoute !is Directory) return false
            // Match on source and internalId (ignore userId for selection matching)
            return source == selectedRoute.source && internalId == selectedRoute.internalId
        }
    }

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
        fun from(entry: NavBackStackEntry?): Route? {
            try {
                val dest = entry?.destination ?: return null
                return when {
                    dest.hasRoute<Home>() -> entry?.toRoute<Home>()
                    dest.hasRoute<Directory>() -> entry?.toRoute<Directory>()
                    dest.hasRoute<Recents>() -> entry?.toRoute<Recents>()
                    else -> {
                        Log.wtf(TAG, "Could not match ${dest.route} to any known routes.")
                        null
                    }
                }
            } catch (e: Exception) {
                Log.wtf(TAG, "Could not parse the route from $entry")
                return null
            }
        }
    }
}
