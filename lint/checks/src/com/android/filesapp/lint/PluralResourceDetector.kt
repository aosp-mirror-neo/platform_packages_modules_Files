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

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression

/** Detector that flags usage of standard plural resources in favor of icuMessageResource. */
@Suppress("UnstableApiUsage")
class PluralResourceDetector : Detector(), SourceCodeScanner {

    override fun getApplicableMethodNames(): List<String> =
        listOf("getQuantityString", "getQuantityText", "pluralStringResource")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val evaluator = context.evaluator
        val methodName = method.name

        val isPluralResource =
            when (methodName) {
                "getQuantityString",
                "getQuantityText" ->
                    evaluator.isMemberInClass(method, "android.content.res.Resources")
                "pluralStringResource" -> evaluator.isMemberInClass(method, COMPOSE_RESOURCES)
                else -> false
            }

        if (isPluralResource) {
            context.report(
                ISSUE,
                node,
                context.getLocation(node),
                "Use `icuMessageResource()` instead of `$methodName()`",
            )
        }
    }

    companion object {
        private const val COMPOSE_RESOURCES = "androidx.compose.ui.res.StringResourcesKt"

        val ISSUE =
            Issue.create(
                id = "PluralResourceUsage",
                briefDescription = "Use icuMessageResource() instead of standard plural resources",
                explanation =
                    """
                    Standard Android and Compose plural resources do not work correctly in all locales.
                    Use `icuMessageResource()` which utilizes ICU MessageFormat for robust pluralization
                    and localization support.
                    """,
                category = Category.CORRECTNESS,
                priority = 6,
                severity = Severity.ERROR,
                implementation =
                    Implementation(PluralResourceDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )
    }
}
