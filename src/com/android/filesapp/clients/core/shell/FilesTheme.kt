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

import android.app.Activity
import android.content.pm.PackageManager
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.WindowEngagementInfo
import androidx.window.layout.WindowInfoTracker
import com.android.filesapp.clients.core.shell.typography.TypeScaleTokens
import com.android.filesapp.clients.core.shell.typography.TypefaceNames
import com.android.filesapp.clients.core.shell.typography.TypefaceTokens
import com.android.filesapp.clients.core.shell.typography.TypographyTokens
import com.android.filesapp.clients.core.shell.typography.createTypography
import com.android.filesapp.clients.shared.theme.IconSizeTokens
import com.android.filesapp.clients.shared.theme.LocalIconSizeTokens
import com.android.filesapp.clients.shared.theme.LocalRadiusTokens
import com.android.filesapp.clients.shared.theme.LocalSizeTokens
import com.android.filesapp.clients.shared.theme.LocalSpacingTokens
import com.android.filesapp.clients.shared.theme.RadiusTokens
import com.android.filesapp.clients.shared.theme.SizeTokens
import com.android.filesapp.clients.shared.theme.SpacingTokens
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.clients.shared.ui.findActivity

/**
 * Configures [MaterialExpressiveTheme] and provides [LocalAdaptiveProperties] to the Compose tree.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun FilesTheme(
    isDesktopOverride: Boolean? = null,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    // calculateWindowSizeClass and WindowInfoTracker require the Activity context
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity<Activity>() }
    val colorScheme =
        when {
            dynamicColor -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> FilesDarkColorScheme
            else -> FilesLightColorScheme
        }
    val windowSizeClass = calculateWindowSizeClass(activity)

    // Dynamically resolve environment if not overridden by tests/previews
    val resolvedIsDesktop =
        if (isDesktopOverride != null) {
            isDesktopOverride
        } else {
            val tracker = remember(activity) { WindowInfoTracker.getOrCreate(activity) }

            // FEATURE_PC is a synchronous proxy used to prevent UI flashing during the first frame.
            // While it may not be perfect, it's safer than defaulting to false (mobile) on desktop.
            // The true value from WindowEngagementInfo will replace it once the flow emits.
            val initialIsDesktop =
                remember(activity) {
                    activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PC)
                }

            val engagementInfo by
                remember(activity, tracker) { tracker.windowEngagementInfo(activity) }
                    .collectAsStateWithLifecycle(initialValue = null)

            engagementInfo?.hasEngagementMode(WindowEngagementInfo.EngagementMode.PRECISE_POINTER)
                ?: initialIsDesktop
        }

    val adaptiveProperties = AdaptiveProperties(windowSizeClass, resolvedIsDesktop)

    val typography =
        remember(context) {
            val names = TypefaceNames.get(context)
            val typefaceTokens = TypefaceTokens(names)
            val typeScaleTokens = TypeScaleTokens(typefaceTokens)
            val typographyTokens = TypographyTokens(typeScaleTokens)
            createTypography(typographyTokens)
        }

    val spacing = remember { SpacingTokens() }
    val iconSizes = remember { IconSizeTokens() }
    val sizes = remember { SizeTokens() }
    val radii = remember { RadiusTokens() }

    MaterialExpressiveTheme(colorScheme = colorScheme, typography = typography) {
        CompositionLocalProvider(
            LocalAdaptiveProperties provides adaptiveProperties,
            LocalSpacingTokens provides spacing,
            LocalIconSizeTokens provides iconSizes,
            LocalSizeTokens provides sizes,
            LocalRadiusTokens provides radii,
            // Enable inset double-stroke focus rings
            LocalRippleThemeConfiguration provides
                RippleDefaults.InsetFocusRingRippleThemeConfiguration,
        ) {
            content()
        }
    }
}

/**
 * Baseline light color scheme for the Files application.
 *
 * These colors are used as a fallback when dynamic color is disabled or unavailable. They also
 * provide a stable reference for unit testing theme provision.
 */
@VisibleForTesting val FilesLightColorScheme = lightColorScheme()

/**
 * Baseline dark color scheme for the Files application.
 *
 * These colors are used as a fallback when dynamic color is disabled or unavailable. They also
 * provide a stable reference for unit testing theme provision.
 */
@VisibleForTesting val FilesDarkColorScheme = darkColorScheme()
