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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class StorageMountEventsTest {

    private val context: Context = mock()

    @Test
    fun observeStorageMountEvents_registersAndUnregistersBroadcastReceiver() = runTest {
        val flow = context.observeStorageMountEvents()
        val receiverCaptor = argumentCaptor<BroadcastReceiver>()

        val job = backgroundScope.launch { flow.collect {} }
        runCurrent()
        job.cancel()
        runCurrent()

        verify(context)
            .registerReceiver(
                receiverCaptor.capture(),
                any<IntentFilter>(),
                eq(Context.RECEIVER_NOT_EXPORTED),
            )
        verify(context).unregisterReceiver(receiverCaptor.firstValue)
    }

    @Test
    fun observeStorageMountEvents_emitsWhenMediaMountedBroadcastReceived() = runTest {
        val emissions = mutableListOf<Unit>()
        val flow = context.observeStorageMountEvents()
        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        backgroundScope.launch { flow.collect { emissions.add(it) } }
        runCurrent()
        verify(context)
            .registerReceiver(
                receiverCaptor.capture(),
                any<IntentFilter>(),
                eq(Context.RECEIVER_NOT_EXPORTED),
            )
        val receiver = receiverCaptor.firstValue
        val intent =
            Intent(Intent.ACTION_MEDIA_MOUNTED).apply { data = Uri.parse("file:///sdcard") }

        receiver.onReceive(context, intent)
        runCurrent()

        assertThat(emissions).hasSize(2)
    }

    @Test
    fun observeStorageMountEvents_survivesIllegalArgumentExceptionOnUnregister() = runTest {
        val flow = context.observeStorageMountEvents()
        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        val job = backgroundScope.launch { flow.collect {} }
        runCurrent()
        verify(context)
            .registerReceiver(
                receiverCaptor.capture(),
                any<IntentFilter>(),
                eq(Context.RECEIVER_NOT_EXPORTED),
            )
        val receiver = receiverCaptor.firstValue
        doThrow(IllegalArgumentException("Receiver not registered"))
            .whenever(context)
            .unregisterReceiver(receiver)

        job.cancel()
        runCurrent()

        verify(context).unregisterReceiver(receiver)
    }
}
