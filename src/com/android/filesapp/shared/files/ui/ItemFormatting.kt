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

package com.android.filesapp.shared.files.ui

import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.filesapp.shared.files.Directory
import com.android.filesapp.shared.files.File
import com.android.filesapp.shared.files.Item
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Returns the icon representing the [Item]. */
@Composable
fun Item.Icon(): ImageVector =
    when (this) {
        is File -> Icons.AutoMirrored.Filled.InsertDriveFile
        is Directory -> Icons.Filled.Folder
        else -> error("Unsupported item type")
    }

/** Returns the tint color for the icon. */
@Composable
fun Item.IconTint(): Color =
    when (this) {
        is File -> MaterialTheme.colorScheme.outline
        is Directory -> MaterialTheme.colorScheme.primaryFixedDim
        else -> error("Unsupported item type")
    }

/** Returns a formatted [Item] type. e.g. PNG Image, or MP3. */
@Composable
fun Item.FormattedType(): String =
    when (this) {
        is File -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: ""
        is Directory -> stringResource(com.android.filesapp.R.string.folder_type)
        else -> error("Unsupported item type")
    }

/** Returns a formatted size. e.g. 1.2 MB */
@Composable
fun Item.FormattedSize(): String =
    when (this) {
        is File -> Formatter.formatShortFileSize(LocalContext.current, size)
        is Directory -> stringResource(com.android.filesapp.R.string.empty_size)
        else -> error("Unsupported item type")
    }

/** Returns a formatted lastModified time. */
@Composable
fun Item.FormattedLastModified(): String {
    val context = LocalContext.current
    val targetDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(lastModifiedMs), ZoneId.systemDefault())
    val today = LocalDate.now()
    val targetDate = targetDateTime.toLocalDate()

    return if (targetDate.isEqual(today)) {
        targetDateTime.format(
            DateTimeFormatter.ofPattern(
                context.getString(com.android.filesapp.R.string.last_modified_time)
            )
        )
    } else {
        targetDateTime.format(
            DateTimeFormatter.ofPattern(
                context.getString(com.android.filesapp.R.string.last_modified_date)
            )
        )
    }
}
