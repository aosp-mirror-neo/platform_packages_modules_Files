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

package com.android.filesapp.services.local

import com.android.filesapp.shared.ItemId

sealed interface PackedItemType {
    val value: Int

    object Root : PackedItemType {
        override val value: Int
            get() = 0
    }

    object Directory : PackedItemType {
        override val value: Int
            get() = 1
    }

    object File : PackedItemType {
        override val value: Int
            get() = 2
    }
}

/**
 * Value type representation of an item (file or directory) from any backend, suitable for storage.
 */
data class PackedItem(
    val type: PackedItemType,
    val itemId: ItemId,
    val displayName: String,
    val size: Long?,
    val lastModifiedMs: Long?,
    val mimeType: String?,
    // Root only
    val totalBytes: Long?,
    val availableBytes: Long?,
    val itemCapabilities: Long = 0L,
)
