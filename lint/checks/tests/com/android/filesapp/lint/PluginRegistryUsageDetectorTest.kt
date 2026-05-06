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

package com.android.filesapp.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.checks.infrastructure.TestFiles.java
import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintTask
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class PluginRegistryUsageDetectorTest : LintDetectorTest() {

    override fun getDetector(): Detector = PluginRegistryUsageDetector()

    override fun getIssues(): List<Issue> =
        listOf(
            PluginRegistryUsageDetector.REGISTRY_USAGE_ISSUE,
            PluginRegistryUsageDetector.SPEC_REGISTRATION_ISSUE,
        )

    private fun filesappLint(): TestLintTask {
        return lint().allowMissingSdk().testModes(TestMode.DEFAULT)
    }

    @Test
    fun testPluginRegistryUsage_inExternalFile_reportsError() {
        filesappLint()
            .files(
                PLUGIN_REGISTRY_STUB,
                kotlin(
                    "src/test/pkg/test.kt",
                    """
                    package test.pkg
                    import com.android.filesapp.clients.core.PluginRegistry

                    @PluginRegistry
                    fun test() {}
                    """
                        .trimIndent(),
                ),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:4: Error: The @PluginRegistry annotation should only be used in the central PluginsModule.kt for registration or PluginManager.kt for injection. [PluginRegistryUsage]
                @PluginRegistry
                ~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testPluginSpecRegistration_outsidePluginsModule_reportsError() {
        filesappLint()
            .files(
                DAGGER_PROVIDES_STUB,
                DAGGER_INTO_SET_STUB,
                PLUGIN_SPEC_STUB,
                kotlin(
                    "src/test/pkg/MyModule.kt",
                    """
                    package test.pkg
                    import dagger.Provides
                    import dagger.multibindings.IntoSet
                    import com.android.filesapp.clients.shared.plugin.PluginSpec

                    class MyModule {
                        @Provides
                        @IntoSet
                        fun providePlugin(): PluginSpec = TODO()
                    }
                    """
                        .trimIndent(),
                ),
            )
            .run()
            .expect(
                """
                src/test/pkg/MyModule.kt:7: Error: Plugins must be registered in the central PluginsModule.kt by returning PluginSpec and using @PluginRegistry. [PluginSpecRegistration]
                    @Provides
                    ~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testAllowedUsage_inPluginManager_doesNotReportError() {
        filesappLint()
            .files(
                INJECT_STUB,
                PLUGIN_REGISTRY_STUB,
                PLUGIN_SPEC_STUB,
                kotlin(
                    "src/com/android/filesapp/clients/core/PluginManager.kt",
                    """
                    package com.android.filesapp.clients.core
                    import com.android.filesapp.clients.shared.plugin.PluginSpec
                    import javax.inject.Inject

                    class PluginManager @Inject constructor(
                        @PluginRegistry val plugins: Set<PluginSpec>
                    )
                    """
                        .trimIndent(),
                ),
            )
            .run()
            .expectClean()
    }

    @Test
    fun testAllowedUsage_doesNotReportError() {
        filesappLint()
            .files(
                PLUGIN_REGISTRY_STUB,
                DAGGER_PROVIDES_STUB,
                DAGGER_INTO_SET_STUB,
                PLUGIN_SPEC_STUB,
                kotlin(
                    "src/com/android/filesapp/clients/core/PluginsModule.kt",
                    """
                    package com.android.filesapp.clients.core
                    import com.android.filesapp.clients.shared.plugin.PluginSpec
                    import dagger.Provides
                    import dagger.multibindings.IntoSet

                    object PluginsModule {
                        @Provides
                        @IntoSet
                        @PluginRegistry
                        fun providePlugin(): PluginSpec = TODO()
                    }
                    """
                        .trimIndent(),
                ),
            )
            .run()
            .expectClean()
    }

    companion object {
        private val INJECT_STUB =
            java(
                "src/javax/inject/Inject.java",
                """
                package javax.inject;
                public @interface Inject {}
                """
                    .trimIndent(),
            )

        private val PLUGIN_REGISTRY_STUB =
            java(
                "src/com/android/filesapp/clients/core/PluginRegistry.java",
                """
                package com.android.filesapp.clients.core;
                public @interface PluginRegistry {}
                """
                    .trimIndent(),
            )

        private val PLUGIN_SPEC_STUB =
            java(
                "src/com/android/filesapp/clients/shared/plugin/PluginSpec.java",
                """
                package com.android.filesapp.clients.shared.plugin;
                public class PluginSpec {}
                """
                    .trimIndent(),
            )

        private val DAGGER_PROVIDES_STUB =
            java(
                "src/dagger/Provides.java",
                """
                package dagger;
                public @interface Provides {}
                """
                    .trimIndent(),
            )

        private val DAGGER_INTO_SET_STUB =
            java(
                "src/dagger/multibindings/IntoSet.java",
                """
                package dagger.multibindings;
                public @interface IntoSet {}
                """
                    .trimIndent(),
            )
    }
}
