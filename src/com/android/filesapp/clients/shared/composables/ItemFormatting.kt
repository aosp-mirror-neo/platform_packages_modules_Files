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

package com.android.filesapp.clients.shared.composables

import android.icu.text.MessageFormat
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Returns the icon representing the [Item]. */
@Composable
fun Item.Icon(): ImageVector =
    when (this) {
        is File -> Icons.AutoMirrored.Filled.InsertDriveFile
        is Directory -> Icons.Filled.Folder
        is Root -> Icons.Filled.Dns
    }

/** Returns the tint color for the icon. */
@Composable
fun Item.IconTint(): Color =
    when (this) {
        is File -> MaterialTheme.colorScheme.outline
        is Directory -> MaterialTheme.colorScheme.primaryFixedDim
        is Root -> MaterialTheme.colorScheme.tertiary
    }

/** Returns a formatted [Item] type. e.g. PNG Image, or MP3. */
@Composable
fun Item.FormattedType(): String =
    when (this) {
        is File -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: ""
        is Directory -> stringResource(R.string.folder_type)
        is Root -> stringResource(R.string.root_type)
    }

/** Returns a formatted size. e.g. 1.2 MB */
@Composable
fun Item.FormattedSize(): String =
    when (this) {
        is File -> Formatter.formatShortFileSize(LocalContext.current, size)
        is Directory -> stringResource(R.string.empty_size)
        is Root ->
            stringResource(
                R.string.root_size_format,
                Formatter.formatShortFileSize(LocalContext.current, availableBytes),
                Formatter.formatShortFileSize(LocalContext.current, totalBytes),
            )
    }

/** Returns a formatted lastModified time. */
@Composable
fun Item.FormattedLastModified(): String {
    val lastModifiedMs =
        when (this) {
            is File -> lastModifiedMs
            is Directory -> lastModifiedMs
            is Root -> return ""
        }

    // Round to day
    val today = LocalDateTime.now(LocalClock.current).toLocalDate()

    val lastModifiedTimePattern = stringResource(R.string.last_modified_time)
    val lastModifiedDatePattern = stringResource(R.string.last_modified_date)

    return remember(lastModifiedMs, today, lastModifiedTimePattern, lastModifiedDatePattern) {
        val targetDateTime =
            LocalDateTime.ofInstant(Instant.ofEpochMilli(lastModifiedMs), ZoneId.systemDefault())
        val targetDate = targetDateTime.toLocalDate()

        if (targetDate.isEqual(today)) {
            targetDateTime.format(DateTimeFormatter.ofPattern(lastModifiedTimePattern))
        } else {
            targetDateTime.format(DateTimeFormatter.ofPattern(lastModifiedDatePattern))
        }
    }
}

/**
 * Returns a formatted string representing the time since the item was last modified. This
 * implements a custom formatter instead using DateUtils.getRelativeTimeSpanString to have full
 * control over the formatting. e.g. we want '7h ago' instead of '7 hrs. ago'
 */
@Composable
fun Item.FormattedTimeSinceLastModified(): String {
    val lastModifiedMs =
        when (this) {
            is File -> lastModifiedMs
            is Directory -> lastModifiedMs
            is Root -> return ""
        }

    // Round to second
    val nowTruncated = LocalDateTime.now(LocalClock.current).truncatedTo(ChronoUnit.SECONDS)

    val justNow = stringResource(R.string.time_ago_just_now)
    val minsAgo = stringResource(R.string.time_ago_minutes)
    val hoursAgo = stringResource(R.string.time_ago_hours)
    val yearsAgo = stringResource(R.string.time_ago_years)
    val monthsAgo = stringResource(R.string.time_ago_months)
    val yesterday = stringResource(R.string.time_ago_yesterday)
    val daysAgo = stringResource(R.string.time_ago_days)

    return remember(
        lastModifiedMs,
        nowTruncated,
        justNow,
        minsAgo,
        hoursAgo,
        yearsAgo,
        monthsAgo,
        yesterday,
        daysAgo,
    ) {
        val time =
            LocalDateTime.ofInstant(Instant.ofEpochMilli(lastModifiedMs), ZoneId.systemDefault())

        val duration = Duration.between(time, nowTruncated)

        when {
            duration.seconds < 60 -> justNow
            duration.toMinutes() < 60 ->
                MessageFormat.format(minsAgo, mapOf("count" to duration.toMinutes()))
            duration.toHours() < 24 ->
                MessageFormat.format(hoursAgo, mapOf("count" to duration.toHours()))
            else -> {
                val period = Period.between(time.toLocalDate(), nowTruncated.toLocalDate())
                when {
                    period.years > 0 ->
                        MessageFormat.format(yearsAgo, mapOf("count" to period.years))
                    period.months > 0 ->
                        MessageFormat.format(monthsAgo, mapOf("count" to period.months))
                    else ->
                        if (period.days == 1) {
                            yesterday
                        } else {
                            MessageFormat.format(daysAgo, mapOf("count" to period.days))
                        }
                }
            }
        }
    }
}
