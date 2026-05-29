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

package com.android.filesapp.clients.shared.composables

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A standardized button for use within the [TabPaneSwitcher].
 *
 * This version is route-aware and automatically handles its own selection state and navigation.
 *
 * @param labelResId The string resource ID for the text to display on the button.
 * @param route The [Route] this button navigates to and represents.
 * @param modifier The [Modifier] to apply to the button.
 */
@Composable
fun TabButton(@StringRes labelResId: Int, route: Route, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val primaryRoute by navigator.primaryRoute.collectAsStateWithLifecycle()
    val isSelected = route.matchesSelectedRoute(primaryRoute)

    TabButton(
        labelResId = labelResId,
        isSelected = isSelected,
        onClick = { navigator.navigate(route) },
        modifier = modifier,
    )
}

/**
 * A standardized button for use within the [TabPaneSwitcher].
 *
 * @param labelResId The string resource ID for the text to display on the button.
 * @param isSelected Whether this pane is currently active.
 * @param onClick Callback when the button is pressed.
 * @param modifier The [Modifier] to apply to the button.
 */
@Composable
fun TabButton(
    @StringRes labelResId: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.medium,
        contentPadding =
            PaddingValues(
                horizontal = MaterialTheme.spacing.small1,
                vertical = MaterialTheme.spacing.extraSmall4,
            ),
        colors =
            if (isSelected) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
    ) {
        Text(text = stringResource(labelResId), fontSize = 14.sp)
    }
}
