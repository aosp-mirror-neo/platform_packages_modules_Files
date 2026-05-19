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
}
