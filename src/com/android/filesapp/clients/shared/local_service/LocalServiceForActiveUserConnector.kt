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

import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import kotlinx.coroutines.flow.StateFlow

/**
 * A connector that combines the active [LocalService] with the active user profile from
 * [UserMonitor].
 *
 * When the active user switches or the service reconnects, [service] emits a new
 * [LocalServiceForActiveUser] instance configured with the updated user context.
 */
interface LocalServiceForActiveUserConnector {
    /** Emits the user-scoped service instance or null if not connected. */
    val service: StateFlow<LocalServiceForActiveUser?>
}
