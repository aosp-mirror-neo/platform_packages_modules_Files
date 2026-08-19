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
import java.io.IOException
import kotlin.test.assertFailsWith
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
        val mockVolume = createMockVolume(mountedDir, primary = true)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID))
            .isEqualTo(mountedDir.canonicalFile.toPath())
        assertThat(
                (tracker.getVolume(PRIMARY_VOLUME_ID)?.state as? VolumeState.Mounted)?.isReadOnly
            )
            .isFalse()
    }

    @Test
    fun init_cachesReadOnlyVolumes() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume =
            createMockVolume(
                mountedDir,
                primary = true,
                volumeState = Environment.MEDIA_MOUNTED_READ_ONLY,
            )
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID))
            .isEqualTo(mountedDir.canonicalFile.toPath())
        assertThat(
                (tracker.getVolume(PRIMARY_VOLUME_ID)?.state as? VolumeState.Mounted)?.isReadOnly
            )
            .isTrue()
    }

    @Test
    fun init_throwsExceptionOnCanonicalization_safelyBypassesAndContinues() = runTest {
        val badDir = mock<File>()
        whenever(badDir.canonicalFile).thenThrow(IOException())

        val badVolume = createMockVolume(badDir, volumeUuid = "bad-uuid")

        val goodDir = File(PRIMARY_ROOT)
        val goodVolume = createMockVolume(goodDir, primary = true)

        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(badVolume, goodVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath("bad-uuid")).isNull()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID))
            .isEqualTo(goodDir.canonicalFile.toPath())
    }

    @Test
    fun init_throwsCancellationException_rethrowsToPreserveStructuredConcurrency() = runTest {
        val cancelledDir = mock<File>()
        whenever(cancelledDir.canonicalFile)
            .thenThrow(CancellationException("Simulated cancellation"))

        val cancelledVolume = createMockVolume(cancelledDir, primary = true)

        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(cancelledVolume))

        assertFailsWith<CancellationException> { createTracker(backgroundScope) }
    }

    @Test
    fun init_cachesMountedSecondaryVolumeWithUuid() = runTest {
        val mountedDir = File(SECONDARY_ROOT)
        val mockVolume = createMockVolume(mountedDir, volumeUuid = SECONDARY_UUID)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath(SECONDARY_UUID))
            .isEqualTo(mountedDir.canonicalFile.toPath())
        assertThat((tracker.getVolume(SECONDARY_UUID)?.state as? VolumeState.Mounted)?.isReadOnly)
            .isFalse()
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

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolumePath(SECONDARY_UUID)).isNull()
    }

    @Test
    fun init_cachesVolumesWithoutDirectoryWithNullRoot() = runTest {
        val mockVolume = createMockVolume(null, primary = true)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
        assertThat((tracker.getVolume(PRIMARY_VOLUME_ID)?.state as? VolumeState.Mounted)?.path)
            .isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state is VolumeState.Mounted).isFalse()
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

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state is VolumeState.Mounted).isFalse()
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

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
        assertThat((tracker.getVolume(PRIMARY_VOLUME_ID)?.state as? VolumeState.Unmounted)?.state)
            .isEqualTo(Environment.MEDIA_UNKNOWN)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state is VolumeState.Mounted).isFalse()
    }

    @Test
    fun init_survivesGenericException() = runTest {
        whenever(mockStorageManager.storageVolumes)
            .thenThrow(RuntimeException("Simulated IPC Crash in Init"))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
    }

    @Test
    fun mountEvents_triggersRefresh() = runTest {
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())
        tracker = createTracker(backgroundScope)
        runCurrent()
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume = createMockVolume(mountedDir, primary = true)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()

        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID))
            .isEqualTo(mountedDir.canonicalFile.toPath())
    }

    @Test
    fun mountEvents_cachesVolumesWithoutDirectoryWithNullRoot() = runTest {
        val mockVolume = createMockVolume(null, primary = true)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
        assertThat((tracker.getVolume(PRIMARY_VOLUME_ID)?.state as? VolumeState.Mounted)?.path)
            .isNull()
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state is VolumeState.Mounted).isFalse()
    }

    @Test
    fun mountEvents_evictsStaleVolumesWhenEjected() = runTest {
        val mountedDir = File(STALE_ROOT)
        val mockVolume = createMockVolume(mountedDir, volumeUuid = STALE_UUID)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumePath(STALE_UUID)).isEqualTo(mountedDir.canonicalFile.toPath())
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())

        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumePath(STALE_UUID)).isNull()
    }

    @Test
    fun mountEvents_propagatesCancellationExceptionAndStops() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume = createMockVolume(mountedDir, primary = true)
        whenever(mockStorageManager.storageVolumes)
            .thenReturn(emptyList())
            .thenThrow(CancellationException("Simulated Cancellation"))
            .thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()

        // Triggers the CancellationException inside the coroutine loop, causing it to exit.
        // The flow collection correctly rethrows it, causing the CoroutineScope/Job to cleanly
        // terminate.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()

        // Because the coroutine is now dead, this emission will be ignored, and the mockVolume
        // will never be parsed.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
    }

    @Test
    fun mountEvents_survivesGenericException() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mockVolume = createMockVolume(mountedDir, primary = true)
        whenever(mockStorageManager.storageVolumes)
            .thenReturn(emptyList())
            .thenThrow(RuntimeException("Simulated IPC Crash in Coroutine"))
            .thenReturn(listOf(mockVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()

        // Triggers a standard Exception inside the coroutine loop.
        // The internal try-catch in updateVolumesCache() safely swallows it,
        // preventing the Flow from crashing and terminating collection.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()

        // Because the coroutine is still alive, this emission is processed normally.
        mountEvents.emit(Unit)
        runCurrent()
        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID))
            .isEqualTo(mountedDir.canonicalFile.toPath())
    }

    @Test
    fun getVolumeAndGetVolumeDirectory_unknownVolumeId_returnsNull() = runTest {
        whenever(mockStorageManager.storageVolumes).thenReturn(emptyList())

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolume("non_existent_id")).isNull()
        assertThat(tracker.getVolumePath("non_existent_id")).isNull()
    }

    @Test
    fun getVolumes_returnsBothMountedAndUnmountedVolumes() = runTest {
        val mountedDir = File(PRIMARY_ROOT)
        val mountedVolume = createMockVolume(mountedDir, primary = true)

        val unmountedVolume =
            createMockVolume(
                File(UNMOUNTED_ROOT),
                volumeUuid = SECONDARY_UUID,
                volumeState = Environment.MEDIA_UNMOUNTED,
            )

        whenever(mockStorageManager.storageVolumes)
            .thenReturn(listOf(mountedVolume, unmountedVolume))

        tracker = createTracker(backgroundScope)
        runCurrent()

        assertThat(tracker.getVolumes(includeUnmounted = true)).hasSize(2)
        assertThat(tracker.getVolumes(includeUnmounted = false)).hasSize(1)
        assertThat(tracker.getVolume(PRIMARY_VOLUME_ID)?.state is VolumeState.Mounted).isTrue()
        assertThat(tracker.getVolume(SECONDARY_UUID)?.state is VolumeState.Mounted).isFalse()
        assertThat(tracker.getVolumePath(SECONDARY_UUID)).isNull()
    }

    @Test
    fun getVolumes_allVolumesUnmounted_returnsEmptyWhenFiltered() = runTest {
        val mockVolume1 =
            createMockVolume(
                File(PRIMARY_ROOT),
                primary = true,
                volumeState = Environment.MEDIA_UNMOUNTED,
            )
        val mockVolume2 =
            createMockVolume(
                File(SECONDARY_ROOT),
                volumeUuid = SECONDARY_UUID,
                volumeState = Environment.MEDIA_EJECTING,
            )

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

        val mockVolume = createMockVolume(File(PRIMARY_ROOT), primary = true)
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        mountEvents.emit(Unit)
        runCurrent()

        assertThat(tracker.getVolumePath(PRIMARY_VOLUME_ID)).isNull()
    }

    private fun createMockVolume(
        dir: File?,
        primary: Boolean = false,
        volumeUuid: String? = null,
        volumeState: String = Environment.MEDIA_MOUNTED,
    ): StorageVolume {
        return mock<StorageVolume>().apply {
            whenever(directory).thenReturn(dir)
            whenever(isPrimary).thenReturn(primary)
            whenever(uuid).thenReturn(volumeUuid)
            whenever(state).thenReturn(volumeState)
        }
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
