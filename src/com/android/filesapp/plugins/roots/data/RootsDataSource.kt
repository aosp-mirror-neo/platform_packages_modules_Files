/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.plugins.roots.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch

private const val TAG = "RootsDataSource"

/**
 * Shared contract for events related to package lifecycle. This interface solves the Kotlin
 * smart-cast issue by providing a common type for the compiler to reference.
 */
private interface PackageEvent {
    val packageName: String
}

/** Internal events used to serialize state updates within the [channelFlow] event loop. */
private sealed interface RootEvent {
    /** Triggers a full scan of all available [DocumentsProvider]s on the system. */
    data object InitialDiscovery : RootEvent

    /** Triggered when a [ContentObserver] reports a change on a specific authority's URI. */
    data class ContentChanged(val authority: String) : RootEvent

    /** Triggered by [Intent.ACTION_PACKAGE_ADDED]. */
    data class PackageAdded(override val packageName: String) : RootEvent, PackageEvent

    /** Triggered by [Intent.ACTION_PACKAGE_REMOVED]. */
    data class PackageRemoved(override val packageName: String) : RootEvent, PackageEvent

    /** Triggered by [Intent.ACTION_PACKAGE_CHANGED]. */
    data class PackageChanged(override val packageName: String) : RootEvent, PackageEvent

    /**
     * A "Result" event containing the actual loaded roots from a background query.
     *
     * We funnel results back through the main event loop to ensure that all state updates
     * (modifying the `activeRoots` map) happen sequentially on a single thread. This avoids the
     * need for `ConcurrentHashMap` or `Mutex` locks around the state.
     */
    data class RootsFetched(val authority: String, val roots: List<RootItem>, val token: Int) :
        RootEvent
}

/**
 * A reactive data source responsible for discovering, querying, and monitoring [DocumentsProvider]
 * roots.
 *
 * This class bridges the gap between the callback-based Android System APIs (BroadcastReceiver,
 * ContentObserver, PackageManager) and the modern Coroutines Flow API.
 *
 * This class implements the "Actor Pattern" via [channelFlow]. Instead of using locks to protect
 * shared state, we fan-in all external signals into a single channel and process them sequentially.
 * This guarantees thread safety and prevents race conditions where an
 * [Intent.ACTION_PACKAGE_REMOVED] event might be processed while a [DocumentsProvider] queryRoots
 * request for that package is still running.
 *
 * Known behaviour that this is missing:
 * - Support for shortcuts.
 * - Support for icons either hardcoded (e.g. ESP) or loaded from the provider.
 * - Validating the provider has the right permission on the root.
 * - Handling the case where a provider removes a root then adds it back with the same root_id. We
 *   need to keep track of the last seen version of each root.
 * - Making the DataSource user-aware, so that switching on the picker between different users will
 *   cause the roots to change and retrieve from the correct user's providers.
 */
