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

package com.android.filesapp.clients.core.configuration

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class SessionResultImplTest {

    private val sessionResultImpl = SessionResultImpl()

    @Test
    fun cancel_completesWithCancelledEvent() = runTest {
        sessionResultImpl.cancel()
        val result = sessionResultImpl.awaitResult()

        assertThat(result).isEqualTo(ResultEvent.Cancelled)
    }

    @Test
    fun cancel_subsequentCallsAreIgnored() = runTest {
        sessionResultImpl.cancel()
        sessionResultImpl.cancel()

        val result = sessionResultImpl.awaitResult()

        assertThat(result).isEqualTo(ResultEvent.Cancelled)
    }

    @Test
    fun awaitResult_suspendsUntilCancel() = runTest {
        var result: ResultEvent? = null
        val job = launch { result = sessionResultImpl.awaitResult() }

        assertThat(result).isNull()

        sessionResultImpl.cancel()
        job.join()

        assertThat(result).isEqualTo(ResultEvent.Cancelled)
    }
}
