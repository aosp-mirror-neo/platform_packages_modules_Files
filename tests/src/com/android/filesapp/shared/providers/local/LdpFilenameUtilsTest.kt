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

package com.android.filesapp.shared.providers.local

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import com.google.common.truth.Truth.assertThat
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class BuildValidFatFilenameParameterizedTest(
    private val input: String,
    private val expected: String,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun data(): Collection<Array<Any>> {
            return listOf(
                arrayOf("my*invalid:file.txt", "my_invalid_file.txt"),
                arrayOf("", "(invalid)"),
                arrayOf(".", "(invalid)"),
                arrayOf("..", "(invalid)"),
                arrayOf("...", "(invalid)"),
                arrayOf("   ", "(invalid)"),
                arrayOf(" . ", "(invalid)"),
                arrayOf("trailing_spaces   ", "trailing_spaces"),
                arrayOf("trailing_dots...", "trailing_dots"),
                arrayOf("mixed_trailing . . ", "mixed_trailing"),
                arrayOf("valid_name.txt", "valid_name.txt"),
                arrayOf("emoji_\uD83D\uDC36.jpg", "emoji_\uD83D\uDC36.jpg"),
                arrayOf(
                    "my/nested\\file?name|with<invalid>chars\"",
                    "my_nested_file_name_with_invalid_chars_",
                ),
                arrayOf(".nomedia", ".nomedia"),
                arrayOf(".gitignore", ".gitignore"),
                arrayOf("control_\u0000\u0001\u001f_chars", "control_____chars"),
                arrayOf("delete_\u007f_char", "delete___char"),
                arrayOf("cjk_中文_日本語.doc", "cjk_中文_日本語.doc"),
                arrayOf("arabic_العربية.txt", "arabic_العربية.txt"),
                arrayOf("quotes_\"and\"_colons:", "quotes__and__colons_"),
            )
        }
    }

    @Test
    fun buildValidFatFilename_sanitizesCorrectly() {
        assertThat(LdpFilenameUtils.buildValidFatFilename(input)).isEqualTo(expected)
    }
}

@RunWith(Parameterized::class)
class SplitFileNameParameterizedTest(
    private val mimeType: String,
    private val displayName: String,
    private val expectedName: String,
    private val expectedExtension: String?,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "splitFileName({0}, {1}) = ({2}, {3})")
        fun data(): Collection<Array<Any?>> {
            return listOf(
                arrayOf(MIME_TYPE_DIR, "MyDirectory", "MyDirectory", null),
                arrayOf(MIME_TYPE_DIR, "Folder.with.dots", "Folder.with.dots", null),
                arrayOf("application/octet-stream", ".nomedia", ".nomedia", null),
                arrayOf("application/octet-stream", ".gitignore", ".gitignore", null),
                arrayOf("image/jpeg", "image.jpg", "image", "jpg"),
                arrayOf("image/jpeg", "image.jpeg", "image", "jpeg"),
                arrayOf("image/jpeg", "image.txt", "image.txt", "jpg"),
                arrayOf("image/png", "photo", "photo", "png"),
                arrayOf("text/plain", "notes.txt", "notes", "txt"),
                arrayOf("text/plain", "notes", "notes", "txt"),
                arrayOf("application/pdf", "document.pdf", "document", "pdf"),
                arrayOf("application/octet-stream", "data.bin", "data", "bin"),
                arrayOf("application/octet-stream", "raw_data", "raw_data", null),
                arrayOf("audio/mpeg", "song.mp3", "song", "mp3"),
            )
        }
    }

    @Test
    fun splitFileName_splitsCorrectly() {
        val result = LdpFilenameUtils.splitFileName(mimeType, displayName)
        assertThat(result.name).isEqualTo(expectedName)
        assertThat(result.extension).isEqualTo(expectedExtension)
    }
}

@RunWith(Parameterized::class)
class TrimFilenameParameterizedTest(
    private val input: String,
    private val maxBytes: Int,
    private val expected: String,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "trimFilename({0}, {1}) = {2}")
        fun data(): Collection<Array<Any>> {
            return listOf(
                arrayOf("hello", 10, "hello"),
                arrayOf("abcdef", 6, "abcdef"),
                arrayOf("abcdefg", 6, "a...fg"),
                arrayOf("abcdefgh", 6, "a...gh"),
                arrayOf("abcdefghij", 7, "ab...ij"),
                arrayOf("abcdef", 3, "..."),
                arrayOf("abcdef", 4, "...f"),
                arrayOf("abcdef", 5, "a...f"),
                arrayOf("long_extension_12345", 10, "lon...2345"),
                arrayOf("日本語のファイル名", 15, "日本...ル名"),
                arrayOf("مستندات_عربية", 10, "م...ية"),
                arrayOf("dog_\uD83D\uDC36_cat", 10, "dog..._cat"),
            )
        }
    }

    @Test
    fun trimFilename_truncatesToExpected() {
        val builder = StringBuilder(input)
        LdpFilenameUtils.trimFilename(builder, maxBytes)
        val result = builder.toString()
        assertThat(result).isEqualTo(expected)
        assertThat(result.toByteArray(Charsets.UTF_8).size).isAtMost(maxBytes)
    }
}

