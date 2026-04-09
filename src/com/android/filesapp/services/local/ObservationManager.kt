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

import android.database.ContentObserver
import android.net.Uri
import android.os.FileObserver
import com.android.filesapp.shared.ItemId
import dagger.hilt.android.scopes.ServiceScoped
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.shareIn

/**
 * Manages low-level Android observers for different data sources, ensuring they are ref-counted and
 * memory-efficient.
 *
 * This manager provides a unified [Flow] interface for monitoring changes to specific [ItemId]s. It
 * uses [callbackFlow] combined with [.shareIn(started = SharingStarted.WhileSubscribed())] to
 * handle:
 * 1. **Lazy Creation**: Observers are only created when the first UI client subscribes.
 * 2. **Automatic Teardown**: Observers are stopped and removed when the last client disconnects.
 * 3. **Service Lifecycle**: The [serviceScope] ensures that all active observers are cancelled when
 *    the [LocalBoundService] is destroyed.
 */
@ServiceScoped
class ObservationManager
@Inject
constructor(
    private val observerFactory: ObserverFactory,
    @param:ServiceCoroutineScope private val serviceScope: CoroutineScope,
) {

    companion object {
        val TAG: String = "FilesAppObservationManager"
        private val OBSERVER_TIMEOUT = 5000L
    }

    /**
     * Tracks the active observers keyed by [ItemId]. A single "hot" observation flow exists per
     * ItemId, and that is shared across all consumers. The flow is torn down and removed after the
     * last observer stops collection, and a short timeout (see: [OBSERVER_TIMEOUT]) to prevent
     * thrashing observers on the system if a user is navigating quickly around the application.
     */
    private val activeObservers = ConcurrentHashMap<ItemId, Flow<Unit>>()

    /**
     * Observes changes to a local file path using the Linux inotify-based [FileObserver].
     *
     * This method tracks modifications, creations, deletions, and moves. Because [FileObserver]
     * events are low-level, this method maps them to a simple [Unit] signal that clients can use to
     * trigger a re-query of the data source.
     *
     * @param itemId The unique identifier for the item.
     * @param path The absolute path to the file on the local filesystem.
     * @return A [Flow] that emits [Unit] whenever a relevant file system event occurs.
     */
    fun observeLocalFile(itemId: ItemId, path: String): Flow<Unit> {
        return activeObservers.getOrPut(itemId) {
            callbackFlow {
                    val observer = observerFactory.createFileObserver(path) { trySend(Unit) }
                    observer.start()
                    awaitClose {
                        observer.stop()
                        activeObservers.remove(itemId)
                    }
                }
                .shareIn(
                    scope = serviceScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = OBSERVER_TIMEOUT),
                    replay = 0,
                )
        }
    }

    /**
     * Observes changes to a content URI using the Android [ContentObserver].
     *
     * This is used for items coming from [DocumentsProvider] or [MediaStore]. Like the file
     * observer, it provides a simple [Unit] signal whenever the underlying content URI notifies of
     * a change.
     *
     * Multiple calls with the same [itemId] will return the same shared [Flow] instance. The
     * underlying [ContentObserver] is lazily registered upon the first subscription.
     *
     * @param itemId The unique identifier for the item. Used as the caching key.
     * @param uri The content URI to observe.
     * @return A shared [Flow] that emits [Unit] lazily whenever a content change notification is
     *   received.
     */
    fun observeContentUri(itemId: ItemId, uri: Uri): Flow<Unit> {
        return activeObservers.getOrPut(itemId) {
            callbackFlow {
                    val observer = observerFactory.createContentObserver(uri) { trySend(Unit) }
                    observer.start()
                    awaitClose {
                        observer.stop()
                        activeObservers.remove(itemId)
                    }
                }
                .shareIn(
                    scope = serviceScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = OBSERVER_TIMEOUT),
                    replay = 0,
                )
        }
    }
}
