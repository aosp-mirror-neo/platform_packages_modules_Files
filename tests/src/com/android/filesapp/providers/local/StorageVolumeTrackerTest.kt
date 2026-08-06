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
import android.os.storage.StorageVolume
import com.android.filesapp.providers.local.StorageVolumeTracker.Companion.PRIMARY_VOLUME_ID
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class StorageVolumeTrackerTest {

    private lateinit var mockStorageManager: StorageManager
    private lateinit var mountEvents: MutableSharedFlow<Unit>
    private lateinit var tracker: StorageVolumeTracker

    @Before
    fun setUp() {
        mockStorageManager = mock<StorageManager>()
        mountEvents = MutableSharedFlow()
    }

    private fun createTracker(scope: CoroutineScope): StorageVolumeTracker {
        return StorageVolumeTracker(mockStorageManager, mountEvents, scope)
    }

    @Test
    fun init_cachesMountedPrimaryVolume() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isEqualTo(mountedDir)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isReadOnly).isFalse()
    }

    @Test
    fun init_cachesReadOnlyVolumes() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED_READ_ONLY)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isEqualTo(mountedDir)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isReadOnly).isTrue()
    }

    @Test
    fun init_cachesMountedSecondaryVolumeWithUuid() = runTest {
        val mountedDir = File(SECONDARY_ROOT)
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(false)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockVolume.uuid).thenReturn(SECONDARY_UUID)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(SECONDARY_UUID)).isEqualTo(mountedDir)
        assertThat(tracker.getVolume(SECONDARY_UUID)?.isReadOnly).isFalse()
    }

    @Test
    fun init_ignoresSecondaryVolumeWithoutUuid() = runTest {
        val mountedDir = File(NO_UUID_ROOT)
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(false)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockVolume.uuid).thenReturn(null)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolumeDirectory(SECONDARY_UUID)).isNull()
    }

    @Test
    fun init_cachesVolumesWithoutDirectoryWithNullRoot() = runTest {
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockVolume.directory).thenReturn(null)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.rootDirectory).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isMounted).isFalse()
    }

    @Test
    fun init_tracksUnmountedVolumes_butGetVolumeDirectoryReturnsNull() = runTest {
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.directory).thenReturn(File(UNMOUNTED_ROOT))
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_UNKNOWN)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isMounted).isFalse()
        assertThat(tracker.getVolumes(includeUnmounted = true)).hasSize(1)
        assertThat(tracker.getVolumes(includeUnmounted = false)).isEmpty()
    }

    @Test
    fun init_nullVolumeState_defaultsToMediaUnknownAndUnmounted() = runTest {
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(File(PRIMARY_ROOT))
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(null)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state).isEqualTo(Environment.MEDIA_UNKNOWN)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isMounted).isFalse()
    }

    @Test
    fun init_survivesGenericException() = runTest {
        whenever(mockStorageManager.storageVolumes)
            .thenThrow(RuntimeException("Simulated IPC Crash in Init"))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
    }

    @Test
    fun mountEvents_triggersRefresh() = runTest {
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())
        tracker = createTracker(backgroundScope)
        runCurrent()
        val mockVolume = mock<StorageVolume>()
        val mountedDir = File(PRIMARY_ROOT)
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()

        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isEqualTo(mountedDir)
    }

    @Test
    fun mountEvents_cachesVolumesWithoutDirectoryWithNullRoot() = runTest {
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockVolume.directory).thenReturn(null)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.rootDirectory).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isMounted).isFalse()
    }

    @Test
    fun mountEvents_evictsStaleVolumesWhenEjected() = runTest {
        val mountedDir = File(STALE_ROOT)
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(false)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockVolume.uuid).thenReturn(STALE_UUID)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(STALE_UUID)).isEqualTo(mountedDir)
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())

        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(STALE_UUID)).isNull()
    }

    @Test
    fun mountEvents_propagatesCancellationExceptionAndStops() = runTest {
        val mockVolume = mock<StorageVolume>()
        val mountedDir = File(PRIMARY_ROOT)
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockStorageManager.storageVolumes)
            .thenReturn(emptyList())
            .thenThrow(CancellationException("Simulated Cancellation"))
            .thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()

        // Triggers the CancellationException inside the coroutine loop, causing it to exit.
        // The flow collection correctly rethrows it, causing the CoroutineScope/Job to cleanly
        // terminate.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()

        // Because the coroutine is now dead, this emission will be ignored, and the mockVolume
        // will never be parsed.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
    }

    @Test
    fun mountEvents_survivesGenericException() = runTest {
        val mockVolume = mock<StorageVolume>()
        val mountedDir = File(PRIMARY_ROOT)
        whenever(mockVolume.directory).thenReturn(mountedDir)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockStorageManager.storageVolumes)
            .thenReturn(emptyList())
            .thenThrow(RuntimeException("Simulated IPC Crash in Coroutine"))
            .thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()

        // Triggers a standard Exception inside the coroutine loop.
        // The flow collection catches and suppresses it, keeping the CoroutineScope/Job alive.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()

        // Because the coroutine is still alive, this emission is processed normally.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isEqualTo(mountedDir)
    }

    @Test
    fun getVolumeAndGetVolumeDirectory_unknownVolumeId_returnsNull() = runTest {
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolume("non_existent_id")).isNull()
        assertThat(tracker.getVolumeDirectory("non_existent_id")).isNull()
    }

    @Test
    fun getVolumes_returnsBothMountedAndUnmountedVolumes() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mountedVolume = mock<StorageVolume>()
        whenever(mountedVolume.directory).thenReturn(mountedDir)
        whenever(mountedVolume.isPrimary).thenReturn(true)
        whenever(mountedVolume.state).thenReturn(Environment.MEDIA_MOUNTED)

        val unmountedVolume = mock<StorageVolume>()
        whenever(unmountedVolume.directory).thenReturn(File(UNMOUNTED_ROOT))
        whenever(unmountedVolume.isPrimary).thenReturn(false)
        whenever(unmountedVolume.uuid).thenReturn(SECONDARY_UUID)
        whenever(unmountedVolume.state).thenReturn(Environment.MEDIA_UNMOUNTED)

        whenever(mockStorageManager.storageVolumes)
            .thenReturn(listOf(mountedVolume, unmountedVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumes(includeUnmounted = true)).hasSize(2)
        assertThat(tracker.getVolumes(includeUnmounted = false)).hasSize(1)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.isMounted).isTrue()
        assertThat(tracker.getVolume(SECONDARY_UUID)?.isMounted).isFalse()
        assertThat(tracker.getVolumeDirectory(SECONDARY_UUID)).isNull()
    }

    @Test
    fun getVolumes_allVolumesUnmounted_returnsEmptyWhenFiltered() = runTest {
        val mockVolume1 = mock<StorageVolume>()
        whenever(mockVolume1.directory).thenReturn(File(PRIMARY_ROOT))
        whenever(mockVolume1.isPrimary).thenReturn(true)
        whenever(mockVolume1.state).thenReturn(Environment.MEDIA_UNMOUNTED)

        val mockVolume2 = mock<StorageVolume>()
        whenever(mockVolume2.directory).thenReturn(File(SECONDARY_ROOT))
        whenever(mockVolume2.isPrimary).thenReturn(false)
        whenever(mockVolume2.uuid).thenReturn(SECONDARY_UUID)
        whenever(mockVolume2.state).thenReturn(Environment.MEDIA_EJECTING)

        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume1, mockVolume2))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumes(includeUnmounted = false)).isEmpty()
        assertThat(tracker.getVolumes(includeUnmounted = true)).hasSize(2)
    }

    @Test
    fun stop_cancelsObservationJob() = runTest {
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())
        tracker = createTracker(backgroundScope)
        runCurrent()

        tracker.stop()
        mountEvents.emit(Unit)
        runCurrent()

        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(File(PRIMARY_ROOT))
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.state).thenReturn(Environment.MEDIA_MOUNTED)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumeDirectory(PRIMARY_VOLUME_ID)).isNull()
    }

    companion object {
        private const val PRIMARY_ROOT = "/storage/emulated/0"
        private const val SECONDARY_UUID = "ABCD-1234"
        private const val SECONDARY_ROOT = "/storage/ABCD-1234"
        private const val STALE_UUID = "XYZ-999"
        private const val STALE_ROOT = "/storage/XYZ-999"
        private const val UNMOUNTED_ROOT = "/fake/unmounted/path"
        private const val NO_UUID_ROOT = "/storage/0000-0000"
    }
}
