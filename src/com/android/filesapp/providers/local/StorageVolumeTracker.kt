/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.providers.local

import android.os.Environment
import android.os.storage.StorageManager
import android.util.Log
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Represents a storage volume tracked in the system.
 *
 * Designed to serve both headless filesystem I/O in [LocalDocumentsProvider] and storage volume
 * rendering in the FilesApp UI.
 *
 * @param id The unique identifier of the volume (e.g. [StorageVolumeTracker.PRIMARY_VOLUME_ID] or a
 *   UUID).
 * @param rootDirectory The physical root [File] of the volume, or null if unmounted/inaccessible.
 * @param state The native [Environment] media state string (e.g. [Environment.MEDIA_MOUNTED]).
 * @param isMounted True if the volume is mounted read-write or read-only.
 * @param isReadOnly True if the volume is mounted read-only.
 * @param isPrimary True if this is the primary emulated storage volume.
 */
data class Volume(
    val id: String,
    val rootDirectory: File?,
    val state: String,
    val isMounted: Boolean,
    val isReadOnly: Boolean,
    val isPrimary: Boolean,
)

/**
 * Tracks storage volumes and their physical filesystem root directories.
 *
 * This class listens for media mount/unmount broadcasts and maintains a cache of all storage
 * volumes. Provides mounted filesystem root lookups for [LocalDocumentsProvider] as well as volume
 * queries for UI layers.
 */
class StorageVolumeTracker(
    private val storageManager: StorageManager,
    mountEvents: Flow<Unit>,
    externalScope: CoroutineScope,
) {

    // Used for thread-safe concurrent reads without locking.
    @Volatile private var cache: Map<String, Volume> = emptyMap()

    private val observeJob: Job

    init {
        // Initial synchronous refresh so callers querying getVolumeDirectory(id) immediately after
        // instantiation receive cached volumes without waiting for coroutine dispatch.
        safeUpdateVolumesCache()

        // The flow also emits an initial event upon subscription after receiver registration.
        // This intentional second refresh closes any TOCTOU window between the synchronous
        // init call above and asynchronous broadcast receiver registration.
        observeJob = externalScope.launch { mountEvents.collect { safeUpdateVolumesCache() } }
    }

    private fun safeUpdateVolumesCache() {
        try {
            updateVolumesCache()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Failed to update volumes cache", e)
        }
    }

    /**
     * Refreshes the cache of storage volumes.
     *
     * Unconditionally tracks all volumes returned by [StorageManager] so UI layers can inspect
     * unmounted volumes, while computing [Volume.isMounted] to allow safe disk root lookups.
     */
    private fun updateVolumesCache() {
        cache = buildMap {
            for (volume in storageManager.storageVolumes) {
                val volumeId = if (volume.isPrimary) PRIMARY_VOLUME_ID else volume.uuid ?: continue
                val state = volume.state ?: Environment.MEDIA_UNKNOWN
                val isReadOnly = state == Environment.MEDIA_MOUNTED_READ_ONLY
                val isMounted =
                    volume.directory != null && (state == Environment.MEDIA_MOUNTED || isReadOnly)
                val trackedVolume =
                    Volume(
                        id = volumeId,
                        rootDirectory = volume.directory,
                        state = state,
                        isMounted = isMounted,
                        isReadOnly = isReadOnly,
                        isPrimary = volume.isPrimary,
                    )
                put(volumeId, trackedVolume)
            }
        }
    }

    /**
     * Returns the physical directory for the given volume ID if the volume is mounted.
     *
     * @param volumeId The ID of the volume (e.g., "primary" or a UUID).
     * @return The root directory [File] of the volume, or null if the volume is not found or not
     *   mounted.
     */
    fun getVolumeDirectory(volumeId: String): File? {
        return cache[volumeId]?.takeIf { it.isMounted }?.rootDirectory
    }

    /**
     * Returns the tracked [Volume] for the given volume ID, regardless of mount state.
     *
     * @param volumeId The ID of the volume (e.g., "primary" or a UUID).
     * @return The [Volume] metadata, or null if the volume is not present in [StorageManager].
     */
    fun getVolume(volumeId: String): Volume? {
        return cache[volumeId]
    }

    /**
     * Returns all tracked storage volumes.
     *
     * @param includeUnmounted If true, returns all volumes regardless of mount state; if false,
     *   returns only currently mounted volumes.
     */
    fun getVolumes(includeUnmounted: Boolean = true): List<Volume> {
        return if (includeUnmounted) {
            cache.values.toList()
        } else {
            cache.values.filter { it.isMounted }
        }
    }

    /** Stops observing storage mount broadcast events and cancels background updates. */
    fun stop() {
        observeJob.cancel()
    }

    companion object {
        private const val TAG = "StorageVolumeTracker"
        const val PRIMARY_VOLUME_ID = "primary"
    }
}
