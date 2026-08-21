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

import androidx.room.ColumnInfo
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.RootCategory
import com.android.filesapp.shared.capability.Capability
import kotlin.collections.sumOf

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
 *
 * NOTE: In Soong, annotations are processed via KAPT on generated Java stubs rather than Kotlin
 * AST. In the generated Java code, the JvmInline value class type "DataSourceName" is stripped and
 * replaced with a raw String. As a result, the Room compiler cannot find a matching constructor for
 * nested ItemId objects. We store the fields flatly (source, internalId, userId) to avoid this
 * constructor mapping issue. This workaround would be unnecessary if Soong supported KSP, which is
 * tracked in b/301063825.
 */
data class PackedItem(
    val type: PackedItemType,
    val source: String,
    val internalId: String,
    val userId: Int,
    @ColumnInfo(collate = ColumnInfo.UNICODE) val displayName: String,
    val size: Long?,
    val lastModifiedMs: Long?,
    val mimeType: String?,
    // Root only
    val totalBytes: Long? = null,
    val availableBytes: Long? = null,
    val itemCapabilities: Long = 0L,
    val isLocalOnly: Boolean = false,
    val category: RootCategory = RootCategory.Other,
) {
    val itemId: ItemId
        get() = ItemId(DataSourceName(source), internalId, userId)

    companion object {
        operator fun invoke(
            type: PackedItemType,
            itemId: ItemId,
            displayName: String,
            size: Long?,
            lastModifiedMs: Long?,
            mimeType: String?,
            totalBytes: Long? = null,
            availableBytes: Long? = null,
            itemCapabilities: Long = 0L,
            isLocalOnly: Boolean = false,
            category: RootCategory = RootCategory.Other,
        ): PackedItem =
            PackedItem(
                type = type,
                source = itemId.source.value,
                internalId = itemId.internalId,
                userId = itemId.userId,
                displayName = displayName,
                size = size,
                lastModifiedMs = lastModifiedMs,
                mimeType = mimeType,
                totalBytes = totalBytes,
                availableBytes = availableBytes,
                itemCapabilities = itemCapabilities,
                isLocalOnly = isLocalOnly,
                category = category,
            )
    }
}

fun capabilityBitField(vararg capabilities: Pair<Capability<*>, Boolean>): Long {
    return capabilities.sumOf { (cap, enabled) -> if (enabled) cap.mask else 0 }
}
