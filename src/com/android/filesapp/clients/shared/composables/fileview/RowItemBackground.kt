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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalWindowInfo

/**
 * Draws a row item background that dynamically adjusts based on selection and window focus state.
 *
 * State consumption of LocalWindowInfo is deferred to the draw phase via
 * CompositionLocalConsumerModifierNode and DrawModifierNode, preventing recomposition invalidations
 * when window focus transitions occur.
 *
 * @param isSelected True if the item is currently selected.
 * @param selectedColor The background color when the item is selected and the window is focused.
 * @param selectedInactiveColor The background color when the item is selected but the window is
 *   inactive.
 * @param unselectedColor The background color when the item is unselected.
 */
fun Modifier.rowItemBackground(
    isSelected: Boolean,
    selectedColor: Color,
    selectedInactiveColor: Color = selectedColor.copy(alpha = 0.38f),
    unselectedColor: Color = Color.Transparent,
): Modifier =
    this.then(
        RowItemBackgroundElement(
            isSelected = isSelected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
        )
    )

/**
 * Modifier node element that manages the lifecycle of RowItemBackgroundNode.
 *
 * Implements ModifierNodeElement so that modifier updates reconcile existing nodes in-place rather
 * than detaching and recreating the modifier chain.
 */
private data class RowItemBackgroundElement(
    val isSelected: Boolean,
    val selectedColor: Color,
    val selectedInactiveColor: Color,
    val unselectedColor: Color,
) : ModifierNodeElement<RowItemBackgroundNode>() {

    /** Creates a new RowItemBackgroundNode instance. */
    override fun create(): RowItemBackgroundNode =
        RowItemBackgroundNode(
            isSelected = isSelected,
            selectedColor = selectedColor,
            selectedInactiveColor = selectedInactiveColor,
            unselectedColor = unselectedColor,
        )

    /** Updates properties of an existing RowItemBackgroundNode and invalidates drawing. */
    override fun update(node: RowItemBackgroundNode) {
        node.isSelected = isSelected
        node.selectedColor = selectedColor
        node.selectedInactiveColor = selectedInactiveColor
        node.unselectedColor = unselectedColor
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
private class RowItemBackgroundNode(
    var isSelected: Boolean,
    var selectedColor: Color,
    var selectedInactiveColor: Color,
    var unselectedColor: Color,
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
            drawRect(color = color)
        }
        drawContent()
    }
}
