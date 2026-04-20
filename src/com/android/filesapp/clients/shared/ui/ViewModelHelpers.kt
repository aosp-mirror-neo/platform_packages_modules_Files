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

import android.content.ContextWrapper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel

/**
 * Obtains a Hilt ViewModel scoped to the Activity to ensure state consistency.
 *
 * Since plugin composables are distributed across both activity-scoped slots and route-scoped
 * ([NavHost]) slots, this helper prevents "split-brain" fragmentation by anchoring all ViewModels
 * to the Activity lifecycle.
 */
@Composable
inline fun <reified VM : ViewModel> obtainViewModel(): VM {
    val context = LocalContext.current
    // Traverse the context chain to find the underlying Activity. This ensures we use a consistent
    // Activity-scoped ViewModelStoreOwner even if the current context is wrapped (e.g., by a
    // ContextThemeWrapper or within a NavHost).
    val activity =
        runCatching {
                var currentContext = context
                while (currentContext is ContextWrapper) {
                    if (currentContext is ComponentActivity) {
                        return@runCatching currentContext
                    }
                    currentContext = currentContext.baseContext
                }
                null
            }
            .onFailure { Log.e("ViewModelHelpers", "Failed to find Activity in context chain", it) }
            .getOrNull()

    return if (activity != null) {
        hiltViewModel(viewModelStoreOwner = activity)
    } else {
        hiltViewModel()
    }
}
