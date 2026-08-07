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

package com.android.filesapp.shared

import android.os.Bundle
import androidx.exifinterface.media.ExifInterface
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class GpsCoordinates(val latitude: Double, val longitude: Double)

data class ExifOrientation(val degrees: Int, val isFlipped: Boolean) {
    override fun toString(): String =
        when (this) {
            Normal -> "Normal"
            FlipHorizontal -> "FlipHorizontal"
            Rotate180 -> "Rotate180"
            FlipVertical -> "FlipVertical"
            Transpose -> "Transpose"
            Rotate90 -> "Rotate90"
            Transverse -> "Transverse"
            Rotate270 -> "Rotate270"
            else -> "Unknown"
        }

    companion object {
        val Normal = ExifOrientation(0, false)
        val FlipHorizontal = ExifOrientation(0, true)
        val Rotate180 = ExifOrientation(180, false)
        val FlipVertical = ExifOrientation(180, true)
        val Transpose = ExifOrientation(90, true)
        val Rotate90 = ExifOrientation(90, false)
        val Transverse = ExifOrientation(270, true)
        val Rotate270 = ExifOrientation(270, false)
        val Unknown = ExifOrientation(-1, false)

        /**
         * Converts an integer EXIF orientation tag value (e.g. from [ExifInterface]) into a
         * strongly typed [ExifOrientation].
         */
        operator fun invoke(value: Int?): ExifOrientation {
            return when (value) {
                ExifInterface.ORIENTATION_NORMAL -> Normal
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> FlipHorizontal
                ExifInterface.ORIENTATION_ROTATE_180 -> Rotate180
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> FlipVertical
                ExifInterface.ORIENTATION_TRANSPOSE -> Transpose
                ExifInterface.ORIENTATION_ROTATE_90 -> Rotate90
                ExifInterface.ORIENTATION_TRANSVERSE -> Transverse
                ExifInterface.ORIENTATION_ROTATE_270 -> Rotate270
                else -> Unknown
            }
        }
    }
}

data class ExifData(
    val gpsCoordinates: GpsCoordinates? = null,
    val width: Int? = null,
    val height: Int? = null,
    val dateTime: Instant? = null,
    val dateTimeOriginal: Instant? = null,
    val dateTimeDigitized: Instant? = null,
    val make: String? = null,
    val model: String? = null,
    val orientation: ExifOrientation = ExifOrientation.Unknown,
)

fun ExifInterface.toExifData(): ExifData {
    val gpsCoordinates = latLong?.let { GpsCoordinates(it[0], it[1]) }
    val width =
        getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0).takeIf { it > 0 }
            ?: getAttributeInt(ExifInterface.TAG_PIXEL_X_DIMENSION, 0).takeIf { it > 0 }
    val height =
        getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0).takeIf { it > 0 }
            ?: getAttributeInt(ExifInterface.TAG_PIXEL_Y_DIMENSION, 0).takeIf { it > 0 }
    val dateTime = dateTime.takeIf { it != -1L }?.let { Instant.ofEpochMilli(it) }
    val dateTimeOriginal = dateTimeOriginal.takeIf { it != -1L }?.let { Instant.ofEpochMilli(it) }
    val dateTimeDigitized = dateTimeDigitized.takeIf { it != -1L }?.let { Instant.ofEpochMilli(it) }
    val make = getAttribute(ExifInterface.TAG_MAKE)
    val model = getAttribute(ExifInterface.TAG_MODEL)
    val orientation =
        ExifOrientation(
            getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        )

    return ExifData(
        gpsCoordinates = gpsCoordinates,
        width = width,
        height = height,
        dateTime = dateTime,
        dateTimeOriginal = dateTimeOriginal,
        dateTimeDigitized = dateTimeDigitized,
        make = make,
        model = model,
        orientation = orientation,
    )
}

fun Bundle.toExifData(): ExifData {
    val lat = getString(ExifInterface.TAG_GPS_LATITUDE)
    val latRef = getString(ExifInterface.TAG_GPS_LATITUDE_REF)
    val lon = getString(ExifInterface.TAG_GPS_LONGITUDE)
    val lonRef = getString(ExifInterface.TAG_GPS_LONGITUDE_REF)

    val gpsCoordinates =
        if (lat != null && latRef != null && lon != null && lonRef != null) {
            val latDeg = parseCoordinates(lat)
            val lonDeg = parseCoordinates(lon)
            if (latDeg != null && lonDeg != null) {
                val finalLat = if (latRef == "S") -latDeg else latDeg
                val finalLon = if (lonRef == "W") -lonDeg else lonDeg
                GpsCoordinates(finalLat, finalLon)
            } else null
        } else null

    val width = getIntOrString(ExifInterface.TAG_IMAGE_WIDTH)?.takeIf { it > 0 }
    val height = getIntOrString(ExifInterface.TAG_IMAGE_LENGTH)?.takeIf { it > 0 }

    val dateTime = getString(ExifInterface.TAG_DATETIME)?.let { parseExifDateTime(it) }
    val dateTimeOriginal =
        getString(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { parseExifDateTime(it) }
    val dateTimeDigitized =
        getString(ExifInterface.TAG_DATETIME_DIGITIZED)?.let { parseExifDateTime(it) }

    val make = getString(ExifInterface.TAG_MAKE)
    val model = getString(ExifInterface.TAG_MODEL)

    val orientation =
        ExifOrientation(
            getIntOrString(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        )

    return ExifData(
        gpsCoordinates = gpsCoordinates,
        width = width,
        height = height,
        dateTime = dateTime,
        dateTimeOriginal = dateTimeOriginal,
        dateTimeDigitized = dateTimeDigitized,
        make = make,
        model = model,
        orientation = orientation,
    )
}

private fun Bundle.getIntOrString(key: String, defaultValue: Int? = null): Int? {
    return getInt(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
        ?: getString(key)?.toIntOrNull()
        ?: defaultValue
}

private fun parseCoordinates(dms: String): Double? {
    val parts = dms.split(",")
    if (parts.size != 3) return null
    val deg = parseRatio(parts[0]) ?: return null
    val min = parseRatio(parts[1]) ?: return null
    val sec = parseRatio(parts[2]) ?: return null
    return deg + min / 60.0 + sec / 3600.0
}

private fun parseRatio(ratio: String): Double? {
    val parts = ratio.split("/")
    if (parts.size != 2) return ratio.toDoubleOrNull()
    val num = parts[0].toDoubleOrNull() ?: return null
    val den = parts[1].toDoubleOrNull() ?: return null
    if (den == 0.0) return null
    return num / den
}

private val EXIF_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US)

private fun parseExifDateTime(dateTimeStr: String): Instant? {
    return try {
        // TODO(b/529281724): handle timezone properly
        LocalDateTime.parse(dateTimeStr, EXIF_DATE_TIME_FORMATTER).toInstant(ZoneOffset.UTC)
    } catch (e: Exception) {
        null
    }
}
