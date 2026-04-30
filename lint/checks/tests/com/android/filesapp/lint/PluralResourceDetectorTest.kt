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
import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintTask
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class PluralResourceDetectorTest : LintDetectorTest() {

    override fun getDetector(): Detector = PluralResourceDetector()

    override fun getIssues(): List<Issue> = listOf(PluralResourceDetector.ISSUE)

    private fun filesappLint(): TestLintTask {
        return lint().allowMissingSdk().testModes(TestMode.DEFAULT)
    }

    @Test
    fun testGetQuantityString_reportsError() {
        filesappLint()
            .files(
                RESOURCES_STUB,
                kotlin(
                        """
                package test.pkg
                import android.content.res.Resources

                fun Test(res: Resources) {
                    val s = res.getQuantityString(1, 1)
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:5: Error: Use icuMessageResource() instead of getQuantityString() [PluralResourceUsage]
                    val s = res.getQuantityString(1, 1)
                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testPluralStringResource_reportsError() {
        filesappLint()
            .files(
                COMPOSE_RESOURCES_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.compose.ui.res.pluralStringResource

                fun Test() {
                    val s = pluralStringResource(1, 1)
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:5: Error: Use icuMessageResource() instead of pluralStringResource() [PluralResourceUsage]
                    val s = pluralStringResource(1, 1)
                            ~~~~~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testGetQuantityText_reportsError() {
        filesappLint()
            .files(
                RESOURCES_STUB,
                kotlin(
                        """
                package test.pkg
                import android.content.res.Resources

                fun Test(res: Resources) {
                    val s = res.getQuantityText(1, 1)
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:5: Error: Use icuMessageResource() instead of getQuantityText() [PluralResourceUsage]
                    val s = res.getQuantityText(1, 1)
                            ~~~~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testClean_noPlurals() {
        filesappLint()
            .files(
                kotlin(
                        """
                package test.pkg

                fun Test() {
                    val s = "hello"
                }
                """
                    )
                    .indented()
            )
            .run()
            .expectClean()
    }

    companion object {
        private val COMPOSE_RESOURCES_STUB =
            kotlin(
                    "src/androidx/compose/ui/res/StringResources.kt",
                    """
                package androidx.compose.ui.res
                fun pluralStringResource(id: Int, count: Int): String = ""
                """,
                )
                .indented()

        private val RESOURCES_STUB =
            kotlin(
                    "src/android/content/res/Resources.kt",
                    """
                package android.content.res
                class Resources {
                    fun getQuantityString(id: Int, count: Int): String = ""
                    fun getQuantityText(id: Int, count: Int): CharSequence = ""
                }
                """,
                )
                .indented()
    }
}
