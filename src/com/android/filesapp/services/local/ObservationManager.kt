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

import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.FileObserver
import android.os.UserHandle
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
 * This manager provides a unified [Flow] interface for monitoring changes to specific items or
 * system events. It uses [callbackFlow] combined with
 * [.shareIn(started = SharingStarted.WhileSubscribed())] to handle:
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

    /** Registry of supported system broadcast events. */
    sealed interface BroadcastType {
        val key: String

        fun toFilter(): IntentFilter

        object VolumeChanges : BroadcastType {
            override val key = "VolumeChanges"

            override fun toFilter() =
                IntentFilter().apply {
                    addAction(Intent.ACTION_MEDIA_MOUNTED)
                    addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                    addAction(Intent.ACTION_MEDIA_EJECT)
                    addAction(Intent.ACTION_MEDIA_REMOVED)
                    addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
                    addDataScheme("file")
                }
        }

        object PackageChanges : BroadcastType {
            override val key = "PackageChanges"

            override fun toFilter() =
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addAction(Intent.ACTION_PACKAGE_CHANGED)
                    addAction(Intent.ACTION_PACKAGE_DATA_CLEARED)
                    addDataScheme("package")
                }
        }
    }

    /*
     * For all observer types: a single "hot" observation flow exists per key, and that is shared
     * across all consumers. The flow is torn down and removed after the last observer stops
     * collection, and a short timeout (see: [OBSERVER_TIMEOUT]) to prevent thrashing observers on
     * the system if a user is navigating quickly around the application.
     */

    /** Tracks the active file path observers. */
    private val activeFileObservers = ConcurrentHashMap<String, Flow<Unit>>()

    /** Tracks the active content URI observers. */
    private val activeContentObservers = ConcurrentHashMap<Uri, Flow<Unit>>()

    /** Tracks the active broadcast observers. */
    private val activeBroadcastObservers = ConcurrentHashMap<BroadcastType, Flow<Intent>>()

    /**
     * Observes changes to a local file path using the Linux inotify-based [FileObserver].
     *
     * This method tracks modifications, creations, deletions, and moves. Because [FileObserver]
     * events are low-level, this method maps them to a simple [Unit] signal that clients can use to
     * trigger a re-query of the data source.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param itemId The unique identifier for the item.
     * @param path The absolute path to the file on the local filesystem.
     * @return A [Flow] that emits [Unit] whenever a relevant file system event occurs.
     */
    fun observeLocalFile(userHandle: UserHandle, itemId: ItemId, path: String): Flow<Unit> {
        return activeFileObservers.getOrPut(path) {
            callbackFlow {
                    val observer = observerFactory.createFileObserver(path) { trySend(Unit) }
                    observer.start()
                    awaitClose {
                        observer.stop()
                        activeFileObservers.remove(path)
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
     * Multiple calls with the same [uri] will return the same shared [Flow] instance. The
     * underlying [ContentObserver] is lazily registered upon the first subscription.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param uri The content URI to observe.
     * @return A shared [Flow] that emits [Unit] lazily whenever a content change notification is
     *   received.
     */
    fun observeContentUri(userHandle: UserHandle, uri: Uri): Flow<Unit> {
        return activeContentObservers.getOrPut(uri) {
            callbackFlow {
                    val observer =
                        observerFactory.createContentObserver(userHandle, uri) { trySend(Unit) }
                    observer.start()
                    awaitClose {
                        observer.stop()
                        activeContentObservers.remove(uri)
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
     * Observes system broadcasts using a shared flow.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param type The [BroadcastType] identifying the broadcast.
     * @return A shared [Flow] that emits an [Intent] whenever the broadcast is received.
     */
    fun observeBroadcast(userHandle: UserHandle, type: BroadcastType): Flow<Intent> {
        return activeBroadcastObservers.getOrPut(type) {
            callbackFlow {
                    val observer =
                        observerFactory.createBroadcastObserver(userHandle, type.toFilter()) {
                            intent ->
                            trySend(intent)
                        }
                    observer.start()
                    awaitClose {
                        observer.stop()
                        activeBroadcastObservers.remove(type)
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
