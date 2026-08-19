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

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoundedPolygonShapeTest {

    @Test
    fun createOutline_returnsGenericOutline() {
        val polygon =
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.75f,
                rounding = CornerRounding(radius = 0.6f, smoothing = 0.6f),
            )
        val shape = RoundedPolygonShape(polygon)

        val outline =
            shape.createOutline(
                size = Size(280f, 280f),
                layoutDirection = LayoutDirection.Ltr,
                density = Density(1f),
            )

        assertThat(outline).isInstanceOf(Outline.Generic::class.java)
        val path = (outline as Outline.Generic).path
        assertThat(path.isEmpty).isFalse()
    }

    @Test
    fun createOutline_withZeroDimensionBounds_returnsEmptyGenericOutline() {
        val emptyPolygon = RoundedPolygon(numVertices = 3, radius = 0f)
        val shape = RoundedPolygonShape(emptyPolygon)

        val outline =
            shape.createOutline(
                size = Size(280f, 280f),
                layoutDirection = LayoutDirection.Ltr,
                density = Density(1f),
            )

        assertThat(outline).isInstanceOf(Outline.Generic::class.java)
        val path = (outline as Outline.Generic).path
        assertThat(path.isEmpty).isTrue()
    }

    @Test
    fun equals_and_hashCode_workCorrectly() {
        val polygon1 =
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.75f,
                rounding = CornerRounding(radius = 0.6f, smoothing = 0.6f),
            )
        val polygon2 =
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.75f,
                rounding = CornerRounding(radius = 0.6f, smoothing = 0.6f),
            )
        val shape1 = RoundedPolygonShape(polygon1)
        val shape2 = RoundedPolygonShape(polygon1)
        val shape3 = RoundedPolygonShape(polygon2)

        // Shapes sharing the same hoisted/remembered polygon definition are equal
        assertThat(shape1).isEqualTo(shape2)
        assertThat(shape1.hashCode()).isEqualTo(shape2.hashCode())

        // Separate polygon instances evaluate as not equal because RoundedPolygon relies on
        // reference equality
        assertThat(shape1).isNotEqualTo(shape3)
    }
}
