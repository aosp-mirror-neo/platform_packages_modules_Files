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

data class SpacingTokens(
    val none: Dp = 0.dp,
    val extraSmall1: Dp = 2.dp,
    val extraSmall2: Dp = 4.dp,
    val extraSmall3: Dp = 6.dp,
    val extraSmall4: Dp = 8.dp,
    val extraSmall5: Dp = 10.dp,
    val extraSmall6: Dp = 12.dp,
    val extraSmall7: Dp = 14.dp,
    val small1: Dp = 16.dp,
    val small2: Dp = 18.dp,
    val small3: Dp = 20.dp,
    val small4: Dp = 24.dp,
    val medium1: Dp = 32.dp,
    val medium2: Dp = 36.dp,
    val medium3: Dp = 40.dp,
    val medium4: Dp = 44.dp,
    val medium5: Dp = 48.dp,
    val medium6: Dp = 52.dp,
    val large1: Dp = 60.dp,
    val large2: Dp = 64.dp,
    val large3: Dp = 72.dp,
    val large4: Dp = 80.dp,
    val large5: Dp = 96.dp,
)

val LocalSpacingTokens = staticCompositionLocalOf { SpacingTokens() }

val MaterialTheme.spacing: SpacingTokens
    @Composable @ReadOnlyComposable get() = LocalSpacingTokens.current
