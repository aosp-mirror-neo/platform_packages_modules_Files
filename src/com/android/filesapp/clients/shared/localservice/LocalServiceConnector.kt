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
import android.util.Log
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.LocalServiceBinder
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An activity-retained connector that manages the binding lifecycle of the [LocalService]
 * implementation.
 *
 * This allows ViewModels and other backend-facing components to observe the active [LocalService]
 * instance, which is dynamically resolved via the Android Manifest.
 *
 * Scoped to [ActivityRetainedScoped] so that each activity window receives its own isolated
 * [ServiceConnection] instance. Android OS automatically reference counts distinct connections
 * across multiple windows, keeping the service alive as long as any window is open.
 *
 * [ActivityRetainedLifecycle] ensures that the connection survives configuration changes (e.g.
 * screen rotations) and is only unbound when the activity window is permanently destroyed.
 */
@ActivityRetainedScoped
class LocalServiceConnector
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    activityRetainedLifecycle: ActivityRetainedLifecycle,
) {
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

    init {
        val intent = Intent(BIND_ACTION)
        intent.setPackage(context.packageName)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        Log.d(TAG, "Binding to LocalService")

        activityRetainedLifecycle.addOnClearedListener {
            try {
                context.unbindService(connection)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Service was not registered", e)
            }
            _service.value = null
            Log.d(TAG, "Unbinding from LocalService")
        }
    }

    companion object {
        private const val TAG = "LocalServiceConnector"
        private const val BIND_ACTION = "com.android.filesapp.BIND_LOCAL_SERVICE"
    }
}
