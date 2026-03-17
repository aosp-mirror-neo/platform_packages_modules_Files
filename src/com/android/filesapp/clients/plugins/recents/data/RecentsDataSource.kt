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

package com.android.filesapp.clients.plugins.recents.data

import android.util.Log
import com.android.filesapp.clients.shared.IoDispatcher
import com.android.filesapp.clients.shared.data.DocumentsProviderClient
import com.android.filesapp.shared.Item
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

private const val TAG = "RecentsDataSource"

/** RecentsDataSource provides a reactive stream of recently accessed files. */
open class RecentsDataSource
@Inject
constructor(
    private val client: DocumentsProviderClient,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * A cold [Flow] of recent items that reacts to provider changes.
     *
     * We use a cold flow here because the [RecentsDataSource] should represent a raw data stream.
     * The "statefulness" (caching and sorting) is handled by the ViewModel. This ensures that
     * expensive ContentObservers are only active when the Recents screen is actually visible.
     */
    open val items: Flow<List<Item>> =
        flow {
                // This loop keeps the flow active, re-querying the provider for a fresh snapshot
                // every time [awaitChange] resumes after a cursor invalidation.
                while (true) {
                    val results =
                        try {
                            client.queryMediaProviderFileRecents()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to query recents", e)
                            // TODO(b/466858418): Return an Error state instead of an empty list on
                            // failure.
                            emit(emptyList())
                            break
                        }

                    if (results == null) {
                        // TODO(b/466858418): Return an Error state instead of an empty list on
                        // failure.
                        emit(emptyList())
                        break
                    }

                    results.use {
                        emit(it.createItems())
                        try {
                            it.awaitChange()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to observe recents", e)
                            // Terminal failure for observation.
                            return@flow
                        }
                    }
                }
            }
            .flowOn(ioDispatcher)
}
