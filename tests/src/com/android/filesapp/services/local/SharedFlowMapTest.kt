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

import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class SharedFlowMapTest {

    @Test
    fun getOrCreateSharedFlow_sharesFlowAndCaches() = runTest {
        var factoryCalls = 0
        val map = SharedFlowMap<Int, Int>(backgroundScope, 0.milliseconds)
        fun createFlow(key: Int): Flow<Int> {
            return map.getOrCreateSharedFlow(key) {
                factoryCalls++
                flow {
                    delay(5.milliseconds)
                    emit(key)
                    delay(5.milliseconds)
                    emit(key * 2)
                }
            }
        }

        // Three flows, two keys: should only start two shared flows.
        val r1 = mutableListOf<Int>()
        val r2 = mutableListOf<Int>()
        val r3 = mutableListOf<Int>()
        val job =
            backgroundScope.launch {
                launch { createFlow(10).toList(r1) }
                launch { createFlow(10).toList(r2) }
                launch { createFlow(20).toList(r3) }
            }
        advanceTimeBy(5.milliseconds)

        assertThat(factoryCalls).isEqualTo(2)
        assertThat(map.size).isEqualTo(2)

        // After 15ms, three flows should have collected all values.
        advanceTimeBy(10.milliseconds)

        assertThat(r1).containsExactly(10, 20)
        assertThat(r2).containsExactly(10, 20)
        assertThat(r3).containsExactly(20, 40)

        // Cancelling collection should remove all subscribers.
        job.cancel()
        advanceTimeBy(1.milliseconds)

        assertThat(map.size).isEqualTo(0)
    }

    @Test
    fun getOrCreateSharedFlow_cancelsAfterTimeout() = runTest {
        var cancelled = false
        val map = SharedFlowMap<String, Int>(backgroundScope, 100.milliseconds)
        fun createFlow(key: String): Flow<Int> {
            return map.getOrCreateSharedFlow(key) {
                flow {
                    try {
                        delay(1000.milliseconds)
                    } finally {
                        cancelled = true
                    }
                }
            }
        }

        // One job started and immediately finished: the shared flow is still active within the
        // timeout period.
        val job1 = backgroundScope.launch { createFlow("k").collect {} }
        advanceTimeBy(1.milliseconds)
        job1.cancel()
        advanceTimeBy(49.milliseconds)

        assertThat(map.size).isEqualTo(1)
        assertThat(cancelled).isFalse()

        // Second job started within the timeout period: the shared flow is active.
        val job2 = backgroundScope.launch { createFlow("k").collect {} }
        advanceTimeBy(100.milliseconds)

        assertThat(map.size).isEqualTo(1)
        assertThat(cancelled).isFalse()

        // Second job cancelled: the shared flow is still active within the timeout period.
        job2.cancel()
        advanceTimeBy(1.milliseconds)

        assertThat(map.size).isEqualTo(1)
        assertThat(cancelled).isFalse()

        // Timeout reached: the shared flow should finish.
        advanceTimeBy(100.milliseconds)

        assertThat(map.size).isEqualTo(0)
        assertThat(cancelled).isTrue()
    }

    @Test
    fun getOrCreateStateFlow_emitsInitialValueAndUpdates() = runTest {
        val map = SharedFlowMap<String, Int>(backgroundScope, 100.milliseconds)
        val r = mutableListOf<Int>()
        backgroundScope.launch {
            map.getOrCreateStateFlow("k", 1) {
                    flow {
                        delay(10.milliseconds)
                        emit(2)
                    }
                }
                .toList(r)
        }

        // Initial state value should be collected.
        advanceTimeBy(1.milliseconds)

        assertThat(r).containsExactly(1)

        // The new value after the initial value.
        advanceTimeBy(10.milliseconds)

        assertThat(r).containsExactly(1, 2).inOrder()
    }
}
