/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.plugins.roots

import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginRegistrationFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import javax.inject.Provider
import javax.inject.Qualifier

/**
 * Qualifier annotation used to identify the Roots specific implementation of
 * [PluginRegistrationFactory].
 *
 * This is necessary because multiple modules contribute [PluginRegistrationFactory] bindings to the
 * dependency graph, and we need to differentiate them when constructing the explicit registry of
 * plugins in the main application configuration.
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class RootsPluginFactory

/**
 * Dependency injection module responsible for constructing the bridge between the internal
 * [RootsPlugin] implementation and the public [PluginRegistrationFactory] API.
 */
@Module
@InstallIn(ActivityRetainedComponent::class)
internal object RootsPluginFactoryModule {

    @Provides
    @RootsPluginFactory
    internal fun provideRootsPluginFactory(
        pluginProvider: Provider<RootsPlugin>
    ): PluginRegistrationFactory {
        return object : PluginRegistrationFactory {
            override fun isEnabled(): Boolean = true

            override fun createPlugin(): Plugin = pluginProvider.get()
        }
    }
}
