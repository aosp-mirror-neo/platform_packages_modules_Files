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

package com.android.filesapp.clients.shared.plugin

import androidx.compose.runtime.Composable
import com.android.filesapp.clients.shared.navigation.Route
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

/**
 * Represents a single piece of UI content produced by a [Plugin].
 *
 * In some cases, plugins can generate multiple pieces of UI. This class allows for each distinct
 * piece of UI to have its own priority order and stable identity. The id property acts as a unique
 * key for this content and is used by Compose to maintain state across recompositions. It is
 * critical that this id remains stable; changing it will cause the UI to lose state such as scroll
 * position or text input. The priority determines the sort order when multiple plugins contribute
 * to the same slot.
 */
data class PluginContent(val id: String, val priority: Order, val content: @Composable () -> Unit)

/**
 * Registration for a [SingleSlot].
 *
 * This binds a specific [SingleSlot] type to a lambda that produces [PluginContent]. An optional
 * [supportedRoutes] set can be provided to restrict the visibility of this content to specific
 * routes. If null, it is visible on all routes.
 */
data class SlotRegistration(
    val type: SingleSlot,
    val supportedRoutes: Set<KClass<out Route>>? = null,
    val content: () -> PluginContent?,
)

/**
 * Registration for a [MultiSlot].
 *
 * Similar to [SlotRegistration], this binds a [MultiSlot] type to a lambda. The lambda returns a
 * [Flow] of [PluginContent] lists, allowing the plugin to provide multiple items to be rendered
 * e.g. in roots list. An optional [supportedRoutes] set can be provided to restrict the visibility
 * of this content to specific routes. If null, it is visible on all routes.
 */
data class MultiSlotRegistration(
    val type: MultiSlot,
    val supportedRoutes: Set<KClass<out Route>>? = null,
    val produceContent: () -> Flow<List<PluginContent>>,
)

/**
 * A plugin is a piece of code that can produce UI. Plugins register for Slots that are available in
 * the Compose tree.
 *
 * Plugins can register for two types of slots. Single slots are used when the plugin will always
 * produce a single piece of UI, such as a specific button. Multi slots are used when the plugin
 * produces a collection of items, such as a list of folders, and are expected to return a [Flow] of
 * items that will be combined with content from other plugins.
 */
interface Plugin {
    /** Unique identifier for debugging and registry purposes. */
    val id: String

    /**
     * Returns true if this plugin is enabled. Checks here should be fast, such as checking a
     * feature flag or device configuration.
     */
    val isEnabled: Boolean
        get() = true

    /** List of registrations for single slots. */
    val slotRegistrations: List<SlotRegistration>
        get() = emptyList()

    /** List of registrations for multi slots. */
    val multiSlotRegistrations: List<MultiSlotRegistration>
        get() = emptyList()
}

/** An interface for rendering plugin content into slots. */
interface SlotRenderer {
    /**
     * Retrieves all the plugins that support a given [SingleSlot] and renders the content. When
     * many plugins return content for a slot, the priority and max items feature will be used to
     * determine which content to return and in what order to render.
     */
    @Composable fun contentForSlot(slot: SingleSlot, maxItems: Int, currentRoute: Route? = null)

    /**
     * Retrieves all the plugins that support a given [MultiSlot] and returns a list of composables
     * that renders for the content. When many plugins return content for a slot, the priority and
     * max items feature will be used to determine which content to return and in what order to
     * render.
     */
    @Composable
    fun generateContentForSlot(
        slot: MultiSlot,
        maxItems: Int,
        currentRoute: Route? = null,
    ): List<PluginContent>
}
