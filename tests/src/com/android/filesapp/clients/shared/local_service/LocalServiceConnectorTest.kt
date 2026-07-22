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
import androidx.lifecycle.LifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class LocalServiceConnectorTest {

    private val context: Context = mock { on { packageName }.thenReturn("com.android.filesapp") }
    private val lifecycleOwner: LifecycleOwner = mock()

    private val connector = LocalServiceConnector(context)

    @Test
    fun testBind_bindsService() {
        connector.onCreate(lifecycleOwner)

        verify(context).packageName
        verify(context)
            .bindService(any<Intent>(), any<ServiceConnection>(), eq(Context.BIND_AUTO_CREATE))
    }

    @Test
    fun testUnbind_unbindsService() {
        connector.onCreate(lifecycleOwner)
        connector.onDestroy(lifecycleOwner)

        verify(context).packageName
        verify(context)
            .bindService(any<Intent>(), any<ServiceConnection>(), eq(Context.BIND_AUTO_CREATE))
        verify(context).unbindService(any<ServiceConnection>())
    }

    @Test
    fun testBindMultipleTimes_bindsEveryTime() {
        connector.onCreate(lifecycleOwner)
        connector.onCreate(lifecycleOwner)
        connector.onCreate(lifecycleOwner)

        verify(context, times(3)).packageName
        verify(context, times(3))
            .bindService(any<Intent>(), any<ServiceConnection>(), eq(Context.BIND_AUTO_CREATE))
    }

    @Test
    fun testUnbindMultipleTimes_unbindsEveryTime() {
        connector.onDestroy(lifecycleOwner)
        connector.onDestroy(lifecycleOwner)

        verify(context, times(2)).unbindService(any<ServiceConnection>())
    }

    @Test
    fun testUnbind_handlesNotRegisteredException() {
        whenever(context.unbindService(any<ServiceConnection>()))
            .thenThrow(IllegalArgumentException("Service not registered"))

        connector.onDestroy(lifecycleOwner)

        verify(context).unbindService(any<ServiceConnection>())
    }
}
