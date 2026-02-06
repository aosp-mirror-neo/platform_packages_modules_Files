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

package com.android.filesapp.shared.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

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
     * The set of slots this plugin intends to populate. This enables [PluginManager] to collate
     * these at startup and avoid retrieving content for a [Plugin] that doesn't render content for
     * a slot it doesn't care about.
     */
    val supportedSlots: Set<Slot>

    /** Returns a single piece of UI for a given [SingleSlot]. */
    fun contentForSlot(slot: SingleSlot): PluginContent? = null

    /**
     * Returns a [Flow] of UI items for a given [MultiSlot]. The flow will emit a list of items to
     * render, allowing the plugin to reactively update the list based on underlying data changes.
     */
    fun produceContentForSlot(slot: MultiSlot): Flow<List<PluginContent>> = flowOf(emptyList())
}

/**
 * A factory for creating a [Plugin]. To register a plugin, you MUST use the
 * [PluginRegistrationFactory] to ensure that the [Plugin] is lazily created and ONLY when it is
 * enabled.
 */
interface PluginRegistrationFactory {
    /**
     * Returns true if this plugin is enabled. Checks here should be fast, such as checking a
     * feature flag or device configuration.
     */
    fun isEnabled(): Boolean

    /**
     * Creates a new instance of the [Plugin], iff [isEnabled] returns true. This avoids creating
     * plugins that haven't yet been enabled to preserve memory.
     */
    fun createPlugin(): Plugin
}

/**
 * The [PluginManager] is responsible for collating all the plugins registered in the system and is
 * responsible for rendering the UI for any given [Slot].
 *
 * Plugins register via [PluginRegistrationFactory] which is used to create the [Plugin] when it is
 * enabled and to determine if it is enabled or not. The [PluginManager] will lazily create and
 * cache plugins until the first time a slot is requested. This is to prevent plugins from being
 * created unless they are needed.
 *
 * To ensure plugins are only created when needed, the [PluginManager] maintains two internal
 * registries. The Static Registry maps [SingleSlot]s to the plugins that support them. The
 * Generator Registry maps [MultiSlot]s to the plugins that support them. These are collected at
 * startup to ensure efficient retrieval during rendering.
 *
 * The [PluginManager] is also responsible for sorting and truncating the list of items produced by
 * a generator slot to the required number of items to render.
 */
@Singleton
class PluginManager
@Inject
constructor(private val pluginFactories: List<PluginRegistrationFactory>) {

    private val enabledPlugins: List<Plugin> =
        pluginFactories.filter { it.isEnabled() }.map { it.createPlugin() }

    /**
     * A registry of [SingleSlot] to the [Plugin]s that support it. This is pre-computed at startup
     * to avoid needing to iterate the supportedSlots map for each slot lookup.
     */
    private val singleSlotRegistry: Map<SingleSlot, List<Plugin>> =
        enabledPlugins
            .flatMap { plugin ->
                plugin.supportedSlots.filterIsInstance<SingleSlot>().map { slot -> slot to plugin }
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

    /**
     * A registry of [MultiSlot] to the [Plugin]s that support it. This is pre-computed at startup
     * to avoid needing to iterate the supportedSlots map for each slot lookup.
     */
    private val multiSlotRegistry: Map<MultiSlot, List<Plugin>> =
        enabledPlugins
            .flatMap { plugin ->
                plugin.supportedSlots.filterIsInstance<MultiSlot>().map { slot -> slot to plugin }
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

    /**
     * Retrieves all the plugins that support a given [SingleSlot] and renders the content. When
     * many plugins return content for a slot, the priority and max items feature will be used to
     * determine which content to return and in what order to render.
     */
    @Composable
    fun contentForSlot(slot: SingleSlot, maxItems: Int = Int.MAX_VALUE) {
        val relevantPlugins = singleSlotRegistry[slot] ?: return

        val allCandidates = relevantPlugins.mapNotNull { plugin -> plugin.contentForSlot(slot) }

        // We remember the result of the sorting operation. Sorting is an O(N log N) operation, so
        // we only want to re-sort if the input list (allCandidates) changes or the maxItems
        // constraint changes. Without remember, this would sort on every frame.
        val visibleItems =
            remember(allCandidates, maxItems) {
                allCandidates
                    .sortedWith(compareByDescending<PluginContent> { it.priority }.thenBy { it.id })
                    .take(maxItems)
            }

        visibleItems.forEach { item -> item.content() }
    }

    /**
     * Retrieves all the plugins that support a given [MultiSlot] and returns a list of composables
     * that renders for the content. When many plugins return content for a slot, the priority and
     * max items feature will be used to determine which content to return and in what order to
     * render.
     */
    @Composable
    fun generateContentForSlot(
        slot: MultiSlot,
        maxItems: Int = Int.MAX_VALUE,
    ): List<PluginContent> {
        val relevantPlugins = multiSlotRegistry[slot] ?: return emptyList()

        // We remember the combined flow here to ensure the reactive pipeline is constructed only
        // once per slot. If we didn't use remember, a new Flow instance would be created on every
        // recomposition, which would reset the collection state.
        val combinedFlow =
            remember(slot) {
                if (relevantPlugins.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(relevantPlugins.map { it.produceContentForSlot(slot) }) { arrays ->
                        arrays.flatMap { it }
                    }
                }
            }

        val allItems by combinedFlow.collectAsStateWithLifecycle(initialValue = emptyList())

        // We remember the sorted list here to avoid expensive re-sorting on every recomposition.
        // We only want to re-run the sort logic when the underlying data (allItems) actually
        // changes.
        return remember(allItems, maxItems) {
            allItems
                .sortedWith(compareByDescending<PluginContent> { it.priority }.thenBy { it.id })
                .take(maxItems)
        }
    }
}
