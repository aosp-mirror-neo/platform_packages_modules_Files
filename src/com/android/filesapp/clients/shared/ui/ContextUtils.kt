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

package com.android.filesapp.clients.shared.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * Traverses the context chain to find the underlying Activity of the specified type [T]. Returns
 * null if the context chain does not contain an Activity of type [T].
 */
inline fun <reified T : Activity> Context.findActivityOrNull(): T? {
    var currentContext: Context? = this
    while (currentContext is ContextWrapper) {
        if (currentContext is T) return currentContext
        currentContext = currentContext.baseContext
    }
    return currentContext as? T
}

/**
 * Traverses the context chain to find the underlying Activity of the specified type [T].
 *
 * This ensures we can resolve a specific Activity type even if the current context is wrapped
 * (e.g., by a ContextThemeWrapper, Hilt, AppCompat, or Compose).
 *
 * @throws IllegalStateException if the context chain does not contain an Activity of type [T].
 */
@Throws(IllegalStateException::class)
inline fun <reified T : Activity> Context.findActivity(): T {
    return findActivityOrNull<T>()
        ?: error(
            "Context is not an Activity of type ${T::class.java.simpleName} and cannot be unwrapped."
        )
}
