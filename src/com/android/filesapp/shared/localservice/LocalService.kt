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

package com.android.filesapp.shared.localservice

import android.net.Uri
import android.os.UserHandle
import androidx.paging.PagingConfig
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.capability.Deletable
import kotlinx.coroutines.flow.Flow

/**
 * Interface for the local bound service.
 *
 * This service provides a strongly-typed interface for the frontend to interact with the backend.
 * Implementation details are hidden from the frontend clients.
 */
// LINT.IfChange(LocalService)
interface LocalService {
    /**
     * Returns a reactive stream of all discovered storage roots.
     *
     * This aggregates roots from all available data sources for the provided [UserHandle].
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @return A [FlowResult] emitting the current list of roots or an error if resolution fails.
     */
    fun observeRoots(userHandle: UserHandle): FlowResult<List<Root>>

    /**
     * Executes a unified query against the backend data sources.
     *
     * This provides a single entry point for requesting specific collections of data, such as
     * global search results, or recents, based on the provided [Query]. The returned [Flow] of
     * [PagingData] allows the frontend to paginate large datasets and handles dynamic updates
     * efficiently using standard Paging 3 mechanisms.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param query The [Query] describing the type and parameters of the requested data.
     * @param pagingConfig The configuration for the pager.
     * @return A [Flow] of [PagingData] that produces [Item]s matching the specified query.
     */
    suspend fun query(
        userHandle: UserHandle,
        query: Query,
        pagingConfig: PagingConfig,
    ): PagedQueryResult

    /**
     * Resolves a [ResolveTarget] to an [Item].
     *
     * This method acts as a unified entry point for locating a specific Item, whether identified by
     * an external [Uri] or an internal [ItemId]. It handles path validation, permission checks, and
     * determines the item's type (Root, Directory, or File).
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param target The [ResolveTarget] identifying the item to resolve.
     * @return A [FlowResult] emitting the resolved [Item] or an error if resolution fails.
     */
    fun resolve(userHandle: UserHandle, target: ResolveTarget): FlowResult<Item>

    /**
     * Enqueues a batch of items for deletion across all necessary backends.
     *
     * This method does not perform the deletion synchronously; it simply queues the deletion up and
     * returns.
     *
     * @param deletables The list of [Deletable] items to be deleted.
     * @return A [Result] containing an [OperationId] on success, or an error on failure.
     */
    suspend fun enqueueDelete(deletables: List<Deletable>): Result<OperationId>
}
// LINT.ThenChange(packages/modules/Files/src/com/android/filesapp/clients/shared/LocalServiceForActiveUser.kt:LocalServiceForActiveUser)
