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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class MimeTypeTest {
    @Test
    fun parse_validMimeType() {
        val mimeType = MimeType.File.Type("image", "png")
        assertThat(mimeType.value).isEqualTo("image/png")
        assertThat(mimeType.major).isEqualTo("image")
        assertThat(mimeType.minor).isEqualTo("png")
    }

    @Test
    fun parse_missingMinorType_returnsUnknown() {
        assertThat(MimeType.File("image")).isEqualTo(MimeType.File.Unknown)
    }

    @Test
    fun parse_invalidFormat_returnsUnknown() {
        assertThat(MimeType.File("image/")).isEqualTo(MimeType.File.Unknown)
        assertThat(MimeType.File("/png")).isEqualTo(MimeType.File.Unknown)
        assertThat(MimeType.File("/")).isEqualTo(MimeType.File.Unknown)
    }

    @Test
    fun parse_nullOrBlank_returnsUnknown() {
        assertThat(MimeType.File(null)).isEqualTo(MimeType.File.Unknown)
        assertThat(MimeType.File("")).isEqualTo(MimeType.File.Unknown)
        assertThat(MimeType.File("   ")).isEqualTo(MimeType.File.Unknown)
    }

    @Test
    fun equals() {
        assertThat(MimeType.File.Type("text", "plain"))
            .isEqualTo(MimeType.File.Type("text", "plain"))
        assertThat(MimeType.File.Type("text", "plain"))
            .isNotEqualTo(MimeType.File.Type("text", "html"))
    }

    @Test
    fun toString_type() {
        assertThat(MimeType.File.Type("text", "plain").toString()).isEqualTo("MIME(text/plain)")
    }

    @Test
    fun toString_unknown() {
        assertThat(MimeType.File.Unknown.toString()).isEqualTo("MIME(unknown)")
    }

    @Test
    fun isImage_returnsTrue_forImageTypes() {
        assertThat(MimeType("image/jpeg").isImage()).isTrue()
        assertThat(MimeType("image/png").isImage()).isTrue()
        assertThat(MimeType("image/gif").isImage()).isTrue()
        assertThat(MimeType("IMAGE/PNG").isImage()).isTrue()
    }

    @Test
    fun isImage_returnsFalse_forNonImageTypes() {
        assertThat(MimeType("video/mp4").isImage()).isFalse()
        assertThat(MimeType("application/pdf").isImage()).isFalse()
        assertThat(MimeType.Dir.isImage()).isFalse()
        assertThat(MimeType.File.Unknown.isImage()).isFalse()
    }

    @Test
    fun isVideo_returnsTrue_forVideoTypes() {
        assertThat(MimeType("video/mp4").isVideo()).isTrue()
        assertThat(MimeType("video/quicktime").isVideo()).isTrue()
        assertThat(MimeType("VIDEO/MKV").isVideo()).isTrue()
    }

    @Test
    fun isVideo_returnsFalse_forNonVideoTypes() {
        assertThat(MimeType("image/jpeg").isVideo()).isFalse()
        assertThat(MimeType("application/pdf").isVideo()).isFalse()
        assertThat(MimeType.Dir.isVideo()).isFalse()
        assertThat(MimeType.File.Unknown.isVideo()).isFalse()
    }

    @Test
    fun isPdf_returnsTrue_forPdfType() {
        assertThat(MimeType("application/pdf").isPdf()).isTrue()
        assertThat(MimeType("APPLICATION/PDF").isPdf()).isTrue()
    }

    @Test
    fun isPdf_returnsFalse_forNonPdfTypes() {
        assertThat(MimeType("image/jpeg").isPdf()).isFalse()
        assertThat(MimeType("video/mp4").isPdf()).isFalse()
        assertThat(MimeType.Dir.isPdf()).isFalse()
        assertThat(MimeType.File.Unknown.isPdf()).isFalse()
    }

    @Test
    fun isAudio_returnsTrue_forAudioTypes() {
        assertThat(MimeType("audio/mpeg").isAudio()).isTrue()
        assertThat(MimeType("audio/ogg").isAudio()).isTrue()
        assertThat(MimeType("AUDIO/WAV").isAudio()).isTrue()
    }

    @Test
    fun isAudio_returnsFalse_forNonAudioTypes() {
        assertThat(MimeType("image/jpeg").isAudio()).isFalse()
        assertThat(MimeType("video/mp4").isAudio()).isFalse()
        assertThat(MimeType.Dir.isAudio()).isFalse()
        assertThat(MimeType.File.Unknown.isAudio()).isFalse()
    }

    @Test
    fun matches_exactMatch() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matches("image/png")).isTrue()
        assertThat(png.matches("image/jpeg")).isFalse()
        assertThat(png.matches("text/plain")).isFalse()
    }

    @Test
    fun matches_majorWildcard() {
        val png = MimeType.File.Type("image", "png")
        val jpeg = MimeType.File.Type("image", "jpeg")
        val pdf = MimeType.File.Type("application", "pdf")

        assertThat(png.matches("image/*")).isTrue()
        assertThat(jpeg.matches("image/*")).isTrue()
        assertThat(pdf.matches("image/*")).isFalse()
    }

    @Test
    fun matches_universalWildcard() {
        val png = MimeType.File.Type("image", "png")
        val pdf = MimeType.File.Type("application", "pdf")
        val unknown = MimeType.File.Unknown
        val dir = MimeType.Dir

        assertThat(png.matches("*/*")).isTrue()
        assertThat(png.matches("*")).isTrue()
        assertThat(pdf.matches("*/*")).isTrue()
        assertThat(unknown.matches("*/*")).isTrue()
        assertThat(unknown.matches("*")).isTrue()
        assertThat(dir.matches("*/*")).isTrue()
    }

    @Test
    fun matches_caseInsensitive() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matches("IMAGE/PNG")).isTrue()
        assertThat(png.matches("IMAGE/*")).isTrue()
    }

    @Test
    fun matches_invalidFilter_returnsFalse() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matches("")).isFalse()
        assertThat(png.matches("   ")).isFalse()
        assertThat(png.matches("image/")).isFalse()
        assertThat(png.matches("/png")).isFalse()
        assertThat(png.matches("invalid")).isFalse()
    }

    @Test
    fun matches_unknownMimeType() {
        val unknown = MimeType.File.Unknown
        assertThat(unknown.matches("image/png")).isFalse()
        assertThat(unknown.matches("image/*")).isFalse()
        assertThat(unknown.matches("*/*")).isTrue()
    }

    @Test
    fun matches_directory() {
        val dir = MimeType.Dir
        assertThat(dir.matches("vnd.android.document/directory")).isTrue()
        assertThat(dir.matches("vnd.android.document/*")).isTrue()
        assertThat(dir.matches("*/*")).isTrue()
        assertThat(dir.matches("image/*")).isFalse()
        assertThat(dir.matches("image/png")).isFalse()
    }

    @Test
    fun matchesAny_emptyFilters_returnsTrue() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matchesAny(emptySet())).isTrue()
    }

    @Test
    fun matchesAny_matchingFilterInSet_returnsTrue() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matchesAny(setOf("text/plain", "image/png"))).isTrue()
        assertThat(png.matchesAny(setOf("application/*", "image/*"))).isTrue()
    }

    @Test
    fun matchesAny_noMatchingFilterInSet_returnsFalse() {
        val png = MimeType.File.Type("image", "png")
        assertThat(png.matchesAny(setOf("text/plain", "application/pdf"))).isFalse()
        assertThat(png.matchesAny(setOf("video/*", "audio/*"))).isFalse()
    }
}
