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

package com.android.filesapp.clients.core

import com.android.filesapp.clients.plugins.delete.DeletePlugin
import com.android.filesapp.clients.plugins.directory.DirectoryPlugin
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverPlugin
import com.android.filesapp.clients.plugins.preview.PreviewPlugin
import com.android.filesapp.clients.plugins.recents.RecentsPlugin
import com.android.filesapp.clients.plugins.roots.RootsPlugin
import com.android.filesapp.clients.plugins.search.SearchPlugin
import com.android.filesapp.clients.plugins.selectiontitle.SelectionTitlePlugin
import com.android.filesapp.clients.plugins.userswitch.UserSwitchPlugin
import com.android.filesapp.clients.shared.configuration.isManager
import com.android.filesapp.clients.shared.configuration.isManagerOrPicker
import com.android.filesapp.clients.shared.configuration.isPicker
import com.android.filesapp.clients.shared.plugin.PluginSpec
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.multibindings.IntoSet
import javax.inject.Qualifier

/**
 * Qualifier for the set of all registered plugins.
 *
 * Usage of this annotation is restricted to [PluginsModule] to maintain a single source of truth
 * for plugin registration.
 */
@Qualifier @Retention(AnnotationRetention.RUNTIME) annotation class PluginRegistry

/**
 * Central Hilt Module that serves as the single registration surface for all feature plugins.
 *
 * Plugins are registered into a Set using Hilt Set Multibindings. Each plugin contributes a
 * [PluginSpec] which carries the plugin's ID, its `dagger.Lazy` instance, and a lambda defining its
 * session runtime constraints (enablement logic).
 */
@Module
@InstallIn(ActivityRetainedComponent::class)
object PluginsModule {

    /** Provides the [PluginSpec] for the [DeletePlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideDeletePluginSpec(lazyPlugin: Lazy<DeletePlugin>): PluginSpec =
        PluginSpec(id = "delete_plugin", isEnabled = { it.isManager }, lazyPlugin = lazyPlugin)

    /** Provides the [PluginSpec] for the [DirectoryPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideDirectoryPluginSpec(lazyPlugin: Lazy<DirectoryPlugin>): PluginSpec =
        PluginSpec(
            id = "directory_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [PickerSaverPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun providePickerSaverPluginSpec(lazyPlugin: Lazy<PickerSaverPlugin>): PluginSpec =
        PluginSpec(id = "picker_saver_plugin", isEnabled = { it.isPicker }, lazyPlugin = lazyPlugin)

    /** Provides the [PluginSpec] for the [PreviewPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun providePreviewPluginSpec(lazyPlugin: Lazy<PreviewPlugin>): PluginSpec =
        PluginSpec(
            id = "preview_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [RecentsPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideRecentsPluginSpec(lazyPlugin: Lazy<RecentsPlugin>): PluginSpec =
        PluginSpec(
            id = "recents_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [RootsPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideRootsPluginSpec(lazyPlugin: Lazy<RootsPlugin>): PluginSpec =
        PluginSpec(
            id = "roots_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [SelectionTitlePlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideSelectionTitlePluginSpec(lazyPlugin: Lazy<SelectionTitlePlugin>): PluginSpec =
        PluginSpec(
            id = "selection_title_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [SearchPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideSearchPluginSpec(lazyPlugin: Lazy<SearchPlugin>): PluginSpec =
        PluginSpec(
            id = "search_plugin",
            isEnabled = { it.isManagerOrPicker },
            lazyPlugin = lazyPlugin,
        )

    /** Provides the [PluginSpec] for the [UserSwitchPlugin]. */
    @Provides
    @IntoSet
    @PluginRegistry
    fun provideUserSwitchPluginSpec(lazyPlugin: Lazy<UserSwitchPlugin>): PluginSpec =
        PluginSpec(id = "user_switch_plugin", isEnabled = { it.isPicker }, lazyPlugin = lazyPlugin)
}
