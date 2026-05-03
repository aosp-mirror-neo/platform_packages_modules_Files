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

package com.android.filesapp.clients.shared.plugin

import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import dagger.Lazy

/**
 * A specification for a [Plugin] that allows for lazy instantiation.
 *
 * By wrapping the Hilt [Lazy] instance and providing a lambda for [isEnabled], the [PluginManager]
 * can evaluate whether a plugin should be active for the current session before instantiating the
 * actual plugin class, ensuring lean process startup.
 *
 * @property id Unique identifier for the plugin.
 * @property isEnabled Lambda that determines if the plugin is enabled for the given configuration.
 *   This lambda should be side-effect free and lightweight (e.g., only reading from
 *   [RuntimeConfiguration] or compiled flags), and it must never block or perform heavy operations.
 * @property lazyPlugin The Hilt lazy instance for the plugin.
 */
data class PluginSpec(
    val id: String,
    val isEnabled: (RuntimeConfiguration) -> Boolean,
    private val lazyPlugin: Lazy<out Plugin>,
) {
    /**
     * The instantiated [Plugin] instance. Accessing this property will trigger instantiation if it
     * hasn't occurred yet, memoizing the result natively via Dagger.
     */
    val plugin: Plugin
        get() = lazyPlugin.get()
}
