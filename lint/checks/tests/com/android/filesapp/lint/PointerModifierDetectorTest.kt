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
import com.android.tools.lint.checks.infrastructure.TestLintTask
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class PointerModifierDetectorTest : LintDetectorTest() {

    override fun getDetector(): Detector = PointerModifierDetector()

    override fun getIssues(): List<Issue> = listOf(PointerModifierDetector.ISSUE)

    private fun filesappLint(): TestLintTask {
        return lint().allowMissingSdk().testModes(TestMode.DEFAULT)
    }

    @Test
    fun testClickableUsage_reportsError() {
        filesappLint()
            .files(
                MODIFIER_STUB,
                COMPOSE_FOUNDATION_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.compose.ui.Modifier
                import androidx.compose.foundation.clickable

                fun Test() {
                    val m = Modifier.clickable { }
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:6: Error: Use pointerGestures() instead of clickable() to ensure consistent mouse and touch interaction semantics. [PointerModifierUsage]
                    val m = Modifier.clickable { }
                            ~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testPointerInputUsage_blockedByDefault_reportsError() {
        filesappLint()
            .files(
                MODIFIER_STUB,
                COMPOSE_POINTER_INPUT_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.input.pointer.pointerInput

                fun NormalMethod() {
                    val m = Modifier.pointerInput(Unit) { }
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:6: Error: Use pointerGestures() instead of pointerInput(). [PointerModifierUsage]
                    val m = Modifier.pointerInput(Unit) { }
                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testClickableUsage_androidPlatform_reportsError() {
        filesappLint()
            .files(
                MODIFIER_STUB,
                COMPOSE_FOUNDATION_ANDROID_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.compose.ui.Modifier
                import androidx.compose.foundation.clickable

                fun Test() {
                    val m = Modifier.clickable { }
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:6: Error: Use pointerGestures() instead of clickable() to ensure consistent mouse and touch interaction semantics. [PointerModifierUsage]
                    val m = Modifier.clickable { }
                            ~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testClickableUsage_mangledName_reportsError() {
        // Simulates how Kotlin mangles names for internal implementation details or inline classes.
        filesappLint()
            .files(
                MODIFIER_STUB,
                kotlin(
                        "src/androidx/compose/foundation/Clickable.kt",
                        """
                package androidx.compose.foundation
                import androidx.compose.ui.Modifier
                fun Modifier.`clickable-oSLSa3U`(onClick: () -> Unit): Modifier = this
                """,
                    )
                    .indented(),
                kotlin(
                        """
                package test.pkg
                import androidx.compose.ui.Modifier
                import androidx.compose.foundation.`clickable-oSLSa3U`

                fun Test() {
                    val m = Modifier.`clickable-oSLSa3U` { }
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:6: Error: Use pointerGestures() instead of clickable-oSLSa3U() to ensure consistent mouse and touch interaction semantics. [PointerModifierUsage]
                    val m = Modifier.`clickable-oSLSa3U` { }
                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testPointerModifierFile_isExempt() {
        filesappLint()
            .files(
                MODIFIER_STUB,
                COMPOSE_POINTER_INPUT_STUB,
                kotlin(
                        "src/com/android/filesapp/clients/shared/input/PointerModifier.kt",
                        """
                package com.android.filesapp.clients.shared.input
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.input.pointer.pointerInput

                fun internalImplementation() {
                    val m = Modifier.pointerInput(Unit) { }
                }
                """,
                    )
                    .indented(),
            )
            .run()
            .expectClean()
    }

    companion object {
        private val MODIFIER_STUB =
            kotlin(
                    """
                package androidx.compose.ui
                interface Modifier {
                    companion object : Modifier
                }
                """
                )
                .indented()

        private val COMPOSE_FOUNDATION_STUB =
            kotlin(
                    "src/androidx/compose/foundation/Clickable.kt",
                    """
                package androidx.compose.foundation
                import androidx.compose.ui.Modifier
                fun Modifier.clickable(onClick: () -> Unit): Modifier = this
                fun Modifier.combinedClickable(onClick: () -> Unit): Modifier = this
                """,
                )
                .indented()

        private val COMPOSE_FOUNDATION_ANDROID_STUB =
            kotlin(
                    "src/androidx/compose/foundation/Clickable_android.kt",
                    """
                package androidx.compose.foundation
                import androidx.compose.ui.Modifier
                fun Modifier.clickable(onClick: () -> Unit): Modifier = this
                """,
                )
                .indented()

        private val COMPOSE_POINTER_INPUT_STUB =
            kotlin(
                    "src/androidx/compose/ui/input/pointer/SuspendingPointerInputFilter.kt",
                    """
                package androidx.compose.ui.input.pointer
                import androidx.compose.ui.Modifier
                fun Modifier.pointerInput(key: Any?, block: suspend () -> Unit): Modifier = this
                """,
                )
                .indented()
    }
}
