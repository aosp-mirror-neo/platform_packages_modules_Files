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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable

/**
 * Wraps video overlay controls in a static dark expressive theme so they read light-on-dark over
 * the video, independent of the system light/dark setting.
 *
 * Deliberately uses the static dark scheme rather than [dynamicDarkColorScheme]: the controls sit
 * over arbitrary video content, so a wallpaper-derived `onSurface` tint would give unpredictable
 * contrast against frames we don't control. A static near-white foreground stays high-contrast
 * against any video.
 *
 * @param content The video controls to render within the dark theme.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoControlsTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = darkColorScheme()) { content() }
}
