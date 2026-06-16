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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.spacing

/* Corner radius of the selection bar */
// TODO(b/505228381): Hoist this into the Material 3 theme like spacing tokens
private val MEASUREMENT_SELECTION_BAR_CORNER_RADIUS = 26.dp

/* Shadow elevation of the selection bar */
// TODO(b/505228381): Hoist this into the Material 3 theme like spacing tokens
private val MEASUREMENT_SELECTION_BAR_SHADOW_ELEVATION = 1.dp

/**
 * A floating action bar that provides a primary text area and slots for actions.
 *
 * This is a "dumb" component that purely renders the UI based on the provided parameters.
 *
 * @param primaryText The text to display on the left side of the bar.
 * @param leadingAction Slot for the leading action (e.g. a cancel/close button).
 * @param primaryAction Slot for the primary action button.
 * @param secondaryAction Slot for the secondary action button.
 */
@Composable
fun FloatingActionBar(
    primaryText: String,
    leadingAction: @Composable () -> Unit = {},
    primaryAction: @Composable () -> Unit = {},
    secondaryAction: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(MEASUREMENT_SELECTION_BAR_CORNER_RADIUS),
        shadowElevation = MEASUREMENT_SELECTION_BAR_SHADOW_ELEVATION,
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.padding(horizontal = spacing.extraSmall4, vertical = spacing.extraSmall2),
        ) {
            // Left side: Leading action and primary text
            Row(verticalAlignment = Alignment.CenterVertically) {
                leadingAction()
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Right side: Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = spacing.extraSmall2),
            ) {
                secondaryAction()
                primaryAction()
            }
        }
    }
}
