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

package com.android.filesapp.clients.shared

import androidx.paging.PagingConfig
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.OperationId
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget

/**
 * A user-scoped wrapper around [LocalService] that automatically supplies the current active
 * [UserHandle] based on the active user from the [UserMonitor] to all service operations.
 */
// LINT.IfChange(LocalServiceForActiveUser)
interface LocalServiceForActiveUser {
    /** Returns a reactive stream of all discovered storage roots for the active user. */
    fun observeRoots(): FlowResult<List<Root>>

    /** Executes a unified query against the backend data sources for the active user. */
    suspend fun query(query: Query, pagingConfig: PagingConfig): PagedQueryResult

    /** Resolves a [ResolveTarget] to an [Item] for the active user. */
    fun resolve(target: ResolveTarget): FlowResult<Item>

    /** Enqueues a batch of items for deletion across all necessary backends. */
    suspend fun enqueueDelete(deletables: List<Deletable>): Result<OperationId>
}
// LINT.ThenChange(packages/modules/Files/src/com/android/filesapp/shared/localservice/LocalService.kt:LocalService)
