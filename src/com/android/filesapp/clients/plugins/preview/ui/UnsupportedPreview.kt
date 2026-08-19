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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.iconSizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.RoundedPolygonShape
import com.android.filesapp.clients.shared.ui.SourceAttributableIcon
import com.android.filesapp.shared.File
import com.android.filesapp.shared.MimeType
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideSubcomposition
import com.bumptech.glide.integration.compose.RequestState

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val CookieShape = RoundedPolygonShape(MaterialShapes.Cookie9Sided)

/**
 * A fallback preview composable displayed when a [File] cannot be previewed.
 *
 * @param file The [File] that cannot be previewed.
 * @param modifier Optional [Modifier] for the container.
 */
@OptIn(ExperimentalGlideComposeApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UnsupportedPreview(file: File, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().padding(MaterialTheme.spacing.small4),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(240.dp)
                    .clip(CookieShape)
                    .background(color = MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(MaterialTheme.spacing.small1),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val mimeType = file.mimeType
                if (mimeType is MimeType.File.Unknown) {
                    FallbackOrProviderIcon(file = file)
                } else {
                    GlideSubcomposition(
                        model = mimeType,
                        modifier = Modifier.size(MaterialTheme.iconSizes.headlineMedium),
                    ) {
                        when (state) {
                            is RequestState.Success -> {
                                Image(
                                    painter = painter,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            else -> {
                                FallbackOrProviderIcon(file = file)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small1))
                Text(
                    text = stringResource(R.string.no_preview_available),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun FallbackOrProviderIcon(file: File) {
    file.capabilities.sourceAttributable?.let { sourceAttributable ->
        SourceAttributableIcon(
            capability = sourceAttributable,
            size = MaterialTheme.iconSizes.headlineMedium,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            fallback = { FallbackIcon() },
        )
    } ?: FallbackIcon()
}

@Composable
private fun FallbackIcon() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
        contentDescription = null,
        modifier = Modifier.size(MaterialTheme.iconSizes.headlineMedium),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
