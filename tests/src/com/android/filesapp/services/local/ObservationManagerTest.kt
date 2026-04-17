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
import android.net.Uri
import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.ItemId
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ObservationManagerTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var serviceScope: TestScope
    private lateinit var fakeObserverFactory: FakeObserverFactory
    private lateinit var observationManager: ObservationManager
    private val userHandle = UserHandle.of(0)

    @Before
    fun setup() {
        serviceScope = TestScope(testDispatcher)
        fakeObserverFactory = FakeObserverFactory()
        observationManager = ObservationManager(fakeObserverFactory, serviceScope)
    }

    @After
    fun tearDown() {
        serviceScope.cancel()
    }

    @Test
    fun observeLocalFile_emitsOnEvent() =
        runTest(testDispatcher) {
            val path = "/test/path.txt"
            val itemId = ItemId("test_source", "test_id", 0)

            var emittedCount = 0
            val job =
                backgroundScope.launch(testDispatcher) {
                    observationManager.observeLocalFile(userHandle, itemId, path).collect {
                        emittedCount++
                    }
                }

            // Wait for observer to register
            advanceTimeBy(100)

            // Trigger event
            fakeObserverFactory.triggerFileEvent(path)

            // Wait for emission
            advanceTimeBy(100)

            assertThat(emittedCount).isEqualTo(1)

            // Ensure handle start was called
            val handle = fakeObserverFactory.getFileHandle(path)
            assertThat(handle).isNotNull()
            assertThat(handle?.isStarted).isTrue()

            job.cancelAndJoin()
        }

    @Test
    fun observeContentUri_emitsOnEvent() =
        runTest(testDispatcher) {
            val uri = Uri.parse("content://com.example.provider/items/1")

            var emittedCount = 0
            val job =
                backgroundScope.launch(testDispatcher) {
                    observationManager.observeContentUri(userHandle, uri).collect { emittedCount++ }
                }

            advanceTimeBy(100) // Let the observer register

            // Manually notify change
            fakeObserverFactory.triggerUriEvent(uri)

            advanceTimeBy(100)

            assertThat(emittedCount).isEqualTo(1)

            val handle = fakeObserverFactory.getUriHandle(uri)
            assertThat(handle).isNotNull()
            assertThat(handle?.isStarted).isTrue()

            job.cancelAndJoin()
        }

    @Test
    fun observeContentUri_keyedByUri() {
        val uri = Uri.parse("content://com.example.provider/items/shared")

        val flow1 = observationManager.observeContentUri(userHandle, uri)
        val flow2 = observationManager.observeContentUri(userHandle, uri)

        assertThat(flow1).isSameInstanceAs(flow2)
    }

    @Test
    fun observeBroadcast_emitsOnEvent() =
        runTest(testDispatcher) {
            val type = ObservationManager.BroadcastType.VolumeChanges

            val receivedIntentActions = mutableListOf<String?>()
            val job =
                backgroundScope.launch(testDispatcher) {
                    observationManager.observeBroadcast(userHandle, type).collect { intent ->
                        receivedIntentActions.add(intent.action)
                    }
                }

            advanceTimeBy(100)

            fakeObserverFactory.triggerBroadcastEvent(type.key, Intent(Intent.ACTION_MEDIA_MOUNTED))
            fakeObserverFactory.triggerBroadcastEvent(
                type.key,
                Intent(Intent.ACTION_MEDIA_UNMOUNTED),
            )

            advanceTimeBy(100)

            assertThat(receivedIntentActions)
                .isEqualTo(listOf(Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED))

            val handle = fakeObserverFactory.getBroadcastHandle(type.key)
            assertThat(handle).isNotNull()
            assertThat(handle?.isStarted).isTrue()

            job.cancelAndJoin()
        }

    @Test
    fun multipleBroadcastSubscribers_shareSameFlow() {
        val type = ObservationManager.BroadcastType.VolumeChanges

        val flow1 = observationManager.observeBroadcast(userHandle, type)
        val flow2 = observationManager.observeBroadcast(userHandle, type)

        assertThat(flow1).isSameInstanceAs(flow2)
    }

    @Test
    fun multipleSubscribers_shareSameFlow() {
        val itemId = ItemId("test_source", "shared_id", 0)
        val path = "/fake/path"

        val flow1 = observationManager.observeLocalFile(userHandle, itemId, path)
        val flow2 = observationManager.observeLocalFile(userHandle, itemId, path)

        // They should be the exact same flow instance since it was cached
        assertThat(flow1).isSameInstanceAs(flow2)
    }

    @Test
    fun observerCleanedUp_afterTimeout() =
        runTest(testDispatcher) {
            val path = "/test/cleanup.txt"
            val itemId = ItemId("test_source", "cleanup_id", 0)

            val job =
                launch(testDispatcher) {
                    observationManager.observeLocalFile(userHandle, itemId, path).collect {}
                }

            advanceTimeBy(100)

            val handle = fakeObserverFactory.getFileHandle(path)
            assertThat(handle?.isStarted).isTrue()

            job.cancelAndJoin()

            // Advance past OBSERVER_TIMEOUT (5000ms)
            advanceTimeBy(6000)

            assertThat(handle?.isStopped).isTrue()
        }

    class FakeObserverHandle : ObserverHandle {
        var isStarted = false
        var isStopped = false

        override fun start() {
            isStarted = true
        }

        override fun stop() {
            isStopped = true
        }
    }

    class FakeObserverFactory : ObserverFactory {
        private val fileCallbacks = mutableMapOf<String, () -> Unit>()
        private val uriCallbacks = mutableMapOf<Uri, () -> Unit>()
        private val broadcastCallbacks = mutableMapOf<String, (Intent) -> Unit>()

        private val fileHandles = mutableMapOf<String, FakeObserverHandle>()
        private val uriHandles = mutableMapOf<Uri, FakeObserverHandle>()
        private val broadcastHandles = mutableMapOf<String, FakeObserverHandle>()

        override fun createFileObserver(path: String, onEvent: () -> Unit): ObserverHandle {
            fileCallbacks[path] = onEvent
            val handle = FakeObserverHandle()
            fileHandles[path] = handle
            return handle
        }

        override fun createContentObserver(
            userHandle: UserHandle,
            uri: Uri,
            onEvent: () -> Unit,
        ): ObserverHandle {
            uriCallbacks[uri] = onEvent
            val handle = FakeObserverHandle()
            uriHandles[uri] = handle
            return handle
        }

        override fun createBroadcastObserver(
            userHandle: UserHandle,
            filter: IntentFilter,
            onEvent: (Intent) -> Unit,
        ): ObserverHandle {
            val action =
                filter.actionsIterator()?.let { if (it.hasNext()) it.next() else "unknown" }
                    ?: "unknown"
            // Use key from VolumeChanges if it matches
            val volumeFilter = ObservationManager.BroadcastType.VolumeChanges.toFilter()
            val volumeAction = volumeFilter.actionsIterator()?.next()
            val key =
                if (action == volumeAction) ObservationManager.BroadcastType.VolumeChanges.key
                else throw IllegalArgumentException("unsupported in FakeObserverFactory: $action")

            broadcastCallbacks[key] = onEvent
            val handle = FakeObserverHandle()
            broadcastHandles[key] = handle
            return handle
        }

        fun triggerFileEvent(path: String) {
            fileCallbacks[path]?.invoke()
        }

        fun triggerUriEvent(uri: Uri) {
            uriCallbacks[uri]?.invoke()
        }

        fun triggerBroadcastEvent(key: String, intent: Intent) {
            broadcastCallbacks[key]?.invoke(intent)
        }

        fun getFileHandle(path: String): FakeObserverHandle? = fileHandles[path]

        fun getUriHandle(uri: Uri): FakeObserverHandle? = uriHandles[uri]

        fun getBroadcastHandle(key: String): FakeObserverHandle? = broadcastHandles[key]
    }
}
