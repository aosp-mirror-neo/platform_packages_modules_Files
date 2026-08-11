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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.spacing

/** SVG path data representing the back body and tab of the empty folder graphic. */
private const val BACK_FOLDER_PATH_DATA =
    "M53.8229 106.861C51.9014 106.861 50.22 106.14 48.7789 104.699C47.3378 103.178 " +
        "46.6172 101.497 46.6172 99.6552V37.2057C46.6172 35.3642 47.3378 33.7229 48.7789 32.2818" +
        "C50.22 30.7606 51.9014 30 53.8229 30H84.5673C85.528 30 86.4487 30.2002 87.3294 30.6005" +
        "C88.2902 31.0008 89.0908 31.5212 89.7313 32.1617L94.7753 37.2057H135.488C137.329 37.2057 " +
        "138.97 37.9663 140.411 39.4875C141.933 40.9287 142.693 42.57 142.693 44.4114V99.6552" +
        "C142.693 101.497 141.933 103.178 140.411 104.699C138.97 106.14 137.329 106.861 " +
        "135.488 106.861H53.8229Z"

/** SVG path data representing the open front flap of the empty folder graphic. */
private const val FRONT_FOLDER_PATH_DATA =
    "M156.013 51.999C161.796 51.999 165.669 57.9475 163.329 63.2363L146.813 100.56" +
        "C145.081 104.474 141.204 107 136.923 107H53.0098L53.0117 106.994C51.4173 106.941 " +
        "49.9723 105.972 49 105C50.9142 105.479 53.7514 105.051 54.8682 102.787L74.4355 58.4492" +
        "C76.1655 54.5292 80.0463 51.999 84.3311 51.999H156.013Z"

/** Original width of the SVG viewport in coordinate units. Used to calculate horizontal scaling. */
private const val VIEWPORT_WIDTH = 200f

/** Original height of the SVG viewport in coordinate units. Used to calculate vertical scaling. */
private const val VIEWPORT_HEIGHT = 123f

/**
 * EmptyDirectoryIllustration renders the empty folder graphic with sparkle accents using
 * [MaterialTheme.colorScheme].
 */
@Composable
fun EmptyDirectoryIllustration(
    modifier: Modifier = Modifier,
    backFolderColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    frontFolderColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    sparkColor: Color = MaterialTheme.colorScheme.outline,
) {
    val backFolderPath = remember { PathParser().parsePathString(BACK_FOLDER_PATH_DATA).toPath() }
    val frontFolderPath = remember { PathParser().parsePathString(FRONT_FOLDER_PATH_DATA).toPath() }

    Canvas(modifier = modifier.size(width = VIEWPORT_WIDTH.dp, height = VIEWPORT_HEIGHT.dp)) {
        val scaleX = size.width / VIEWPORT_WIDTH
        val scaleY = size.height / VIEWPORT_HEIGHT

        withTransform({ scale(scaleX, scaleY, pivot = Offset.Zero) }) {
            drawPath(path = backFolderPath, color = backFolderColor)
            drawPath(path = frontFolderPath, color = frontFolderColor)

            // Sparkle lines.
            drawLine(
                color = sparkColor,
                start = Offset(161.615f, 28.132f),
                end = Offset(154.549f, 35.24f),
                strokeWidth = 4f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = sparkColor,
                start = Offset(145.963f, 18.006f),
                end = Offset(145.992f, 28.028f),
                strokeWidth = 4f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = sparkColor,
                start = Offset(170.043f, 43.326f),
                end = Offset(160.021f, 43.356f),
                strokeWidth = 4f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** EmptyDirectoryView renders an illustration and message when a directory contains no items. */
@Composable
fun EmptyDirectoryView(modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyDirectoryIllustration()
        Spacer(modifier = Modifier.height(spacing.small1))
        Text(
            text = stringResource(R.string.no_items),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
