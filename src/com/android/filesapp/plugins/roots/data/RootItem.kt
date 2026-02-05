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

package com.android.filesapp.plugins.roots.data

import androidx.compose.runtime.Immutable

/**
 * Data class representing a root that is returned from authorites implementing the
 * [DocumentsProvider] interface.
 */
@Immutable
data class RootItem(
    val authority: String,
    val rootId: String,
    val title: String,
    val summary: String?,
    val iconUri: String?,
    val documentId: String?,
    val availableBytes: Long = -1,
    val flags: Int = 0,
    val index: Int? = null,
) {
    // Key to uniquely identify this root.
    val key: String
        get() = "$authority:$rootId" + if (index != null) ":$index" else ""
}
