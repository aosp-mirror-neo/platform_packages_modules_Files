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

package com.android.filesapp

import android.util.Log
import com.android.filesapp.plugins.roots.RootsPluginFactory
import com.android.filesapp.plugins.selectiontitle.SelectionTitlePluginFactory
import com.android.filesapp.shared.plugin.PluginManager
import com.android.filesapp.shared.plugin.PluginRegistrationFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.scopes.ActivityRetainedScoped

@Module
@InstallIn(ActivityRetainedComponent::class)
class PluginModule {

    companion object {
        const val TAG = "PluginModule"
    }

    // Lazy backing property to ensure we only initialize once per Activity session
    private lateinit var pluginManager: PluginManager

    @Provides
    @ActivityRetainedScoped
    fun providePluginManager(
        @RootsPluginFactory rootsPluginFactory: PluginRegistrationFactory,
        @SelectionTitlePluginFactory selectionTitlePluginFactory: PluginRegistrationFactory,
    ): PluginManager {

        if (::pluginManager.isInitialized) {
            return pluginManager
        } else {
            Log.d(TAG, "Initializing PluginManager for the first time.")

            val pluginFactories = listOf(rootsPluginFactory, selectionTitlePluginFactory)

            pluginManager = PluginManager(pluginFactories)
            return pluginManager
        }
    }
}
