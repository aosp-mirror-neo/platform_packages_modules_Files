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
import com.android.tools.lint.detector.api.Context
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Location
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClassType
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.uast.UAnnotation
import org.jetbrains.uast.UClass
import org.jetbrains.uast.UClassLiteralExpression
import org.jetbrains.uast.UElement

/** Detector that ensures at most one child route per parent is marked as the start destination. */
@Suppress("UnstableApiUsage")
class NavParentDetector : Detector(), SourceCodeScanner {

    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UAnnotation::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler =
        object : UElementHandler() {
            override fun visitAnnotation(node: UAnnotation) {
                if (node.qualifiedName != NAV_PARENT_ANNOTATION) return

                val isStart =
                    node.findAttributeValue("isStartDestination")?.evaluate() as? Boolean ?: false
                if (!isStart) return

                val parentValue = node.findAttributeValue("parent")
                val parentType = (parentValue as? UClassLiteralExpression)?.type
                val parentClass = context.evaluator.getTypeClass(parentType)
                // If it's a KClass<Root>, getTypeClass might return KClass.
                // We want the actual route class.
                val parentName =
                    if (
                        parentClass?.qualifiedName == "kotlin.reflect.KClass" ||
                            parentClass?.qualifiedName == "java.lang.Class"
                    ) {
                        (parentType as? PsiClassType)?.parameters?.firstOrNull()?.canonicalText
                    } else {
                        parentClass?.qualifiedName
                    } ?: parentValue?.asRenderString() ?: return

                val annotatedClass = node.uastParent as? UClass
                val routeName = annotatedClass?.qualifiedName ?: annotatedClass?.name ?: "Unknown"

                val location = context.getLocation(node)
                startDestinations
                    .getOrPut(parentName) { mutableListOf() }
                    .add(StartDestinationInfo(routeName, location))
            }
        }

    override fun beforeCheckRootProject(context: Context) {
        startDestinations.clear()
    }

    override fun afterCheckRootProject(context: Context) {
        for ((parent, infos) in startDestinations) {
            if (infos.size > 1) {
                val routeNames = infos.map { it.routeName }.sorted().joinToString(", ")
                for (info in infos) {
                    context.report(
                        ISSUE,
                        info.location,
                        "Parent `$parent` has multiple start destinations defined: $routeNames. Each parent can have at most one start destination.",
                    )
                }
            }
        }
    }

    data class StartDestinationInfo(val routeName: String, val location: Location)

    companion object {
        private const val NAV_PARENT_ANNOTATION =
            "com.android.filesapp.clients.shared.navigation.NavParent"

        private val startDestinations =
            ConcurrentHashMap<String, MutableList<StartDestinationInfo>>()

        val ISSUE =
            Issue.create(
                id = "NavParentStartDestination",
                briefDescription = "Only one route can be the start destination for a parent",
                explanation =
                    "When using `@NavParent`, at most one child route for a given parent should have `isStartDestination = true`. Multiple start destinations for the same parent will lead to ambiguous navigation graphs.",
                category = Category.CORRECTNESS,
                priority = 6,
                severity = Severity.ERROR,
                implementation =
                    Implementation(NavParentDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )
    }
}
