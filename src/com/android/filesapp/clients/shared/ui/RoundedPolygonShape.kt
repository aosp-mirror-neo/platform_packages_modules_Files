/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.clients.shared.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import kotlin.math.min

/**
 * A stateless and thread-safe Compose [Shape] implementation backed by an
 * [androidx.graphics.shapes.RoundedPolygon].
 *
 * Automatically scales and centers the polygon path to fit the layout bounds of the composable.
 *
 * Note: Because [RoundedPolygon] relies on reference equality, callers should hoist polygon
 * instances or wrap them in `remember` to benefit from Compose's outline caching across
 * recompositions.
 *
 * @param polygon The [RoundedPolygon] definition.
 */
class RoundedPolygonShape(private val polygon: RoundedPolygon) : Shape {

    private val bounds = polygon.getBounds()
    private val basePath = polygon.toPath().asComposePath()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (bounds.width <= 0f || bounds.height <= 0f || size.width <= 0f || size.height <= 0f) {
            return Outline.Generic(Path())
        }

        val scale = min(size.width / bounds.width, size.height / bounds.height)
        val xOffset = (size.width - bounds.width * scale) / 2f
        val yOffset = (size.height - bounds.height * scale) / 2f

        val matrix =
            Matrix().apply {
                translate(xOffset, yOffset)
                scale(scale, scale)
                translate(-bounds.left, -bounds.top)
            }

        val composePath =
            Path().apply {
                addPath(basePath)
                transform(matrix)
            }
        return Outline.Generic(composePath)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RoundedPolygonShape) return false
        return polygon == other.polygon
    }

    override fun hashCode(): Int = polygon.hashCode()
}

/** Returns the [Rect] bounds of the [RoundedPolygon]. */
private fun RoundedPolygon.getBounds(): Rect =
    calculateBounds().let { Rect(it[0], it[1], it[2], it[3]) }
