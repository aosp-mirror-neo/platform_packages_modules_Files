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
class ObtainViewModelDetectorTest : LintDetectorTest() {

    override fun getDetector(): Detector = ObtainViewModelDetector()

    override fun getIssues(): List<Issue> = listOf(ObtainViewModelDetector.ISSUE)

    private fun filesappLint(): TestLintTask {
        return lint().allowMissingSdk().testModes(TestMode.DEFAULT)
    }

    @Test
    fun testHiltViewModelUsage_fromLifecycle_reportsError() {
        filesappLint()
            .files(
                HILT_LIFECYCLE_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

                fun Test() {
                    val vm = hiltViewModel()
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:5: Error: Use obtainViewModel() instead of hiltViewModel() [ObtainViewModelUsage]
                    val vm = hiltViewModel()
                             ~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testHiltViewModelUsage_fromNavigation_reportsError() {
        filesappLint()
            .files(
                HILT_NAVIGATION_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.hilt.navigation.compose.hiltViewModel

                fun Test() {
                    val vm = hiltViewModel()
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/test.kt:5: Error: Use obtainViewModel() instead of hiltViewModel() [ObtainViewModelUsage]
                    val vm = hiltViewModel()
                             ~~~~~~~~~~~~~~~
                1 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testHiltViewModelUsage_inViewModelHelpers_doesNotReportError() {
        filesappLint()
            .files(
                HILT_LIFECYCLE_STUB,
                kotlin(
                        "src/com/android/filesapp/clients/shared/ui/ViewModelHelpers.kt",
                        """
                package com.android.filesapp.clients.shared.ui
                import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

                fun obtainViewModel() {
                    val vm = hiltViewModel()
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expectClean()
    }

    @Test
    fun testOtherMethod_doesNotReportError() {
        filesappLint()
            .files(
                kotlin(
                        """
                package test.pkg

                fun Test() {
                    val vm = otherMethod()
                }
                fun otherMethod() {}
                """
                    )
                    .indented()
            )
            .run()
            .expectClean()
    }

    @Test
    fun testQuickFix() {
        filesappLint()
            .files(
                HILT_LIFECYCLE_STUB,
                kotlin(
                        """
                package test.pkg
                import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

                fun Test() {
                    val vm = hiltViewModel()
                }
                """
                    )
                    .indented(),
            )
            .run()
            .expectFixDiffs(
                """
                Fix for src/test/pkg/test.kt line 5: Replace with obtainViewModel:
                @@ -2,0 +3 @@
                +import com.android.filesapp.clients.shared.ui.obtainViewModel
                @@ -5 +6 @@
                -    val vm = hiltViewModel()
                +    val vm = obtainViewModel()
                """
                    .trimIndent()
            )
    }

    companion object {
        private val HILT_LIFECYCLE_STUB =
            kotlin(
                    "src/androidx/hilt/lifecycle/viewmodel/compose/HiltViewModel.kt",
                    "package androidx.hilt.lifecycle.viewmodel.compose\nfun hiltViewModel(): Any = Any()\n",
                )
                .indented()

        private val HILT_NAVIGATION_STUB =
            kotlin(
                    "src/androidx/hilt/navigation/compose/HiltViewModel.kt",
                    "package androidx.hilt.navigation.compose\nfun hiltViewModel(): Any = Any()\n",
                )
                .indented()
    }
}
