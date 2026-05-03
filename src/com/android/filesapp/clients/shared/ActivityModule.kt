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

package com.android.filesapp.clients.shared

import android.content.ContentResolver
import android.content.Context
import android.util.Log
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Main
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * A central Hilt module for defining the lifecycle and scope of application-wide dependencies.
 * Components provided here are scoped to the activity's lifetime, ensuring they survive
 * configuration changes like screen rotations.
 */
@Module
@InstallIn(ActivityRetainedComponent::class)
class ActivityModule {

    companion object {
        val TAG: String = "FilesAppActivityModule"
    }

    @Provides
    @ActivityRetainedScoped
    fun provideSelection(impl: SelectionImpl<Item>): Selection<Item> = impl

    /** TODO(b/466858418): Make the contentResolver user dependent in the future. */
    @Provides
    fun provideContentResolver(@ApplicationContext context: Context): ContentResolver =
        context.contentResolver

    /**
     * Provider for the activity-retained [CoroutineScope] that governs background work on a
     * background dispatcher. This scope survives configuration changes but is cancelled when the
     * activity is destroyed, ensuring background tasks are tied to the UI lifetime.
     */
    @Provides
    @ActivityRetainedScoped
    @ActivityBackground
    fun provideActivityBackgroundScope(
        activityRetainedLifecycle: ActivityRetainedLifecycle,
        @Background dispatcher: CoroutineDispatcher,
    ): CoroutineScope {
        Log.d(TAG, "Initializing ActivityBackgroundScope")
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        activityRetainedLifecycle.addOnClearedListener {
            Log.d(TAG, "Lifecycle is ending, cancelling ActivityBackgroundScope")
            scope.cancel()
        }

        return scope
    }

    /**
     * Provider for the activity-retained [CoroutineScope] that governs main-dispatcher work. This
     * scope survives configuration changes but is cancelled when the activity is destroyed,
     * ensuring UI-related tasks are tied to the UI lifetime.
     */
    @Provides
    @ActivityRetainedScoped
    @ActivityMain
    fun provideActivityMainScope(
        activityRetainedLifecycle: ActivityRetainedLifecycle,
        @Main dispatcher: CoroutineDispatcher,
    ): CoroutineScope {
        Log.d(TAG, "Initializing ActivityMainScope")
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        activityRetainedLifecycle.addOnClearedListener {
            Log.d(TAG, "Lifecycle is ending, cancelling ActivityMainScope")
            scope.cancel()
        }

        return scope
    }

    @Provides
    @ActivityRetainedScoped
    fun provideUserMonitor(
        @ApplicationContext context: Context,
        @Background dispatcher: CoroutineDispatcher,
        @ActivityBackground scope: CoroutineScope,
    ): UserMonitor = UserMonitor(context, dispatcher, scope)
}
