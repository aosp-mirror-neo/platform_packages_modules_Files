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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.LocalServiceBinder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A singleton connector that manages the binding lifecycle of the [LocalService] implementation.
 *
 * This allows ViewModels and other backend-facing components to observe the active [LocalService]
 * instance, which is dynamically resolved via the Android Manifest.
 */
@Singleton
class LocalServiceConnector
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    private val _service = MutableStateFlow<LocalService?>(null)
    /** Emits the currently active [LocalService] or null if the service is not connected. */
    val service: StateFlow<LocalService?> = _service.asStateFlow()

    private val connection =
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                _service.value = (binder as? LocalServiceBinder)?.getService()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                _service.value = null
            }
        }

    /** Binds to the [LocalService] based on the defined Intent action. */
    fun bind() {
        val intent = Intent("com.android.filesapp.BIND_LOCAL_SERVICE")
        intent.setPackage(context.packageName)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    /** Unbinds the [LocalService]. */
    fun unbind() {
        context.unbindService(connection)
        _service.value = null
    }
}
