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
class NavParentDetectorTest : LintDetectorTest() {

    override fun getDetector(): Detector = NavParentDetector()

    override fun getIssues(): List<Issue> = listOf(NavParentDetector.ISSUE)

    private fun filesappLint(): TestLintTask {
        return lint().allowMissingSdk().testModes(TestMode.DEFAULT)
    }

    @Test
    fun testSingleStartDestination_isClean() {
        filesappLint()
            .files(
                NAV_PARENT_STUB,
                kotlin(
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent
                import kotlin.reflect.KClass

                interface Route
                object Root : Route

                @NavParent(parent = Root::class, isStartDestination = true)
                object Child : Route
                """
                    )
                    .indented(),
            )
            .run()
            .expectClean()
    }

    @Test
    fun testMultipleStartDestinations_sameFile_reportsError() {
        filesappLint()
            .files(
                NAV_PARENT_STUB,
                kotlin(
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent

                interface Route
                object Root : Route

                @NavParent(parent = Root::class, isStartDestination = true)
                object Child1 : Route

                @NavParent(parent = Root::class, isStartDestination = true)
                object Child2 : Route
                """
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/Route.kt:7: Error: Parent test.pkg.Root has multiple start destinations defined: test.pkg.Child1, test.pkg.Child2. Each parent can have at most one start destination. [NavParentStartDestination]
                @NavParent(parent = Root::class, isStartDestination = true)
                ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                src/test/pkg/Route.kt:10: Error: Parent test.pkg.Root has multiple start destinations defined: test.pkg.Child1, test.pkg.Child2. Each parent can have at most one start destination. [NavParentStartDestination]
                @NavParent(parent = Root::class, isStartDestination = true)
                ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                2 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testMultipleStartDestinations_differentFiles_reportsError() {
        filesappLint()
            .files(
                NAV_PARENT_STUB,
                kotlin(
                        "src/test/pkg/Root.kt",
                        """
                package test.pkg
                interface Route
                object Root : Route
                """,
                    )
                    .indented(),
                kotlin(
                        "src/test/pkg/Child1.kt",
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent
                @NavParent(parent = Root::class, isStartDestination = true)
                object Child1 : Route
                """,
                    )
                    .indented(),
                kotlin(
                        "src/test/pkg/Child2.kt",
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent
                @NavParent(parent = Root::class, isStartDestination = true)
                object Child2 : Route
                """,
                    )
                    .indented(),
            )
            .run()
            .expect(
                """
                src/test/pkg/Child1.kt:3: Error: Parent test.pkg.Root has multiple start destinations defined: test.pkg.Child1, test.pkg.Child2. Each parent can have at most one start destination. [NavParentStartDestination]
                @NavParent(parent = Root::class, isStartDestination = true)
                ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                src/test/pkg/Child2.kt:3: Error: Parent test.pkg.Root has multiple start destinations defined: test.pkg.Child1, test.pkg.Child2. Each parent can have at most one start destination. [NavParentStartDestination]
                @NavParent(parent = Root::class, isStartDestination = true)
                ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                2 errors, 0 warnings
                """
                    .trimIndent()
            )
    }

    @Test
    fun testMultipleGraphs_isClean() {
        filesappLint()
            .files(
                NAV_PARENT_STUB,
                kotlin(
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent

                interface Route
                object Root1 : Route
                object Root2 : Route

                @NavParent(parent = Root1::class, isStartDestination = true)
                object Child1 : Route

                @NavParent(parent = Root2::class, isStartDestination = true)
                object Child2 : Route
                """
                    )
                    .indented(),
            )
            .run()
            .expectClean()
    }

    @Test
    fun testNoStartDestination_isClean() {
        filesappLint()
            .files(
                NAV_PARENT_STUB,
                kotlin(
                        """
                package test.pkg
                import com.android.filesapp.clients.shared.navigation.NavParent

                interface Route
                object Root : Route

                @NavParent(parent = Root::class)
                object Child1 : Route

                @NavParent(parent = Root::class, isStartDestination = false)
                object Child2 : Route
                """
                    )
                    .indented(),
            )
            .run()
            .expectClean()
    }

    companion object {
        private val NAV_PARENT_STUB =
            kotlin(
                    "src/com/android/filesapp/clients/shared/navigation/Route.kt",
                    """
                package com.android.filesapp.clients.shared.navigation
                import kotlin.reflect.KClass
                annotation class NavParent(val parent: KClass<*>, val isStartDestination: Boolean = false)
                """,
                )
                .indented()
    }
}
