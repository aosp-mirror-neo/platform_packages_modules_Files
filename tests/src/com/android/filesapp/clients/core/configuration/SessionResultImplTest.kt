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

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.shared.capability.UriResolvable
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SessionResultImplTest {

    private lateinit var session: Session
    private lateinit var sessionResultImpl: SessionResultImpl

    @Before
    fun setUp() {
        session = Session()
        // Initialize as a GetContent intent.
        session.initialize(RuntimeConfiguration(type = SessionType.GetContent))
        sessionResultImpl = SessionResultImpl(session)
    }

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

    @Test
    fun finishWithUriResolvers_emptyList_completesWithCancelledEvent() = runTest {
        sessionResultImpl.finishWithUriResolvers(emptyList(), redacted = false)
        val result = sessionResultImpl.awaitResult()

        assertThat(result).isEqualTo(ResultEvent.Cancelled)
    }

    @Test
    fun finishWithUriResolvers_validCapabilities_completesWithSuccessEvent() = runTest {
        val uri = Uri.parse("content://com.example/test")
        val resolvables = listOf(UriResolvable { _ -> uri })

        sessionResultImpl.finishWithUriResolvers(resolvables, redacted = false)
        val result = sessionResultImpl.awaitResult()

        assertThat(result).isInstanceOf(ResultEvent.Success::class.java)

        val intent = (result as ResultEvent.Success).intent
        assertThat(intent.data).isEqualTo(uri)
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun finishWithUriResolvers_redactedTrue_passesRedactionToResolvable() = runTest {
        val uri = Uri.parse("content://com.example/test-redacted")
        val resolvable = mock<UriResolvable>()
        whenever(resolvable.resolve(redacted = eq(true))).doReturn(uri)

        sessionResultImpl.finishWithUriResolvers(listOf(resolvable), redacted = true)
        val result = sessionResultImpl.awaitResult()

        verify(resolvable).resolve(redacted = eq(true))
        assertThat(result).isInstanceOf(ResultEvent.Success::class.java)
    }
}
