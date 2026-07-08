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

data class RadiusTokens(
    val none: Dp = 0.dp,
    val full: Dp = 360.dp,
    val extraSmall1: Dp = 2.dp,
    val extraSmall2: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large1: Dp = 16.dp,
    val large2: Dp = 20.dp,
    val large3: Dp = 24.dp,
    val extraLarge1: Dp = 28.dp,
    val extraLarge2: Dp = 32.dp,
    val extraLarge3: Dp = 42.dp,
)

val LocalRadiusTokens = staticCompositionLocalOf { RadiusTokens() }

val MaterialTheme.radii: RadiusTokens
    @Composable @ReadOnlyComposable get() = LocalRadiusTokens.current