@RunWith(JUnit4::class)
class LdpFilenameUtilsTest {

    @Test
    fun trimFilename_truncatesLongString() {
        val longName = StringBuilder("a".repeat(300))
        LdpFilenameUtils.trimFilename(longName, 255)
        val resultBytes = longName.toString().toByteArray(Charsets.UTF_8).size
        assertThat(resultBytes).isAtMost(255)
    }

    @Test
    fun trimFilename_100kCharacters_completesFastWithoutAnr() {
        val extremelyLongName = StringBuilder("a".repeat(100_000))
        val elapsedMs = measureTimeMillis { LdpFilenameUtils.trimFilename(extremelyLongName, 255) }
        val resultBytes = extremelyLongName.toString().toByteArray(Charsets.UTF_8).size
        assertThat(resultBytes).isAtMost(255)
        assertThat(elapsedMs).isLessThan(100)
    }

    @Test
    fun trimFilename_maxBytesLessThan3_throwsIllegalArgumentException() {
        val input = StringBuilder("test")
        val expected =
            assertThrows(IllegalArgumentException::class.java) {
                LdpFilenameUtils.trimFilename(input, 2)
            }
        assertThat(expected.message).contains("maxBytes must be at least 3")
    }

    @Test
    fun trimFilename_stringAlreadyWithinLimit_doesNotModify() {
        val input = StringBuilder("short_name.txt")
        LdpFilenameUtils.trimFilename(input, 50)
        assertThat(input.toString()).isEqualTo("short_name.txt")
    }

    @Test
    fun trimFilename_stringWithOnlyDots_truncatesCorrectly() {
        val input = StringBuilder(".".repeat(20))
        LdpFilenameUtils.trimFilename(input, 5)
        val result = input.toString()
        assertThat(result).isEqualTo(".....")
        assertThat(result.toByteArray(Charsets.UTF_8).size).isAtMost(5)
    }

    @Test
    fun buildValidFatFilename_preservesSurrogatePairs() {
        // Dog emoji (U+1F436) consists of 2 Chars: \uD83D\uDC36
        val emojiName = "dog_\uD83D\uDC36_pic.jpg"
        val result = LdpFilenameUtils.buildValidFatFilename(emojiName)
        assertThat(result).isEqualTo("dog_\uD83D\uDC36_pic.jpg")
    }

    @Test
    fun trimFilename_truncatesWithoutSplittingSurrogatePairs() {
        // A single dog emoji is 4 bytes in UTF-8. 64 emojis = 256 bytes.
        // It should truncate to 63 emojis (252 bytes) to stay under 255 bytes limit.
        val emoji = "\uD83D\uDC36"
        val input = StringBuilder(emoji.repeat(64))

        LdpFilenameUtils.trimFilename(input, 255)

        val bytes = input.toString().toByteArray(Charsets.UTF_8)
        assertThat(bytes.size).isAtMost(255)

        // 63 emojis remaining (126 chars) + 3 chars for "..." = 129 length
        assertThat(input.length).isEqualTo(129)
        assertThat(input.toString()).isEqualTo(emoji.repeat(31) + "..." + emoji.repeat(32))
    }

    @Test
    fun trimFilename_minMaxBytes3_returnsEllipsis() {
        val input = StringBuilder("abcdefgh")
        LdpFilenameUtils.trimFilename(input, 3)
        assertThat(input.toString()).isEqualTo("...")
    }

    @Test
    fun trimFilename_insertPosFallsInsideSurrogatePair_shiftsInsertionPoint() {
        val emoji = "\uD83D\uDC36"
        val input = StringBuilder(emoji.repeat(3))
        // 3 emojis = 12 bytes. With maxBytes = 7, it reduces to 1 emoji (4 bytes) + 3 bytes "..." =
        // 7 bytes.
        LdpFilenameUtils.trimFilename(input, 7)
        assertThat(input.toString()).isEqualTo("...$emoji")
    }
}
