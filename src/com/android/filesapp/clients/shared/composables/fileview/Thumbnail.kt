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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.ui.SourceAttributableIcon
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.SourceAttributable
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideSubcomposition
import com.bumptech.glide.integration.compose.RequestState
import com.bumptech.glide.load.engine.DiskCacheStrategy

/**
 * Thumbnail renders a visual representation of an item, either a MIME type icon or a generic
 * fallback. It uses Glide for asynchronous loading of icons from the system ContentResolver.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun Thumbnail(
    mimeType: MimeType,
    selectionState: ItemSelectionState = ItemSelectionState.None,
    modifier: Modifier = Modifier,
    sourceAttributable: SourceAttributable? = null,
) {
    Box(
        modifier =
            modifier
                .size(32.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest,
                    RoundedCornerShape(MaterialTheme.radii.small),
                )
                .clip(RoundedCornerShape(MaterialTheme.radii.small)),
        contentAlignment = Alignment.Center,
    ) {
        if (selectionState == ItemSelectionState.CheckSelect) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(24.dp).testTag("thumbnail_check_select"),
                tint = MaterialTheme.colorScheme.primary,
            )
            return@Box
        }

        if (sourceAttributable != null) {
            SourceAttributableIcon(
                capability = sourceAttributable,
                size = 28.dp,
                modifier = Modifier.testTag("thumbnail_source_attributable_image"),
                tint = MaterialTheme.colorScheme.primary,
                fallback = {
                    FallbackIcon(
                        imageVector = Icons.Filled.Folder,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            return@Box
        }

        if (mimeType is MimeType.File.Unknown || mimeType is MimeType.Dir) {
            val fallbackIcon =
                if (mimeType is MimeType.Dir) Icons.Filled.Folder else Icons.Filled.Description
            val iconTint =
                if (mimeType is MimeType.Dir) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline

            FallbackIcon(imageVector = fallbackIcon, tint = iconTint)
        } else {
            GlideSubcomposition(
                model = mimeType,
                modifier = Modifier.size(24.dp).testTag("thumbnail_image"),
                requestBuilderTransform = {
                    // MIME icons are resolved from the local system registry. Since they are small
                    // and always available on disk, we disable the cache to avoid redundant write
                    // overhead. We also disable crossfade animations because they can cause
                    // flickering artifacts when list items are recycled rapidly during fast
                    // scrolling.
                    it.diskCacheStrategy(DiskCacheStrategy.NONE).dontAnimate()
                },
            ) {
                when (state) {
                    RequestState.Loading,
                    RequestState.Failure -> {
                        FallbackIcon(
                            imageVector = Icons.Filled.Description,
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    is RequestState.Success -> {
                        Image(
                            painter = painter,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp).testTag("thumbnail_success_image"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackIcon(imageVector: ImageVector, tint: Color) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.size(24.dp).testTag("thumbnail_fallback"),
        tint = tint,
    )
}
