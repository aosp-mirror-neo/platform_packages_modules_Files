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

import com.android.tools.lint.client.api.UElementHandler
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
import org.jetbrains.uast.UElement

/** Detector that restricts standard Compose interaction modifiers in favor of pointerGestures. */
@Suppress("UnstableApiUsage")
class PointerModifierDetector : Detector(), SourceCodeScanner {

    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler =
        object : UElementHandler() {
            override fun visitCallExpression(node: UCallExpression) {
                val method = node.resolve() ?: return
                checkMethodCall(context, node, method)
            }
        }

    private fun checkMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        // Ignore PointerModifier.kt as it is the source of the only allowed pointerGestures()
        // usage.
        if (context.file.name == "PointerModifier.kt") {
            return
        }

        val methodName = method.name
        val containingClass = method.containingClass?.qualifiedName ?: return

        val isRestricted =
            when {
                methodName.startsWith("clickable") || methodName.startsWith("combinedClickable") ->
                    containingClass.startsWith(COMPOSE_FOUNDATION_PACKAGE) &&
                        containingClass.substringAfterLast('.').startsWith("Clickable")
                methodName.startsWith("pointerInput") ->
                    containingClass.startsWith(COMPOSE_POINTER_INPUT_PACKAGE) &&
                        containingClass
                            .substringAfterLast('.')
                            .startsWith("SuspendingPointerInputFilter")
                else -> false
            }

        if (!isRestricted) return

        if (methodName.startsWith("pointerInput")) {
            context.report(
                ISSUE,
                node,
                context.getLocation(node),
                "Use `pointerGestures()` instead of `pointerInput()`.",
            )
        } else {
            context.report(
                ISSUE,
                node,
                context.getLocation(node),
                "Use `pointerGestures()` instead of `$methodName()` to ensure consistent mouse and touch interaction semantics.",
            )
        }
    }

    companion object {
        private const val COMPOSE_FOUNDATION_PACKAGE = "androidx.compose.foundation"
        private const val COMPOSE_POINTER_INPUT_PACKAGE = "androidx.compose.ui.input.pointer"

        val ISSUE =
            Issue.create(
                id = "PointerModifierUsage",
                briefDescription =
                    "Use pointerGestures() instead of standard interaction modifiers",
                explanation =
                    "Standard Compose interaction modifiers like `clickable` have inconsistent behaviors across mouse and touch. `pointerGestures()` provides a unified and audited implementation for the Files app.",
                category = Category.CORRECTNESS,
                priority = 6,
                severity = Severity.ERROR,
                implementation =
                    Implementation(PointerModifierDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )
    }
}
