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

package com.android.filesapp.clients.shared.configuration

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject

private const val TAG = "Session"

/**
 * A central coordinator for managing the lifecycle and parsing of the application session.
 *
 * By being scoped to the activity's retained component, it ensures that once an intent is parsed,
 * the resulting [RuntimeConfiguration] remains stable across configuration changes (like rotations)
 * while being easily accessible to ViewModels.
 */
@ActivityRetainedScoped
class Session @Inject constructor() {

    /** The current immutable snapshot of the application's session configuration. */
    var state by mutableStateOf(RuntimeConfiguration())
        private set

    /**
     * Initializes the session with the provided [RuntimeConfiguration].
     *
     * This should be called early in the activity lifecycle (e.g., onCreate or onNewIntent) to
     * establish the application's operating mode and constraints.
     */
    fun initialize(config: RuntimeConfiguration) {
        Log.d(TAG, "Initialized session with configuration: $config")
        state = config
    }
}
