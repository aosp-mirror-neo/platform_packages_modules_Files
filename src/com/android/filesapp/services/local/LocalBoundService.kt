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

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.LocalServiceBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * An Android [Service] that exposes the [LocalService] interface.
 *
 * This service is non-exported and runs within the application's process. As a result, all method
 * calls on the [LocalService] interface are executed directly in-process, bypassing the need for
 * AIDL and IPC.
 *
 * The service behaves as a singleton; it is instantiated upon the first client connection and
 * remains active until the last client disconnects, at which point after a short period of time it
 * is terminated by the system.
 */
@AndroidEntryPoint(Service::class)
class LocalBoundService : Hilt_LocalBoundService() {

    @Inject lateinit var localService: LocalServiceImpl

    private val binder = LocalBinder()

    /** Binder class that provides access to the [LocalService] instance. */
    inner class LocalBinder : Binder(), LocalServiceBinder {
        /** Returns the [LocalService] instance associated with this service. */
        override fun getService(): LocalService = localService
    }

    override fun onBind(intent: Intent): IBinder {
        return binder
    }
}
