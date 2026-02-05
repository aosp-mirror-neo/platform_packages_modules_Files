/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.shell.theme

import android.app.Activity
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Provides [WindowSizeClass] via [staticCompositionLocalOf]. Reader tracking is unnecessary as
 * window size changes inherently trigger recomposition.
 */
val LocalWindowSizeClass =
    staticCompositionLocalOf<WindowSizeClass> {
        error("No WindowSizeClass provided. Ensure your content is wrapped in FilesTheme.")
    }

/** Configures [MaterialExpressiveTheme] and provides [LocalWindowSizeClass] to the Compose tree. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun FilesTheme(content: @Composable () -> Unit) {
    // calculateWindowSizeClass requires the Activity context
    val context = LocalContext.current
    val windowSizeClass = calculateWindowSizeClass(context as Activity)

    MaterialExpressiveTheme(typography = Typography()) {
        CompositionLocalProvider(LocalWindowSizeClass provides windowSizeClass) { content() }
    }
}
