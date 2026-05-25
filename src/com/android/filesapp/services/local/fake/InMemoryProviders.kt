/*
 * Copyright 2026 The Android Open Source Project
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

package com.android.filesapp.services.local.fake

import com.android.filesapp.shared.DataSourceName

/** Acts as a mock filesystem backend. */
class InMemoryFileSystem(private val rootConfigs: List<FakeNodeConfig>) {
    val sourceName = DataSourceName("in_memory_fs")

    fun getRoots(): List<FakeNodeConfig> = rootConfigs

    fun findConfig(internalId: String): FakeNodeConfig? {
        return findConfigRecursive(rootConfigs, internalId.trim('/').split('/'))
    }
}

/** Acts as a mock DocumentsProvider backend. */
class InMemoryDocumentsProvider(private val rootConfigs: List<FakeNodeConfig>) {
    val sourceName = DataSourceName("in_memory_docs")

    fun getRoots(): List<FakeNodeConfig> = rootConfigs

    fun findConfig(internalId: String): FakeNodeConfig? {
        return findConfigRecursive(rootConfigs, internalId.trim('/').split('/'))
    }
}

private fun findConfigRecursive(
    configs: List<FakeNodeConfig>,
    pathParts: List<String>,
): FakeNodeConfig? {
    if (pathParts.isEmpty()) return null
    val currentPart = pathParts.first()
    val match = configs.find { it.name == currentPart } ?: return null

    if (pathParts.size == 1) return match

    return when (match) {
        is StaticDirectoryConfig -> findConfigRecursive(match.children, pathParts.drop(1))
        is RootConfig -> findConfigRecursive(match.children, pathParts.drop(1))
        else -> null
    }
}
