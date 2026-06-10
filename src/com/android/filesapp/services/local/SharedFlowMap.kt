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

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * A map that manages shared flows per key. Each flow is a shared flow that is automatically created
 * on first subscription, and is automatically torn down and removed from the map when the last
 * subscriber disconnects.
 *
 * For each unique key, the provided factory function is run exactly once when the first subscriber
 * starts collecting. The flow's state is shared via a [kotlinx.coroutines.flow.MutableStateFlow].
 * When the last subscriber disconnects, the collection coroutine is cancelled and the cached flow
 * entry is safely evicted.
 *
 * @param scope The scope to launch collection coroutines in.
 */
class SharedFlowMap<K : Any, V>(
    private val scope: CoroutineScope,
    private val stopTimeout: Duration,
) {
    private data class SharedFlowEntry<V>(
        val sharedFlow: SharedFlow<V>,
        val job: Job,
        var subscriberCount: Int,
    )

    private val cache = ConcurrentHashMap<K, SharedFlowEntry<V>>()

    val size: Int
        get() = cache.size

    /**
     * Gets or creates a state flow for the given [key], if not exists.
     *
     * @param key The key for which to get or create the flow.
     * @param initialValue The initial value for the state flow when a new entry is created.
     * @param sourceFlowFactory A lambda function that creates a new flow, if not already exists for
     *   the [key].
     * @return A thin wrapper flow collecting the shared from and managing reference counting.
     */
    fun getOrCreateStateFlow(key: K, initialValue: V, sourceFlowFactory: () -> Flow<V>): Flow<V> =
        getOrPut(key, sourceFlowFactory) { MutableStateFlow(initialValue) }

    /**
     * Gets or creates a shared (without an initial value) flow for the given [key], if not exists.
     *
     * @param key The key for which to get or create the flow.
     * @param sourceFlowFactory A lambda function that creates a new flow, if not already exists for
     *   the [key].
     * @return A thin wrapper flow collecting the shared from and managing reference counting.
     */
    fun getOrCreateSharedFlow(key: K, sourceFlowFactory: () -> Flow<V>): Flow<V> =
        getOrPut(key, sourceFlowFactory) { MutableSharedFlow(replay = 0) }

    /**
     * The common base for creating shared or a state flow for the given [key].
     *
     * @param key The key for which to get or create the flow.
     * @param sourceFlowFactory A function that creates the source flow to be collected.
     * @param sharedFlowFactory A function that creates the shared flow collecting the source flow.
     * @return A thin wrapper flow collecting the shared from and managing reference counting.
     */
    private fun getOrPut(
        key: K,
        sourceFlowFactory: () -> Flow<V>,
        sharedFlowFactory: () -> MutableSharedFlow<V>,
    ): Flow<V> = flow {
        val sharedQuery =
            cache.compute(key) { _, existing ->
                existing?.let {
                    it.subscriberCount++
                    it
                }
                    ?: run {
                        val flow = sharedFlowFactory()
                        SharedFlowEntry(
                            sharedFlow = flow,
                            job = scope.launch { sourceFlowFactory().collect(flow) },
                            subscriberCount = 1,
                        )
                    }
            }!!

        try {
            emitAll(sharedQuery.sharedFlow)
        } finally {
            cache.compute(key) { _, existing ->
                existing?.let {
                    if (--it.subscriberCount == 0) {
                        scheduleCleanup(key)
                    }
                }
                existing
            }
        }
    }

    private fun scheduleCleanup(key: K) {
        scope.launch {
            try {
                delay(stopTimeout)
            } finally {
                cache.compute(key) { _, existing ->
                    existing?.let {
                        if (it.subscriberCount == 0) {
                            it.job.cancel()
                            null
                        } else {
                            it
                        }
                    }
                }
            }
        }
    }
}
