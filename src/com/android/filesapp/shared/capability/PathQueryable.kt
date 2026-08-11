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

package com.android.filesapp.shared.capability

import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root

/** Represents the hierarchical path to an item, starting from the root down to the item itself. */
data class ItemPath(
    /** The root container. */
    val root: Root,
    /** Intermediate directories between the root and the item. May be empty. */
    val dirs: List<Directory>,
    /** The item itself. */
    val self: Item,
) {
    fun toList(): List<Item> =
        if (root.id == self.id) {
            listOf(root)
        } else {
            listOf(root, *dirs.toTypedArray(), self)
        }
}

/** The logic for querying the hierarchical path to an item. */
fun interface PathQueryable {
    suspend fun path(): Result<ItemPath>
}
