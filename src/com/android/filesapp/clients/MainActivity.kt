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

package com.android.filesapp.clients

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.core.shell.FilesScreen
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.plugins.directory.DirectoryPlugin
import com.android.filesapp.clients.plugins.homepage.HomepagePlugin
import com.android.filesapp.clients.plugins.recents.RecentsPlugin
import com.android.filesapp.clients.plugins.roots.RootsPlugin
import com.android.filesapp.clients.plugins.selectiontitle.SelectionTitlePlugin
import com.android.filesapp.clients.plugins.suggestedfiles.SuggestedFilesPlugin
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Provider

/**
 * The main entry point for the Files application.
 *
 * This Activity serves as the host for the Compose UI content. Its primary responsibility is to
 * initialize the dependency injection graph via Hilt and bootstrap the application shell.
 */
@AndroidEntryPoint(ComponentActivity::class)
class MainActivity : Hilt_MainActivity() {

    /** Frontend plugins for various UI features. */
    @Inject lateinit var rootsPlugin: Provider<RootsPlugin>
    @Inject lateinit var selectionTitlePlugin: Provider<SelectionTitlePlugin>
    @Inject lateinit var directoryPlugin: Provider<DirectoryPlugin>
    @Inject lateinit var recentsPlugin: Provider<RecentsPlugin>
    @Inject lateinit var homepagePlugin: Provider<HomepagePlugin>
    @Inject lateinit var suggestedFilesPlugin: Provider<SuggestedFilesPlugin>

    /** For managing the lifetime of the local bound service. */
    @Inject lateinit var localServiceConnector: LocalServiceConnector

    /** Shared selection state provider. */
    @Inject lateinit var selection: Selection<Item>

    /** The central manager for all UI plugins. */
    private val pluginManager: PluginManager by lazy {
        PluginManager(
            setOf(
                rootsPlugin.get(),
                selectionTitlePlugin.get(),
                directoryPlugin.get(),
                recentsPlugin.get(),
                homepagePlugin.get(),
                suggestedFilesPlugin.get(),
            )
        )
    }

    override fun onStart() {
        super.onStart()
        localServiceConnector.bind()
    }

    override fun onStop() {
        super.onStop()
        localServiceConnector.unbind()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides pluginManager,
                LocalSelection provides selection,
            ) {
                FilesTheme { FilesScreen(pluginManager) }
            }
        }
    }
}
