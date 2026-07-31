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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.spacing

/**
 * Renders an animated dot or pill indicator for an individual page in the pagination layout.
 *
 * Animates width between inactive width ([spacing.extraSmall3]) and active pill width
 * ([spacing.extraSmall6]), and color between inactive color
 * ([MaterialTheme.colorScheme.outlineVariant]) and active color
 * ([MaterialTheme.colorScheme.primary]) when [isActive] changes.
 *
 * @param isActive Whether this dot represents the currently selected page index.
 * @param onClick Callback invoked when this dot is tapped or clicked.
 * @param modifier Optional [Modifier] to apply to the dot's container.
 */
@Composable
fun PreviewPaginationDot(isActive: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing

    val dotHeight = spacing.extraSmall3
    val activeDotWidth = spacing.extraSmall6
    val inactiveDotWidth = spacing.extraSmall3

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant

    val width by
        animateDpAsState(
            targetValue = if (isActive) activeDotWidth else inactiveDotWidth,
            label = "PreviewPaginationDotWidth",
        )
    val color by
        animateColorAsState(
            targetValue = if (isActive) activeColor else inactiveColor,
            label = "PreviewPaginationDotColor",
        )

    Box(
        modifier =
            modifier
                .size(width = width, height = dotHeight)
                .clip(CircleShape)
                .background(color = color, shape = CircleShape)
                .pointerGestures(
                    touch = TouchInputHandler(onTap = onClick),
                    mouse = MouseInputHandler(onSingleClick = onClick),
                    role = Role.Button,
                )
    )
}
