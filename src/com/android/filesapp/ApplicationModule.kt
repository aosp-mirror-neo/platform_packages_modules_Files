/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.android.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp

import android.content.Context
import android.util.Log
import com.android.filesapp.shared.ApplicationBackground
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.Main
import com.android.filesapp.shared.network.NetworkMonitor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Injection Module that provides access to objects bound to the [FilesApplication].
 *
 * These can be injected by requesting the type with the [ApplicationOwned] qualifier.
 *
 * The module outlives the individual activities (and survives configuration changes), and is NOT
 * bound to a single FilesApp session. These dependencies are shared across the entire application,
 * including the local bound service, other services, and all spawned activities.
 *
 * Note: Jobs that are launched in the [CoroutineScope] provided by this module will continue to run
 * until the Application's process is stopped.
 */
@Module
@InstallIn(SingletonComponent::class)
class ApplicationModule {

    /** Background dispatcher for IO-bound work. */
    @Provides @Background fun provideBackgroundDispatcher(): CoroutineDispatcher = Dispatchers.IO

    /** Main dispatcher for the main execution environment. */
    @Provides @Main fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main.immediate

    /**
     * Provider for the application-wide [CoroutineScope]. This scope is shared across the entire
     * application process, including services and activities.
     */
    @Provides
    @Singleton
    @ApplicationBackground
    fun provideApplicationBackgroundScope(
        @Background dispatcher: CoroutineDispatcher
    ): CoroutineScope {
        Log.d(TAG, "Initializing ApplicationBackgroundScope")
        return CoroutineScope(SupervisorJob() + dispatcher)
    }

    /**
     * Provider for the [NetworkMonitor]. This is lazily initialized only when requested to save on
     * initialization costs of this module. The NetworkMonitor is shared across the entire
     * application, providing a consistent network status to the local bound service, other
     * services, and activities.
     */
    @Provides
    @Singleton
    fun provideNetworkMonitor(
        @ApplicationContext context: Context,
        @ApplicationBackground scope: CoroutineScope,
    ): NetworkMonitor {
        Log.d(
            NetworkMonitor.TAG,
            "NetworkMonitor requested, but not yet initialized. Initializing NetworkMonitor.",
        )
        return NetworkMonitor(context, scope)
    }

    companion object {
        const val TAG: String = "ApplicationModule"
    }
}
