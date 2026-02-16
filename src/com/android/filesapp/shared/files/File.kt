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

package com.android.filesapp.shared.files

import com.android.filesapp.shared.selection.ItemCapabilities

/** File is a concrete [Item] type representing a file. */
data class File(
    override val id: String,
    override val displayName: String,
    val mimeType: String?,
    val size: Long,
    override val lastModifiedMs: Long,
    override val capabilities: ItemCapabilities = ItemCapabilities(),
) : Item
