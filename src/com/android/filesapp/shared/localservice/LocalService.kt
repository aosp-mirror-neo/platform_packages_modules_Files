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
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root

/**
 * Interface for the local bound service.
 *
 * This service provides a strongly-typed interface for the frontend to interact with the backend.
 * Implementation details are hidden from the frontend clients.
 */
interface LocalService {
    /**
     * Returns a stream representing the state of root discovery.
     *
     * Ultimately this will be used to populate something like the sidebar in desktop mode OR the
     * initial Browse view on mobile. The key thing here is that it returns a Flow of LoadResult.
     * This (in parallel with the definition of LoadResult below) allows the backend to send
     * incremental updates to the UI as results are found and the UI will know when something is
     * stale (i.e. show the old results but with a loading indicator) and when something is fresh
     * (i.e. the Success state).
     */
    fun roots(opts: RequestOptions = RequestOptions()): FlowResult<List<Root>>

    /**
     * Executes a global search across all available available data sources.
     *
     * This aggregates all the search results into a single unified view. If you want scoped search
     * (at either the Root or Directory level) use the capability on the Root or Directory instead.
     */
    fun search(query: String, opts: RequestOptions = RequestOptions()): FlowResult<PagedQueryResult>

    /**
     * Returns a stream of the most recently accessed [Item]s across all data sources.
     *
     * This provides an aggregated view of recently accessed items from all data sources, combining
     * local and remote sources.
     */
    fun recents(opts: RequestOptions = RequestOptions()): FlowResult<PagedQueryResult>

    /**
     * Resolves a URI to an [Item].
     *
     * This is primarily used when the application is launched via an external Intent. It allows the
     * backend to validate the path, check permissions, and determine if the target is a [Root], a
     * [Directory], or a specific [File], then upon returning the frontend can use it to navigate to
     * the item (either the container type OR highlight the item in the container type).
     */
    suspend fun resolveUri(uri: Uri): FlowResult<Item>
}
