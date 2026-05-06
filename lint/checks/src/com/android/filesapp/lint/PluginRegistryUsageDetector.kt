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
import org.jetbrains.uast.UAnnotation
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UMethod

@Suppress("UnstableApiUsage")
class PluginRegistryUsageDetector : Detector(), SourceCodeScanner {

    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UAnnotation::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler =
        object : UElementHandler() {
            override fun visitAnnotation(node: UAnnotation) {
                val qualifiedName = node.qualifiedName
                if (qualifiedName == "com.android.filesapp.clients.core.PluginRegistry") {
                    checkPluginRegistryUsage(context, node)
                } else if (qualifiedName == "dagger.Provides") {
                    val method = node.uastParent as? UMethod
                    checkPluginSpecRegistration(context, node, method?.javaPsi)
                }
            }
        }

    private fun checkPluginRegistryUsage(context: JavaContext, usage: UAnnotation) {
        val packageName = context.uastFile?.packageName
        val fileName = context.file.name

        val isAllowed =
            when {
                fileName == "PluginsModule.kt" &&
                    packageName == "com.android.filesapp.clients.core" -> true
                fileName == "PluginManager.kt" &&
                    packageName == "com.android.filesapp.clients.core" -> true
                else -> false
            }

        if (!isAllowed) {
            context.report(
                REGISTRY_USAGE_ISSUE,
                usage,
                context.getLocation(usage),
                "The @PluginRegistry annotation should only be used in the central PluginsModule.kt for registration or PluginManager.kt for injection.",
            )
        }
    }

    private fun checkPluginSpecRegistration(
        context: JavaContext,
        usage: UAnnotation,
        method: PsiMethod?,
    ) {
        if (method == null) return

        val evaluator = context.evaluator
        if (
            method.getAnnotation("dagger.multibindings.IntoSet") != null &&
                evaluator.getTypeClass(method.returnType)?.qualifiedName ==
                    "com.android.filesapp.clients.shared.plugin.PluginSpec"
        ) {

            val packageName = context.uastFile?.packageName
            val fileName = context.file.name

            if (
                fileName != "PluginsModule.kt" || packageName != "com.android.filesapp.clients.core"
            ) {
                context.report(
                    SPEC_REGISTRATION_ISSUE,
                    usage,
                    context.getLocation(usage),
                    "Plugins must be registered in the central PluginsModule.kt by returning PluginSpec and using @PluginRegistry.",
                )
            }
        }
    }

    companion object {
        val REGISTRY_USAGE_ISSUE =
            Issue.create(
                id = "PluginRegistryUsage",
                briefDescription = "Restricted usage of @PluginRegistry",
                explanation =
                    "Plugins must be registered in the central `PluginsModule` to ensure easier auditing and to reduce code sprawl across the codebase.",
                category = Category.CORRECTNESS,
                priority = 7,
                severity = Severity.ERROR,
                implementation =
                    Implementation(PluginRegistryUsageDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )

        val SPEC_REGISTRATION_ISSUE =
            Issue.create(
                id = "PluginSpecRegistration",
                briefDescription = "Restricted PluginSpec registration",
                explanation =
                    "To ensure easier auditing and to reduce code sprawl, all plugins must be registered in the central `PluginsModule.kt`. Use `@PluginRegistry` to qualify the plugin multibinding.",
                category = Category.CORRECTNESS,
                priority = 7,
                severity = Severity.ERROR,
                implementation =
                    Implementation(PluginRegistryUsageDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )
    }
}
