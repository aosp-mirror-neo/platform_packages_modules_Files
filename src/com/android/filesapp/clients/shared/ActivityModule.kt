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
import com.android.filesapp.shared.Item
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * A qualifier to ensure the Dispatchers.IO is correctly injected where required instead of the
 * generic CoroutineDispatcher (which doesn't entirely identify the fact it operates on the IO)
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class IoDispatcher

/**
 * A qualifier to ensure that a [CoroutineScope] tied to the lifecycle of the activity (specifically
 * using [ActivityRetainedComponent]) is correctly injected. This scope survives configuration
 * changes and runs on [Dispatchers.Main.immediate].
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ActivityCoroutineScope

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

    @Provides @IoDispatcher fun provideBackgroundDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @ActivityRetainedScoped
    @ActivityCoroutineScope
    fun provideActivityRetainedScope(
        activityRetainedLifecycle: ActivityRetainedLifecycle
    ): CoroutineScope {
        Log.d(TAG, "Initializing ActivityCoroutineScope")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        activityRetainedLifecycle.addOnClearedListener {
            Log.d(TAG, "Lifecycle is ending, cancelling ActivityCoroutineScope")
            scope.cancel()
        }

        return scope
    }

    @Provides
    @ActivityRetainedScoped
    fun provideUserMonitor(
        @ApplicationContext context: Context,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @ActivityCoroutineScope scope: CoroutineScope,
    ): UserMonitor = UserMonitor(context, dispatcher, scope)
}
