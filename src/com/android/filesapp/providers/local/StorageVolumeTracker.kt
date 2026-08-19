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
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Represents the current lifecycle state of a storage volume. */
sealed interface VolumeState {
    /** Volume is mounted and has a resolved physical canonical [path]. */
    data class Mounted(val path: Path, val isReadOnly: Boolean) : VolumeState

    /**
     * Volume is unmounted, absent, or inaccessible.
     *
     * This state encompasses:
     * - **Unmounted**: Media is physically present but intentionally detached (e.g.
     *   [Environment.MEDIA_UNMOUNTED]).
     * - **Absent**: Physical media is missing (e.g. [Environment.MEDIA_REMOVED]).
     * - **Inaccessible**: Media is present but I/O is blocked by the OS (e.g.
     *   [Environment.MEDIA_CHECKING], [Environment.MEDIA_UNMOUNTABLE]) or physical root
     *   canonicalization failed.
     */
    data class Unmounted(val state: String) : VolumeState
}

/**
 * Represents a storage volume tracked in the system.
 *
 * Designed to serve both headless filesystem I/O in [LocalDocumentsProvider] and storage volume
 * rendering in the FilesApp UI.
 *
 * @param id The unique identifier of the volume (e.g. [StorageVolumeTracker.PRIMARY_VOLUME_ID] or a
 *   UUID).
 * @param state The structured [VolumeState] enforcing that the canonical directory [Path] is only
 *   accessible when mounted.
 * @param isPrimary True if this is the primary emulated storage volume.
 */
data class Volume(val id: String, val state: VolumeState, val isPrimary: Boolean)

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
        // Initial synchronous refresh so callers querying getVolumePath(id) immediately after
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
     * unmounted volumes, while strictly computing the [VolumeState] to allow safe disk root
     * lookups.
     */
    private fun updateVolumesCache() {
        cache = buildMap {
            for (volume in storageManager.storageVolumes) {
                val volumeId = if (volume.isPrimary) PRIMARY_VOLUME_ID else volume.uuid ?: continue
                val state = volume.state ?: Environment.MEDIA_UNKNOWN
                val isReadOnly = state == Environment.MEDIA_MOUNTED_READ_ONLY

                val canonicalPath =
                    volume.directory?.let {
                        try {
                            it.canonicalFile.toPath()
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Log.w(TAG, "Failed to resolve canonical root for volume: $volumeId", e)
                            null
                        }
                    }

                val isMounted =
                    canonicalPath != null && (state == Environment.MEDIA_MOUNTED || isReadOnly)
                val volumeState =
                    if (isMounted) {
                        VolumeState.Mounted(canonicalPath, isReadOnly)
                    } else {
                        VolumeState.Unmounted(state)
                    }
                val trackedVolume =
                    Volume(id = volumeId, state = volumeState, isPrimary = volume.isPrimary)
                put(volumeId, trackedVolume)
            }
        }
    }

    /**
     * Returns the physical directory for the given volume ID if the volume is mounted.
     *
     * @param volumeId The ID of the volume (e.g., "primary" or a UUID).
     * @return The natively canonicalized root [Path] of the volume, or null if the volume is not
     *   found or not mounted.
     */
    fun getVolumePath(volumeId: String): Path? {
        val state = cache[volumeId]?.state
        return if (state is VolumeState.Mounted) state.path else null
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
            cache.values.filter { it.state is VolumeState.Mounted }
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
