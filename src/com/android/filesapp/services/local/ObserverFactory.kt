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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import com.android.filesapp.shared.extensions.runInUserContext
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * A handle to an active observation session.
 *
 * This interface abstracts the underlying system observer (e.g., [FileObserver] or
 * [ContentObserver]), allowing the observation manager to control the lifecycle of the observation
 * without coupling to the specific implementation details.
 */
interface ObserverHandle {
    /** Starts the underlying system observer to begin listening for events. */
    fun start()

    /** Stops the underlying system observer from listening for events. */
    fun stop()
}

/**
 * Factory for creating system observers to monitor data source changes.
 *
 * This interface allows abstracting the creation of Android-specific observers, making it possible
 * to provide fake implementations for unit testing components that rely on observation, such as
 * [ObservationManager].
 */
interface ObserverFactory {
    /**
     * Creates an [ObserverHandle] that monitors a local file or directory for changes.
     *
     * @param path The absolute filesystem path to monitor.
     * @param onEvent A callback invoked whenever a relevant file system event (e.g., creation,
     *   deletion, modification) occurs.
     * @return An [ObserverHandle] that can be used to start and stop the observation.
     */
    fun createFileObserver(path: String, onEvent: () -> Unit): ObserverHandle

    /**
     * Creates an [ObserverHandle] that monitors a content URI for changes.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param uri The [Uri] to monitor.
     * @param onEvent A callback invoked whenever the content resolver notifies of a change to the
     *   specified URI or its descendants.
     * @return An [ObserverHandle] that can be used to start and stop the observation.
     */
    fun createContentObserver(userHandle: UserHandle, uri: Uri, onEvent: () -> Unit): ObserverHandle

    /**
     * Creates an [ObserverHandle] that monitors system broadcasts.
     *
     * @param userHandle The [UserHandle] identifying the user.
     * @param filter The [IntentFilter] specifying which broadcasts to receive.
     * @param onEvent A callback invoked whenever a matching broadcast is received.
     * @return An [ObserverHandle] that can be used to start and stop the observation.
     */
    fun createBroadcastObserver(
        userHandle: UserHandle,
        filter: IntentFilter,
        onEvent: (Intent) -> Unit,
    ): ObserverHandle
}

/**
 * The default implementation of [ObserverFactory] that interacts with native [FileObserver] and
 * Android's [android.content.ContentResolver].
 *
 * It uses the provided [Context] to register [ContentObserver] instances and directly creates
 * [FileObserver] instances for local paths.
 *
 * @property context The application context used to access the [android.content.ContentResolver].
 */
class DefaultObserverFactory
@Inject
constructor(@param:ApplicationContext private val context: Context) : ObserverFactory {

    override fun createFileObserver(path: String, onEvent: () -> Unit): ObserverHandle {
        val observer =
            object :
                FileObserver(
                    File(path),
                    FileObserver.MODIFY or
                        FileObserver.CREATE or
                        FileObserver.DELETE or
                        FileObserver.MOVE_SELF or
                        FileObserver.MOVED_FROM or
                        FileObserver.MOVED_TO,
                ) {
                override fun onEvent(event: Int, path: String?) {
                    onEvent()
                }
            }

        return object : ObserverHandle {
            override fun start() {
                observer.startWatching()
            }

            override fun stop() {
                observer.stopWatching()
            }
        }
    }

    override fun createContentObserver(
        userHandle: UserHandle,
        uri: Uri,
        onEvent: () -> Unit,
    ): ObserverHandle {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    onEvent()
                }
            }

        return object : ObserverHandle {

            // We must unregister using the exact same Context instance that was used for
            // registration. runInUserContext creates a new Context wrapper on every call, so we
            // cache it here for the duration of the observation lifecycle.
            @Volatile private var cachedContext: Context? = null

            override fun start() {
                context.runInUserContext(userHandle) { userCtx ->
                    cachedContext = userCtx
                    userCtx.contentResolver.registerContentObserver(uri, true, observer)
                }
            }

            override fun stop() {
                cachedContext?.contentResolver?.unregisterContentObserver(observer)
                cachedContext = null
            }
        }
    }

    override fun createBroadcastObserver(
        userHandle: UserHandle,
        filter: IntentFilter,
        onEvent: (Intent) -> Unit,
    ): ObserverHandle {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent != null) {
                        onEvent(intent)
                    }
                }
            }

        return object : ObserverHandle {

            // We must unregister using the exact same Context instance that was used for
            // registration. runInUserContext creates a new Context wrapper on every call, so we
            // cache it here for the duration of the observation lifecycle.
            @Volatile private var cachedContext: Context? = null

            override fun start() {
                context.runInUserContext(userHandle) { userCtx ->
                    cachedContext = userCtx
                    userCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                }
            }

            override fun stop() {
                cachedContext?.unregisterReceiver(receiver)
                cachedContext = null
            }
        }
    }
}
