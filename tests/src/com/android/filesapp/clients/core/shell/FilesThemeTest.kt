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

package com.android.filesapp.clients.core.shell

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.theme.IconSizeTokens
import com.android.filesapp.clients.shared.theme.RadiusTokens
import com.android.filesapp.clients.shared.theme.SizeTokens
import com.android.filesapp.clients.shared.theme.SpacingTokens
import com.android.filesapp.clients.shared.theme.iconSizes
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@RunWith(AndroidJUnit4::class)
class FilesThemeTest {

    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun filesTheme_lightTheme_providesLightColors() {
        var colorScheme: ColorScheme? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false, darkTheme = false, dynamicColor = false) {
                colorScheme = MaterialTheme.colorScheme
            }
        }

        assertThat(colorScheme).isEqualTo(FilesLightColorScheme)
    }

    @Test
    fun filesTheme_darkTheme_providesDarkColors() {
        var colorScheme: ColorScheme? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false, darkTheme = true, dynamicColor = false) {
                colorScheme = MaterialTheme.colorScheme
            }
        }

        assertThat(colorScheme).isEqualTo(FilesDarkColorScheme)
    }

    @Test
    fun filesTheme_providesCustomTypography() {
        var typography: Typography? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) { typography = MaterialTheme.typography }
        }

        assertThat(typography).isNotNull()
        // Default Typography() has bodyLarge size of 16.sp, but we can check if it's NOT just the
        // default instance or check some specific property if needed. For now, just ensuring it's
        // provided.
        assertThat(typography).isNotEqualTo(Typography())
    }

    @Test
    fun filesTheme_providesDimensionTokens() {
        var spacing: SpacingTokens? = null
        var iconSizes: IconSizeTokens? = null
        var sizes: SizeTokens? = null
        var radii: RadiusTokens? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) {
                spacing = MaterialTheme.spacing
                iconSizes = MaterialTheme.iconSizes
                sizes = MaterialTheme.sizes
                radii = MaterialTheme.radii
            }
        }

        assertThat(spacing).isEqualTo(SpacingTokens())
        assertThat(iconSizes).isEqualTo(IconSizeTokens())
        assertThat(sizes).isEqualTo(SizeTokens())
        assertThat(radii).isEqualTo(RadiusTokens())
    }
}
