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

@Suppress("UnstableApiUsage")
class ObtainViewModelDetector : Detector(), SourceCodeScanner {

    override fun getApplicableMethodNames(): List<String> = listOf("hiltViewModel")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        // Ignore ViewModelHelpers.kt as it is the source of the only allowed hiltViewModel() usage
        // by supplying the obtainViewModel() method.
        if (context.file.name == "ViewModelHelpers.kt") {
            return
        }

        val evaluator = context.evaluator
        if (
            evaluator.isMemberInClass(method, HILT_NAV_COMPOSE) ||
                evaluator.isMemberInClass(method, HILT_LIFECYCLE_COMPOSE)
        ) {
            val fix =
                fix()
                    .name("Replace with obtainViewModel")
                    .replace()
                    .text("hiltViewModel")
                    .with("obtainViewModel")
                    .imports("com.android.filesapp.clients.shared.ui.obtainViewModel")
                    .build()

            context.report(
                ISSUE,
                node,
                context.getLocation(node),
                "Use `obtainViewModel()` instead of `hiltViewModel()`",
                fix,
            )
        }
    }

    companion object {
        private const val HILT_NAV_COMPOSE = "androidx.hilt.navigation.compose.HiltViewModelKt"
        private const val HILT_LIFECYCLE_COMPOSE =
            "androidx.hilt.lifecycle.viewmodel.compose.HiltViewModelKt"

        val ISSUE =
            Issue.create(
                id = "ObtainViewModelUsage",
                briefDescription = "Use obtainViewModel() instead of hiltViewModel()",
                explanation =
                    "Use obtainViewModel() to ensure proper ViewModel scoping and dependency injection integration.",
                category = Category.CORRECTNESS,
                priority = 6,
                severity = Severity.ERROR,
                implementation =
                    Implementation(ObtainViewModelDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )
    }
}
