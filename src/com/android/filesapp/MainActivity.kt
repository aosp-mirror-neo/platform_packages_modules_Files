/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.android.filesapp.shell.FilesScreen
import com.android.filesapp.shared.plugin.LocalPluginManager
import com.android.filesapp.shared.plugin.PluginManager
import com.android.filesapp.shell.theme.FilesTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The main entry point for the Files application.
 *
 * This Activity serves as the host for the Compose UI content. Its primary responsibility is to
 * initialize the dependency injection graph via Hilt and bootstrap the application shell.
 */
@AndroidEntryPoint(ComponentActivity::class)
class MainActivity : Hilt_MainActivity() {

    /**
     * The central manager for all UI plugins.
     *
     * We inject this here rather than inside the Compose hierarchy because the [PluginManager] is
     * scoped to the Activity Lifecycle (via @ActivityRetainedScoped). It needs to survive
     * configuration changes (like rotation) but eventually be cleaned up when the Activity is
     * finished.
     */
    @Inject lateinit var pluginManager: PluginManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalPluginManager provides pluginManager) {
                FilesTheme { FilesScreen() }
            }
        }
    }
}