open class RootsDataSource(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * A [Flow] of the current list of available Roots.
     *
     * The flow starts by performing an initial discovery of all providers. It then remains active,
     * listening for system broadcasts and content changes, emitting a new list whenever the
     * underlying data changes.
     *
     * When the collector stops collecting this flow, the `finally` block ensures that all system
     * resources are unregistered.
     */
    open val roots: Flow<List<RootItem>> =
        channelFlow {
                // The map of authority to roots. This is ONLY accessed inside the main for-loop,
                // ensuring thread safety.
                val activeRoots = mutableMapOf<String, List<RootItem>>()

                // Map of authority to [ContentObserver], used to track active observers and
                // unregister them when the flow is cancelled.
                val activeObservers = mutableMapOf<String, ContentObserver>()

                // Map of authority to latest version token, used to implement optimistic
                // concurrency
                // control. If we request a refresh for "com.example.foo" (version 1), and then
                // request another refresh (version 2) before the first one returns, we discard the
                // result of version 1.
                val authorityVersions = mutableMapOf<String, Int>()

                val eventChannel = Channel<RootEvent>(Channel.UNLIMITED)
                val receiver = registerPackageBroadcasts(eventChannel)
                eventChannel.send(RootEvent.InitialDiscovery)

                try {
                    // This loop runs sequentially. All state mutations happen here.
                    for (event in eventChannel) {
                        when (event) {
                            is RootEvent.InitialDiscovery -> {
                                discoverAndRefresh(null, authorityVersions, eventChannel)
                            }

                            is RootEvent.PackageAdded,
                            is RootEvent.PackageChanged -> {
                                discoverAndRefresh(
                                    event.packageName,
                                    authorityVersions,
                                    eventChannel,
                                )
                            }

                            is RootEvent.PackageRemoved -> {
                                removePackageRoots(
                                    event.packageName,
                                    activeRoots,
                                    activeObservers,
                                    authorityVersions,
                                )
                            }

                            is RootEvent.ContentChanged -> {
                                refreshAuthority(event.authority, authorityVersions, eventChannel)
                            }

                            is RootEvent.RootsFetched -> {
                                handleRootsFetched(
                                    event,
                                    activeRoots,
                                    activeObservers,
                                    authorityVersions,
                                    eventChannel,
                                )
                            }
                        }

                        // Emit the latest aggregate state.
                        send(activeRoots.values.flatten())
                    }
                } finally {
                    context.unregisterReceiver(receiver)
                    activeObservers.values.forEach { observer ->
                        context.contentResolver.unregisterContentObserver(observer)
                    }
                }
            }
            .transform {
                emit(it)
                delay(300)
            }
            // Use conflate after the transform to ensure that if multiple updates occur during the
            // 300ms delay, only the latest state is retained. This acts as a throttle that drops
            // intermediate emissions, preventing a bottleneck when the system is under heavy load,
            // e.g. during a bulk package installation.
            .conflate()
            .flowOn(dispatcher)

    /**
     * Scans the [PackageManager] for all services that implement
     * [DocumentsContract.PROVIDER_INTERFACE].
     *
     * If [packageFilter] is provided, the scan is limited to that specific package. For each
     * discovered provider, an asynchronous queryRoots is launched.
     */
    private fun CoroutineScope.discoverAndRefresh(
        packageFilter: String?,
        authorityVersions: MutableMap<String, Int>,
        eventChannel: SendChannel<RootEvent>,
    ) {
        val intent = Intent(DocumentsContract.PROVIDER_INTERFACE)
        if (packageFilter != null) {
            intent.setPackage(packageFilter)
        }

        val providers = context.packageManager.queryIntentContentProviders(intent, 0)

        providers.forEach { info ->
            val authority = info.providerInfo.authority
            launchQueryRoots(authority, authorityVersions, eventChannel)
        }
    }

    /**
     * Schedules a refresh for a specific authority. This is typically a response to a
     * [ContentObserver.onChange] signal.
     */
    private fun CoroutineScope.refreshAuthority(
        authority: String,
        authorityVersions: MutableMap<String, Int>,
        eventChannel: SendChannel<RootEvent>,
    ) = launchQueryRoots(authority, authorityVersions, eventChannel)

    /**
     * Launches a coroutine to query roots.
     *
     * We increment the version token immediately (synchronously). This ensures that any subsequent
     * queries launched after this one but before this one finishes will have a higher token,
     * allowing us to identify and discard stale data.
     */
    private fun CoroutineScope.launchQueryRoots(
        authority: String,
        authorityVersions: MutableMap<String, Int>,
        eventChannel: SendChannel<RootEvent>,
    ) {
        val nextVersion = (authorityVersions[authority] ?: 0) + 1
        authorityVersions[authority] = nextVersion

        launch {
            val roots = queryRoots(authority)
            eventChannel.send(RootEvent.RootsFetched(authority, roots, nextVersion))
        }
    }

    /**
     * Incorporates new data into the active state.
     *
     * Performs three checks:
     * 1. Stale data: If the token doesn't match the latest version, drop it.
     * 2. Zombie provider: If the package was uninstalled while we were querying, drop it.
     * 3. Observation: If this is the first time seeing this authority, attach a [ContentObserver].
     */
    private fun handleRootsFetched(
        event: RootEvent.RootsFetched,
        activeRoots: MutableMap<String, List<RootItem>>,
        activeObservers: MutableMap<String, ContentObserver>,
        authorityVersions: MutableMap<String, Int>,
        eventChannel: SendChannel<RootEvent>,
    ) {
        val expectedToken = authorityVersions[event.authority] ?: 0
        if (event.token != expectedToken) {
            return
        }

        // Double-check the provider still exists.
        val providerInfo = context.packageManager.resolveContentProvider(event.authority, 0)
        if (providerInfo == null) {
            return
        }

        Log.i(TAG, "Adding roots for ${event.authority}: ${event.roots.size}")
        activeRoots[event.authority] = event.roots

        // If we aren't observing this authority yet, register an observer.
        if (!activeObservers.containsKey(event.authority)) {
            val observer = createObserver(eventChannel, event.authority)
            try {
                context.contentResolver.registerContentObserver(
                    DocumentsContract.buildRootsUri(event.authority),
                    true,
                    observer,
                )
                activeObservers[event.authority] = observer
            } catch (e: SecurityException) {
                Log.w(TAG, "Failed to register observer for ${event.authority}", e)
            }
        }
    }

    /**
     * Purges all data related to a specific package.
     *
     * This iterates the active roots map. If a provider's authority belongs to the removed package,
     * we remove the data and unregister the associated ContentObserver.
     */
    private fun removePackageRoots(
        packageName: String,
        activeRoots: MutableMap<String, List<RootItem>>,
        activeObservers: MutableMap<String, ContentObserver>,
        authorityVersions: MutableMap<String, Int>,
    ) {
        val iterator = activeRoots.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val authority = entry.key
            val info = context.packageManager.resolveContentProvider(authority, 0)

            if (info == null || info.packageName == packageName) {
                iterator.remove()
                authorityVersions.remove(authority)

                activeObservers.remove(authority)?.let { observer ->
                    context.contentResolver.unregisterContentObserver(observer)
                }
            }
        }
    }

    private fun createObserver(
        channel: SendChannel<RootEvent>,
        authority: String,
    ): ContentObserver {
        return object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                channel.trySend(RootEvent.ContentChanged(authority))
            }
        }
    }

    /**
     * Worker method that performs the actual [ContentProvider] query. Returns an empty list on
     * failure to prevent crashing the flow.
     */
    private fun queryRoots(authority: String): List<RootItem> {
        return try {
            val uri = DocumentsContract.buildRootsUri(authority)
            val result = mutableListOf<RootItem>()

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val rootIdIndex =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_ROOT_ID)
                val titleIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_TITLE)
                val flagsIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_FLAGS)
                val docIdIndex =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_DOCUMENT_ID)
                val summaryIndex = cursor.getColumnIndex(DocumentsContract.Root.COLUMN_SUMMARY)

                // Some providers return multiple roots with the same `root_id`. We need to track
                // these with an index to ensure uniqueness, ultimately they will go to the same
                // location (as the root_id is used in the URI to get the children) BUT they could
                // have different icons or some difference that they NEED to show them side by side.
                var index = 0

                while (cursor.moveToNext()) {
                    result.add(
                        RootItem(
                            authority = authority,
                            rootId = cursor.getString(rootIdIndex),
                            title = cursor.getString(titleIndex),
                            summary =
                                if (summaryIndex != -1) cursor.getString(summaryIndex) else null,
                            documentId = cursor.getString(docIdIndex),
                            flags = cursor.getInt(flagsIndex),
                            iconUri = null,
                            index = index++,
                        )
                    )
                }
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query roots for authority: $authority", e)
            emptyList()
        }
    }

    private fun registerPackageBroadcasts(eventChannel: SendChannel<RootEvent>): BroadcastReceiver {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val action = intent?.action ?: return
                    val packageName = intent.data?.schemeSpecificPart ?: return

                    val event =
                        when (action) {
                            Intent.ACTION_PACKAGE_ADDED -> RootEvent.PackageAdded(packageName)
                            Intent.ACTION_PACKAGE_REMOVED -> RootEvent.PackageRemoved(packageName)
                            Intent.ACTION_PACKAGE_CHANGED -> RootEvent.PackageChanged(packageName)
                            else -> null
                        }

                    event?.let { eventChannel.trySend(it) }
                }
            }

        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
        context.registerReceiver(receiver, filter)
        return receiver
    }
}
