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

import android.net.Uri
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.RequestOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.emptyFlow

/**
 * Concrete implementation of the [LocalService].
 *
 * This implementation is hidden from the frontend plugins and manages the actual backend
 * operations.
 */
@Singleton
class LocalServiceImpl @Inject constructor() : LocalService {

    override fun roots(opts: RequestOptions): FlowResult<List<Root>> {
        // TODO: Implement root discovery logic
        return emptyFlow()
    }

    override fun search(query: String, opts: RequestOptions): FlowResult<PagedQueryResult> {
        // TODO: Implement global search logic
        return emptyFlow()
    }

    override fun recents(opts: RequestOptions): FlowResult<PagedQueryResult> {
        // TODO: Implement recents retrieval logic
        return emptyFlow()
    }

    override suspend fun resolveUri(uri: Uri): FlowResult<Item> {
        // TODO: Implement URI resolution logic
        return emptyFlow()
    }
}
