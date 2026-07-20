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

package com.android.filesapp.clients.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import com.android.filesapp.clients.shared.glide.ThemedIconModel
import com.android.filesapp.shared.capability.SourceAttributable
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideSubcomposition
import com.bumptech.glide.integration.compose.RequestState

/**
 * A shared composable that renders a [SourceAttributable] via Glide.
 *
 * @param capability The source attributable capability to render.
 * @param size The size of the icon.
 * @param modifier The modifier to apply to the icon.
 * @param tint An optional tint color to apply to the icon.
 * @param fallback An optional fallback composable to display when loading or failed.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun SourceAttributableIcon(
    capability: SourceAttributable?,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    fallback: @Composable () -> Unit = {},
) {
    if (capability != null) {
        var lastPainter: Painter? by remember { mutableStateOf(null) }
        val tintArgb = tint?.toArgb()

        GlideSubcomposition(
            model = ThemedIconModel(capability, tintArgb),
            modifier = modifier.size(size),
        ) {
            when (state) {
                is RequestState.Success -> {
                    SideEffect { lastPainter = painter }
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.size(size),
                    )
                }
                is RequestState.Loading -> {
                    val previousPainter = lastPainter
                    if (previousPainter != null) {
                        Image(
                            painter = previousPainter,
                            contentDescription = null,
                            modifier = Modifier.size(size),
                        )
                    } else {
                        fallback()
                    }
                }
                else -> {
                    fallback()
                }
            }
        }
    } else {
        fallback()
    }
}
