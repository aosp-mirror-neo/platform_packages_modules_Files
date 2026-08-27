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

import android.os.Process
import android.os.UserHandle
import javax.inject.Inject

/**
 * Contextual metadata about the active session in which the local service is running.
 *
 * @property sessionUserHandle The [UserHandle] representing the user profile of the active session.
 */
class ServiceSessionContext(val sessionUserHandle: UserHandle) {
    /** Injects the default session context using the current process owner user handle. */
    @Inject constructor() : this(Process.myUserHandle())
}
