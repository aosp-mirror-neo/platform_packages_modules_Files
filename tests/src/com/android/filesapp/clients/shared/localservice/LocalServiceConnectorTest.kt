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

package com.android.filesapp.clients.shared.localservice

import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.lifecycle.RetainedLifecycle
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class LocalServiceConnectorTest {

    private val context: Context = mock { on { packageName }.thenReturn("com.android.filesapp") }
    private val activityRetainedLifecycle: ActivityRetainedLifecycle = mock()

    @Test
    fun testInit_bindsService() {
        LocalServiceConnector(context, activityRetainedLifecycle)

        verify(context).packageName
        verify(context)
            .bindService(any<Intent>(), any<ServiceConnection>(), eq(Context.BIND_AUTO_CREATE))
        verify(activityRetainedLifecycle).addOnClearedListener(any())
    }

    @Test
    fun testOnCleared_unbindsService() {
        val listenerCaptor =
            ArgumentCaptor.forClass(RetainedLifecycle.OnClearedListener::class.java)
        LocalServiceConnector(context, activityRetainedLifecycle)

        verify(activityRetainedLifecycle).addOnClearedListener(listenerCaptor.capture())
        listenerCaptor.value.onCleared()

        verify(context).unbindService(any<ServiceConnection>())
    }

    @Test
    fun testMultipleInstances_haveDistinctConnections() {
        val captor = ArgumentCaptor.forClass(ServiceConnection::class.java)
        val lifecycle1: ActivityRetainedLifecycle = mock()
        val lifecycle2: ActivityRetainedLifecycle = mock()

        LocalServiceConnector(context, lifecycle1)
        LocalServiceConnector(context, lifecycle2)

        verify(context, times(2))
            .bindService(any<Intent>(), captor.capture(), eq(Context.BIND_AUTO_CREATE))
        val connections = captor.allValues
        assertThat(connections[0]).isNotSameInstanceAs(connections[1])
    }

    @Test
    fun testOnCleared_handlesNotRegisteredException() {
        val listenerCaptor =
            ArgumentCaptor.forClass(RetainedLifecycle.OnClearedListener::class.java)
        whenever(context.unbindService(any<ServiceConnection>()))
            .thenThrow(IllegalArgumentException("Service not registered"))

        LocalServiceConnector(context, activityRetainedLifecycle)
        verify(activityRetainedLifecycle).addOnClearedListener(listenerCaptor.capture())
        listenerCaptor.value.onCleared()

        verify(context).unbindService(any<ServiceConnection>())
    }
}
