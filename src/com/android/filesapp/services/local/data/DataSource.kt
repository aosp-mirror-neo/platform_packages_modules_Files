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

package com.android.filesapp.services.local.data

import android.os.UserHandle
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.FlowResult
import kotlinx.coroutines.flow.Flow

/** Represents a backend capable of resolving unique [ItemId]s into reactive data streams. */
interface DataSource {
    /** The unique identifier for this data source (e.g., "com.android.filesapp.local"). */
    val sourceName: String

    /**
     * Emits the current set of roots for this source, responding to system changes.
     *
     * @param userHandle The [UserHandle] identifying the user.
     */
    fun observeRoots(userHandle: UserHandle): Flow<List<Root>>

    /**
     * Resolves an [ItemId] into a stream of updates.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param itemId The identifier containing the source and internal path/id.
     * @return A [FlowResult] emitting the item and its updates.
     */
    fun resolveItem(userHandle: UserHandle, itemId: ItemId): FlowResult<Item>
}
