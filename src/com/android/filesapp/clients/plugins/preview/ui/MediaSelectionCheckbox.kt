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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.iconSizes

/** A custom circular checkbox component for overlaying items on the PreviewScreen. */
@Composable
fun MediaSelectionCheckbox(
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val checkboxSize = 30.dp
    val ringThickness = 3.dp
    val innerCircleSize = checkboxSize - (ringThickness * 2)
    val tickIconSizeTokens = MaterialTheme.iconSizes.titleSmall

    Box(
        modifier =
            modifier
                .size(checkboxSize)
                .clip(CircleShape)
                .toggleable(
                    value = isChecked,
                    onValueChange = onCheckedChange,
                    role = Role.Checkbox,
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (isChecked) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
            )
            Box(
                modifier =
                    Modifier.size(innerCircleSize)
                        .background(MaterialTheme.colorScheme.onPrimaryFixedVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(tickIconSizeTokens),
                )
            }
        } else {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .border(width = ringThickness, color = Color.White, shape = CircleShape)
            )
        }
    }
}
