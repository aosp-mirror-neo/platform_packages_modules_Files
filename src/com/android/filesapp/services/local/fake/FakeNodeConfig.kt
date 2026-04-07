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

/** Blueprints for fake data generation in the [FakeLocalService]. */
sealed interface FakeNodeConfig {
    val name: String
}

/** Config for a simple file. */
data class FakeFileConfig(
    override val name: String,
    val mimeType: String = "text/plain",
    val bytes: Long = 1024L,
) : FakeNodeConfig

/** Config for a directory that generates a fixed number of items. */
data class SizedDirectoryConfig(override val name: String, val size: Int) : FakeNodeConfig

/** Config for a directory that generates items infinitely. */
data class EndlessDirectoryConfig(override val name: String) : FakeNodeConfig

/** Config for a directory with a static list of children. */
data class StaticDirectoryConfig(
    override val name: String,
    val children: List<FakeNodeConfig>
) : FakeNodeConfig

/** Config for a directory that immediately returns an error when queried. */
data class ErrorDirectoryConfig(
    override val name: String,
    val error: Throwable = Exception("Simulated Error"),
) : FakeNodeConfig
