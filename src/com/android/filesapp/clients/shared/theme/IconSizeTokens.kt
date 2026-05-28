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

package com.android.filesapp.clients.shared.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class IconSizeTokens(
    val titleSmall: Dp = 16.dp,
    val titleMedium: Dp = 20.dp,
    val titleLarge: Dp = 24.dp,
    val headlineSmall: Dp = 28.dp,
    val headlineMedium: Dp = 32.dp,
    val headlineLarge: Dp = 48.dp,
    val displaySmall: Dp = 72.dp,
    val displayMedium: Dp = 96.dp,
    val displayLarge: Dp = 120.dp,
    val displayExtraLarge: Dp = 280.dp,
)

val LocalIconSizeTokens = staticCompositionLocalOf { IconSizeTokens() }

val MaterialTheme.iconSizes: IconSizeTokens
    @Composable @ReadOnlyComposable get() = LocalIconSizeTokens.current
