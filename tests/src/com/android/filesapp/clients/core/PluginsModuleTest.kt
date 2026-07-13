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

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.tests.FilesAppTestModule
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Integration tests for [PluginsModule] to verify that all feature plugins are correctly registered
 * via Hilt Set Multibindings and that their enablement rules are properly configured.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class PluginsModuleTest {

    @Module @InstallIn(SingletonComponent::class) class TestModule : FilesAppTestModule()

    @get:Rule val hiltRule = HiltAndroidRule(this)

    /** Entry point to access [ActivityRetainedComponent] bindings via [ActivityComponent]. */
    @EntryPoint
    @InstallIn(ActivityComponent::class)
    interface PluginsTestEntryPoint {
        /** Retrieves the set of all registered [PluginSpec]s. */
        @PluginRegistry fun getPluginSpecs(): Set<PluginSpec>
    }

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun pluginsModule_providesExpectedPlugins() {
        ActivityScenario.launch(HiltTestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val entryPoint = EntryPoints.get(activity, PluginsTestEntryPoint::class.java)
                val pluginSpecs = entryPoint.getPluginSpecs()

                val pluginIds = pluginSpecs.map { it.id }
                assertThat(pluginIds)
                    .containsExactly(
                        "delete_plugin",
                        "directory_plugin",
                        "picker_saver_plugin",
                        "preview_plugin",
                        "recents_plugin",
                        "roots_plugin",
                        "search_plugin",
                        "selection_title_plugin",
                        "user_switch_plugin",
                    )
            }
        }
    }

    @Test
    fun pluginsModule_userSwitchPlugin_enabledOnlyInPickers() {
        ActivityScenario.launch(HiltTestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val entryPoint = EntryPoints.get(activity, PluginsTestEntryPoint::class.java)
                val userSwitchSpec =
                    entryPoint.getPluginSpecs().first { it.id == "user_switch_plugin" }

                SessionType.entries.forEach { type ->
                    val config = RuntimeConfiguration(type = type)
                    val expectedEnabled =
                        type in
                            setOf(
                                SessionType.OpenDocument,
                                SessionType.CreateDocument,
                                SessionType.GetContent,
                                SessionType.OpenDocumentTree,
                            )
                    assertWithMessage(
                            "UserSwitchPlugin enablement status incorrect for SessionType $type"
                        )
                        .that(userSwitchSpec.isEnabled(config))
                        .isEqualTo(expectedEnabled)
                }
            }
        }
    }

    @Test
    fun pluginsModule_deletePlugin_enabledOnlyInManager() {
        ActivityScenario.launch(HiltTestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val entryPoint = EntryPoints.get(activity, PluginsTestEntryPoint::class.java)
                val deleteSpec = entryPoint.getPluginSpecs().first { it.id == "delete_plugin" }

                SessionType.entries.forEach { type ->
                    val config = RuntimeConfiguration(type = type)
                    val expectedEnabled = type == SessionType.Manager
                    assertWithMessage(
                            "DeletePlugin enablement status incorrect for SessionType $type"
                        )
                        .that(deleteSpec.isEnabled(config))
                        .isEqualTo(expectedEnabled)
                }
            }
        }
    }

    @Test
    fun pluginsModule_standardPlugins_enabledInManagerAndPickers_disabledInViewer() {
        ActivityScenario.launch(HiltTestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val entryPoint = EntryPoints.get(activity, PluginsTestEntryPoint::class.java)
                val specs = entryPoint.getPluginSpecs()

                val standardPluginIds =
                    setOf(
                        "directory_plugin",
                        "recents_plugin",
                        "roots_plugin",
                        "selection_title_plugin",
                    )

                val standardSpecs = specs.filter { it.id in standardPluginIds }
                assertThat(standardSpecs).hasSize(standardPluginIds.size)

                standardSpecs.forEach { spec ->
                    SessionType.entries.forEach { type ->
                        val config = RuntimeConfiguration(type = type)
                        val expectedEnabled = type != SessionType.Viewer
                        assertWithMessage(
                                "${spec.id} enablement status incorrect for SessionType $type"
                            )
                            .that(spec.isEnabled(config))
                            .isEqualTo(expectedEnabled)
                    }
                }
            }
        }
    }
}
