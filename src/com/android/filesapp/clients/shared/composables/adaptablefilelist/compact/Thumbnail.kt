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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.composables.adaptablefilelist.RowSelectionState
import com.android.filesapp.clients.shared.glide.MimeType
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideSubcomposition
import com.bumptech.glide.integration.compose.RequestState
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.util.Locale

/**
 * Thumbnail renders a visual representation of an item, either a MIME type icon or a generic
 * fallback. It uses Glide for asynchronous loading of icons from the system ContentResolver.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun Thumbnail(
    mimeType: String?,
    selectionState: RowSelectionState = RowSelectionState.None,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(32.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest,
                    RoundedCornerShape(8.dp),
                )
                .clip(RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (selectionState == RowSelectionState.CheckSelect) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(24.dp).testTag("thumbnail_check_select"),
                tint = MaterialTheme.colorScheme.primary,
            )
            return@Box
        }

        val normalizedMimeType = remember(mimeType) { mimeType?.lowercase(Locale.ROOT) }
        val isDirectory = normalizedMimeType == MIME_TYPE_DIR

        if (normalizedMimeType.isNullOrBlank() || isDirectory) {
            val fallbackIcon = if (isDirectory) Icons.Filled.Folder else Icons.Filled.Description
            val iconTint =
                if (isDirectory) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline

            FallbackIcon(imageVector = fallbackIcon, tint = iconTint)
        } else {
            GlideSubcomposition(
                model = MimeType(normalizedMimeType),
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
