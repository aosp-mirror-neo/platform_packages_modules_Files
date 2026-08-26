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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** Semantics property key for whether a file item has a focus ring drawn around it. */
val HasFocusRing = SemanticsPropertyKey<Boolean>("HasFocusRing")

/** Semantics property representing whether a file item has a focus ring drawn around it. */
var SemanticsPropertyReceiver.hasFocusRing by HasFocusRing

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
 * Draws an item background that dynamically adjusts based on the given [state] and window focus
 * state, with support for drawing an optional focus ring.
 *
 * State consumption of LocalWindowInfo is deferred to the draw phase via
 * CompositionLocalConsumerModifierNode and DrawModifierNode, preventing recomposition invalidations
 * when window focus transitions occur.
 *
 * @param state The [ItemInteractionState] defining selection and focus ring visual properties.
 * @param selectedColor The background color when the item is selected and the window is focused.
 * @param selectedInactiveColor The background color when the item is selected but the window is
 *   inactive.
 * @param unselectedColor The background color when the item is unselected.
 * @param focusRingColor The color of the focus ring when [ItemInteractionState.showFocusRing] is
 *   true.
 * @param focusRingCornerRadius The corner radius of the focus ring.
 * @param backgroundCornerRadius The corner radius of the item background. Defaults to
 *   [MaterialTheme.radii.none] (rectangle).
 * @param focusRingBorderWidth The stroke width of the focus ring.
 */
@Composable
fun Modifier.itemBackground(
    state: ItemInteractionState = ItemInteractionState.Unselected(),
    selectedColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    selectedInactiveColor: Color = selectedColor.copy(alpha = 0.38f),
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceBright,
    focusRingColor: Color = MaterialTheme.colorScheme.secondary,
    focusRingCornerRadius: Dp = MaterialTheme.radii.extraSmall2,
    backgroundCornerRadius: Dp = MaterialTheme.radii.none,
    focusRingBorderWidth: Dp = 3.dp,
): Modifier =
    this.semantics { hasFocusRing = state.showFocusRing }
        .then(
            BackgroundElement(
                isSelected = state is ItemInteractionState.Selected,
                selectedColor = selectedColor,
                selectedInactiveColor = selectedInactiveColor,
                unselectedColor = unselectedColor,
                showFocusRing = state.showFocusRing,
                focusRingColor = focusRingColor,
                focusRingCornerRadius = focusRingCornerRadius,
                backgroundCornerRadius = backgroundCornerRadius,
                focusRingBorderWidth = focusRingBorderWidth,
            )
        )

/**
 * Draws a background for item thumbnails, highlighting when the item is selected without drawing a
 * focus ring.
 *
 * @param state The [ItemInteractionState] defining selection visual properties.
 * @param selectedColor The background color when the item is selected and the window is focused.
 * @param selectedInactiveColor The background color when the item is selected but the window is
 *   inactive.
 * @param unselectedColor The background color when the item is unselected.
 * @param backgroundCornerRadius The corner radius of the thumbnail background.
 */
@Composable
fun Modifier.thumbnailBackground(
    state: ItemInteractionState = ItemInteractionState.Unselected(),
    selectedColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    selectedInactiveColor: Color = MaterialTheme.colorScheme.surfaceDim,
    unselectedColor: Color = Color.Transparent,
    backgroundCornerRadius: Dp = MaterialTheme.radii.large2,
): Modifier =
    this.then(
        BackgroundElement(
            isSelected = state is ItemInteractionState.Selected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
            backgroundCornerRadius = backgroundCornerRadius,
        )
    )

/**
 * Modifier node element that manages the lifecycle of BackgroundNode.
 *
 * Implements ModifierNodeElement so that modifier updates reconcile existing nodes in-place rather
 * than detaching and recreating the modifier chain.
 */
private data class BackgroundElement(
    val isSelected: Boolean,
    val selectedColor: Color,
    val selectedInactiveColor: Color,
    val unselectedColor: Color,
    val showFocusRing: Boolean = false,
    val focusRingColor: Color = Color.Transparent,
    val focusRingCornerRadius: Dp = 0.dp,
    val backgroundCornerRadius: Dp = 0.dp,
    val focusRingBorderWidth: Dp = 0.dp,
) : ModifierNodeElement<BackgroundNode>() {

    /** Creates a new BackgroundNode instance. */
    override fun create(): BackgroundNode =
        BackgroundNode(
            isSelected = isSelected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
            showFocusRing = showFocusRing,
            focusRingColor = focusRingColor,
            focusRingCornerRadius = focusRingCornerRadius,
            backgroundCornerRadius = backgroundCornerRadius,
            focusRingBorderWidth = focusRingBorderWidth,
        )

    /** Updates properties of an existing BackgroundNode and invalidates drawing. */
    override fun update(node: BackgroundNode) {
        node.isSelected = isSelected
        node.selectedColor = selectedColor
        node.selectedInactiveColor = selectedInactiveColor
        node.unselectedColor = unselectedColor
        node.showFocusRing = showFocusRing
        node.focusRingColor = focusRingColor
        node.focusRingCornerRadius = focusRingCornerRadius
        node.backgroundCornerRadius = backgroundCornerRadius
        node.focusRingBorderWidth = focusRingBorderWidth
        node.invalidateDraw()
    }
}

/**
 * Modifier node that renders the appropriate background color and focus ring in the draw phase.
 *
 * Implements DrawModifierNode to execute custom canvas drawing and
 * CompositionLocalConsumerModifierNode to observe LocalWindowInfo without causing composition-phase
 * recompositions.
 */
private class BackgroundNode(
    var isSelected: Boolean,
    var selectedColor: Color,
    var selectedInactiveColor: Color,
    var unselectedColor: Color,
    var showFocusRing: Boolean = false,
    var focusRingColor: Color = Color.Transparent,
    var focusRingCornerRadius: Dp = 0.dp,
    var backgroundCornerRadius: Dp = 0.dp,
    var focusRingBorderWidth: Dp = 0.dp,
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
        if (showFocusRing && isWindowFocused) {
            val ringColor =
                if (focusRingColor != Color.Unspecified) {
                    focusRingColor
                } else {
                    selectedColor
                }
            val strokeWidthPx = focusRingBorderWidth.toPx()
            val radiusPx = focusRingCornerRadius.toPx()
            // Inset by half the stroke width on all sides so the stroke is drawn fully inside the
            // item bounds without getting clipped by the canvas edge.
            drawRoundRect(
                color = ringColor,
                topLeft = Offset(strokeWidthPx / 2f, strokeWidthPx / 2f),
                size = Size(size.width - strokeWidthPx, size.height - strokeWidthPx),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokeWidthPx),
            )
        }
        drawContent()
    }
}
