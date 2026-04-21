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

package com.android.filesapp.shared.extensions

import android.content.Context
import android.os.UserHandle
import android.util.Log
import androidx.core.content.getSystemService

@PublishedApi internal const val TAG = "ContextExtensions"

/**
 * Extension that removes nullability of getSystemService by wrapping it in a [Result].
 *
 * @param T The Type of the SystemService
 * @return A [Result] containing the System service or an [IllegalStateException] if null.
 */
inline fun <reified T : Any> Context.requireSystemService(): Result<T> {
    return runCatching {
        checkNotNull(this.getSystemService<T>()) { "A required System Service was null" }
    }
}

/**
 * Executes the given [block] within the specified [userHandle].
 *
 * @param userHandle The [UserHandle] defining the target user for the operation.
 * @param block The block of code to execute with the user-specific [Context].
 * @return A [Result] encapsulating the outcome of the [block], or the caught Exception.
 */
inline fun <T> Context.runInUserContext(userHandle: UserHandle, block: (Context) -> T): Result<T> {
    return runCatching {
            val userSpecificContext =
                this.createPackageContextAsUser("android", /* flags= */ 0, userHandle)
            block(userSpecificContext)
        }
        .onFailure { e ->
            Log.e(TAG, "Failed to execute context for user ${userHandle.identifier}", e)
        }
}
