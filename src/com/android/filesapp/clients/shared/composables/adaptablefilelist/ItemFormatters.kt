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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.MimeType
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun formatSize(sizeBytes: Long?): String {
    return if (sizeBytes == null || sizeBytes < 0) {
        stringResource(R.string.empty_size)
    } else {
        Formatter.formatShortFileSize(LocalContext.current, sizeBytes)
    }
}

@Composable
fun formatType(mimeType: MimeType): String {
    return when (mimeType) {
        is MimeType.Dir -> stringResource(R.string.folder_type)
        is MimeType.File.Unknown -> ""
        is MimeType.File.Type ->
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.value) ?: ""
    }
}

@Composable
fun formatDate(dateModified: Long?): String {
    if (dateModified == null) {
        return ""
    }
    val clock = LocalClock.current
    val locale = LocalConfiguration.current.locales[0]
    val lastModifiedTimePattern = stringResource(R.string.last_modified_time)
    val lastModifiedDatePattern = stringResource(R.string.last_modified_date)

    val timeFormatter =
        remember(lastModifiedTimePattern, locale) {
            DateTimeFormatter.ofPattern(lastModifiedTimePattern).withLocale(locale)
        }
    val dateFormatter =
        remember(lastModifiedDatePattern, locale) {
            DateTimeFormatter.ofPattern(lastModifiedDatePattern).withLocale(locale)
        }

    // Cache the expensive Instant and LocalDateTime conversion to prevent redundant work during
    // recomposition.
    val targetDateTime =
        remember(dateModified, clock) {
            LocalDateTime.ofInstant(Instant.ofEpochMilli(dateModified), clock.zone)
        }
    val today = LocalDateTime.now(clock).toLocalDate()

    return if (targetDateTime.toLocalDate().isEqual(today)) {
        targetDateTime.format(timeFormatter)
    } else {
        targetDateTime.format(dateFormatter)
    }
}
