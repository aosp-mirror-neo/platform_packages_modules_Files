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

package com.android.filesapp.clients.core.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A layout wrapper that adds system bar padding (status bar and navigation bar).
 *
 * This is intended to be used when the application is running in full-screen mode (Manager mode),
 * to ensure that the content does not overlap with the system UI elements.
 */
@Composable
fun ManagerLayout(content: @Composable () -> Unit) {
    Box(
        modifier =
            Modifier.background(MaterialTheme.colorScheme.surfaceContainer).systemBarsPadding()
    ) {
        content()
    }
}
