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

package com.android.filesapp.clients.shared.composables.fileview

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.radii

/** The default opacity applied to disabled list rows (38%). */
const val ROW_DISABLED_ALPHA = 0.38f

/** The default opacity applied to disabled grid items (60%). */
const val GRID_DISABLED_ALPHA = 0.60f

/** Semantics property key representing the opacity applied to an item. */
val ItemOpacity = SemanticsPropertyKey<Float>("ItemOpacity")

/** Semantics property representing the opacity applied to an item. */
var SemanticsPropertyReceiver.itemOpacity by ItemOpacity

/**
 * Applies opacity to an item based on its [ItemInteractionState].
 *
 * When disabled, applies [disabledAlpha] (defaulting to [ROW_DISABLED_ALPHA]).
 *
 * @param state The current interaction state of the item.
 * @param disabledAlpha The opacity to apply when disabled. Defaults to [ROW_DISABLED_ALPHA].
 */
fun Modifier.itemOpacity(
    state: ItemInteractionState,
    disabledAlpha: Float = ROW_DISABLED_ALPHA,
): Modifier {
    val alpha = if (state is ItemInteractionState.Disabled) disabledAlpha else 1f
    return this.then(Modifier.alpha(alpha).semantics { itemOpacity = alpha })
}

/**
 * Draws an item background that dynamically adjusts based on selection and window focus state.
 *
 * State consumption of LocalWindowInfo is deferred to the draw phase via
 * CompositionLocalConsumerModifierNode and DrawModifierNode, preventing recomposition invalidations
 * when window focus transitions occur.
 *
 * @param state The [ItemInteractionState] defining selection visual properties.
 * @param selectedColor The background color when the item is selected and the window is focused.
 * @param selectedInactiveColor The background color when the item is selected but the window is
 *   inactive.
 * @param unselectedColor The background color when the item is unselected.
 * @param backgroundCornerRadius The corner radius of the item background. Defaults to
 *   [MaterialTheme.radii.none] (rectangle).
 */
@Composable
fun Modifier.itemBackground(
    state: ItemInteractionState = ItemInteractionState.Unselected,
    selectedColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    selectedInactiveColor: Color = selectedColor.copy(alpha = 0.38f),
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceBright,
    backgroundCornerRadius: Dp = MaterialTheme.radii.none,
): Modifier =
    this.then(
        ItemBackgroundElement(
            isSelected = state is ItemInteractionState.Selected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
            backgroundCornerRadius = backgroundCornerRadius,
        )
    )

/**
 * Modifier node element that manages the lifecycle of ItemBackgroundNode.
 *
 * Implements ModifierNodeElement so that modifier updates reconcile existing nodes in-place rather
 * than detaching and recreating the modifier chain.
 */
private data class ItemBackgroundElement(
    val isSelected: Boolean,
    val selectedColor: Color,
    val selectedInactiveColor: Color,
    val unselectedColor: Color,
    val backgroundCornerRadius: Dp,
) : ModifierNodeElement<ItemBackgroundNode>() {

    /** Creates a new ItemBackgroundNode instance. */
    override fun create(): ItemBackgroundNode =
        ItemBackgroundNode(
            isSelected = isSelected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
            backgroundCornerRadius = backgroundCornerRadius,
        )

    /** Updates properties of an existing ItemBackgroundNode and invalidates drawing. */
    override fun update(node: ItemBackgroundNode) {
        node.isSelected = isSelected
        node.selectedColor = selectedColor
        node.selectedInactiveColor = selectedInactiveColor
        node.unselectedColor = unselectedColor
        node.backgroundCornerRadius = backgroundCornerRadius
        node.invalidateDraw()
    }
}

/**
 * Modifier node that renders the appropriate background color in the draw phase.
 *
 * Implements DrawModifierNode to execute custom canvas drawing and
 * CompositionLocalConsumerModifierNode to observe LocalWindowInfo without causing composition-phase
 * recompositions.
 */
private class ItemBackgroundNode(
    var isSelected: Boolean,
    var selectedColor: Color,
    var selectedInactiveColor: Color,
    var unselectedColor: Color,
    var backgroundCornerRadius: Dp,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    /** Draws the background color based on selection and window focus before drawing content. */
    override fun ContentDrawScope.draw() {
        val isWindowFocused = currentValueOf(LocalWindowInfo).isWindowFocused
        val color =
            if (isSelected) {
                if (isWindowFocused) selectedColor else selectedInactiveColor
            } else {
                unselectedColor
            }
        if (color != Color.Transparent) {
            if (backgroundCornerRadius > 0.dp) {
                val bgRadiusPx = backgroundCornerRadius.toPx()
                drawRoundRect(color = color, cornerRadius = CornerRadius(bgRadiusPx, bgRadiusPx))
            } else {
                drawRect(color = color)
            }
        }
        drawContent()
    }
}
