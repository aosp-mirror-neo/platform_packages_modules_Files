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

import com.android.filesapp.services.local.data.FileSystemDataSource
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Concrete implementation of the [LocalService].
 *
 * This implementation is hidden from the frontend plugins and manages the actual backend
 * operations.
 */
@Singleton
class LocalServiceImpl @Inject constructor(private val fileSystemDataSource: FileSystemDataSource) :
    LocalService {

    override suspend fun query(query: Query): PagedQueryResult {
        throw UnsupportedOperationException("query not implemented")
    }

    /**
     * Resolves a [ResolveTarget] into a stream of [Item] updates.
     *
     * Handles both direct [ResolveTarget.ItemId] requests (used for internal navigation) and
     * [ResolveTarget.Uri] requests (used when handling external intents).
     */
    override fun resolve(target: ResolveTarget): FlowResult<Item> {
        throw UnsupportedOperationException("resolve not implemented")
    }
}
