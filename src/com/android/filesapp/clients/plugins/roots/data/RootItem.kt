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

package com.android.filesapp.clients.plugins.roots.data

import androidx.compose.runtime.Immutable
import com.android.filesapp.clients.shared.plugin.Order

/**
 * Data class representing a root that is returned from authorities implementing the
 * [DocumentsProvider] interface.
 */
@Immutable
data class RootItem(
    val authority: String,
    val rootId: String,
    val title: String,
    val documentId: String,
    val summary: String?,
    val iconUri: String?,
    val availableBytes: Long = -1,
    val flags: Int = 0,
) {
    // Key to uniquely identify this root.
    val key: String
        get() = "$authority:$rootId"

    /**
     * A non-exhaustive list of DocumentsProvider order.
     *
     * TODO: 10 is just being used as the last order, this will be updated to ensure all RootItems
     *   have distinct order.
     */
    val order: Order
        get() =
            when (authority) {
                "com.android.providers.media.documents" -> {
                    when (rootId) {
                        "images_root" -> Order(2)
                        "videos_root" -> Order(3)
                        "audio_root" -> Order(4)
                        "documents_root" -> Order(5)
                        else -> Order(10)
                    }
                }
                "com.android.providers.downloads.documents" -> Order(6)
                "com.android.externalstorage.documents" -> {
                    when {
                        rootId == "primary" -> Order(7)
                        rootId.startsWith("sd") -> Order(8)
                        rootId.startsWith("usb") -> Order(9)
                        else -> Order(10)
                    }
                }
                else -> Order(10)
            }

    /**
     * A stable ID made up of the order, key and title. This ensures stable ordering of the sidebar
     * items and ensures a recomposition is performed if the title changes.
     */
    val stableId: String = String.format("roots_%03d_%s_%s", order.value, key, title)
}
