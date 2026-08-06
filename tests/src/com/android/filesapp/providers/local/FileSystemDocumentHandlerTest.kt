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

package com.android.filesapp.providers.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FileSystemDocumentHandlerTest {
    @get:Rule val tempFolder = TemporaryFolder()

    private lateinit var handler: FileSystemDocumentHandler

    @Before
    fun setUp() {
        handler = FileSystemDocumentHandler()
    }

    @Test
    fun createUniqueFile_createsPhysicalFileSuccessfully() = runTest {
        val tempDir = tempFolder.newFolder("testDir")
        val file = handler.createUniqueFile(tempDir, "text/plain", "test")

        assertThat(file.exists()).isTrue()
        assertThat(file.isFile).isTrue()
        assertThat(file.name).isEqualTo("test.txt")
    }

    @Test
    fun createUniqueFile_appendsSuffixForCollisions() = runTest {
        val tempDir = tempFolder.newFolder("testDir")
        File(tempDir, "test.txt").createNewFile()
        val uniqueFile = handler.createUniqueFile(tempDir, "text/plain", "test")

        assertThat(uniqueFile.exists()).isTrue()
        assertThat(uniqueFile.name).isEqualTo("test (1).txt")
    }

    @Test
    fun createUniqueFile_extremelyLongExtension_throwsIllegalArgumentException() = runTest {
        val longExtension = "a".repeat(255)
        val tempDir = tempFolder.newFolder("testDirMime")

        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    handler.createUniqueFile(
                        tempDir,
                        "application/octet-stream",
                        "file.$longExtension",
                    )
                }
            }
        assertThat(exception.message).contains("Extension too long")
    }

    @Test
    fun createUniqueFile_allDots_doesNotEscapeParent() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "application/octet-stream", "...")

        assertThat(file.exists()).isTrue()
        // "..." gets split into ".." and "". Then ".." is sanitized to "(invalid)".
        assertThat(file.name).isEqualTo("(invalid)")
    }

    @Test
    fun createUniqueFile_keepsMatchingExtension() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")

        val file1 = handler.createUniqueFile(tempDir, "image/jpeg", "image.jpg")

        assertThat(file1.exists()).isTrue()
        assertThat(file1.name).isEqualTo("image.jpg")
    }

    @Test
    fun createUniqueFile_appendsCorrectExtensionWhenMismatched() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")

        val file2 = handler.createUniqueFile(tempDir, "image/jpeg", "image.txt")

        assertThat(file2.exists()).isTrue()
        assertThat(file2.name).isEqualTo("image.txt.jpg")
    }

    @Test
    fun createUniqueDirectory_createsDirectorySuccessfully() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")

        val dir = handler.createUniqueDirectory(tempDir, "MyFolder")

        assertThat(dir.exists()).isTrue()
        assertThat(dir.isDirectory).isTrue()
        assertThat(dir.name).isEqualTo("MyFolder")
    }

    @Test
    fun createUniqueDirectory_appendsSuffixForCollisions() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        File(tempDir, "MyFolder").mkdir()

        val dir = handler.createUniqueDirectory(tempDir, "MyFolder")

        assertThat(dir.exists()).isTrue()
        assertThat(dir.isDirectory).isTrue()
        assertThat(dir.name).isEqualTo("MyFolder (1)")
    }

    @Test
    fun createUniqueFile_sanitizesInvalidCharacters() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "text/plain", "my*bad/file?.txt")

        assertThat(file.exists()).isTrue()
        assertThat(file.name).isEqualTo("my_bad_file_.txt")
    }

    @Test
    fun createUniqueFile_extremelyLongName_truncatesSuccessfully() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val longName = "a".repeat(300)
        val file = handler.createUniqueFile(tempDir, "text/plain", longName)

        assertThat(file.exists()).isTrue()
        // Capped at 255 bytes. Extension ".txt" is 4 bytes, so name is trimmed to 251 bytes.
        assertThat(file.name.toByteArray(Charsets.UTF_8).size).isEqualTo(255)
        assertThat(file.name).startsWith("a".repeat(124) + "...")
        assertThat(file.name).endsWith("a".repeat(124) + ".txt")
    }

    @Test
    fun createUniqueFile_hiddenFile_preservesLeadingDot() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "application/octet-stream", ".nomedia")

        assertThat(file.exists()).isTrue()
        assertThat(file.name).isEqualTo(".nomedia")
    }

    @Test
    fun createUniqueFile_noExtensionInDisplayName_appendsMimeExtension() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "application/pdf", "document")

        assertThat(file.exists()).isTrue()
        assertThat(file.name).isEqualTo("document.pdf")
    }

    @Test
    fun createUniqueFile_multipleDotsInName_preservesIntermediateDots() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "application/octet-stream", "archive.tar.gz")

        assertThat(file.exists()).isTrue()
        assertThat(file.name).isEqualTo("archive.tar.gz")
    }

    @Test
    fun createUniqueFile_multibyteUnicodeAndEmoji_createsFileSuccessfully() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val file = handler.createUniqueFile(tempDir, "image/png", "사진_🐶_photo")

        assertThat(file.exists()).isTrue()
        assertThat(file.name).isEqualTo("사진_🐶_photo.png")
    }

    @Test
    fun createUniqueFile_longNameAndLongExtension_throwsIllegalArgumentException() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val longName = "a".repeat(300)
        val longExt = "b".repeat(300)

        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    handler.createUniqueFile(
                        tempDir,
                        "application/octet-stream",
                        "$longName.$longExt",
                    )
                }
            }
        assertThat(exception.message).contains("Extension too long")
    }

    @Test
    fun createUniqueDirectory_directoryWithDots_preservesDotsWithoutExtension() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        val dir = handler.createUniqueDirectory(tempDir, "folder.name.backup")

        assertThat(dir.exists()).isTrue()
        assertThat(dir.isDirectory).isTrue()
        assertThat(dir.name).isEqualTo("folder.name.backup")
    }

    @Test
    fun createUniqueFile_maxCollisionsExceeded_throwsIOException() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        File(tempDir, "file.txt").createNewFile()
        for (i in 1..32) {
            File(tempDir, "file ($i).txt").createNewFile()
        }

        var thrown = false
        try {
            handler.createUniqueFile(tempDir, "text/plain", "file.txt")
        } catch (e: IOException) {
            thrown = true
        }
        assertThat(thrown).isTrue()
    }

    @Test
    fun createUniqueDirectory_maxCollisionsExceeded_throwsIOException() = runTest {
        val tempDir = tempFolder.newFolder("testDirMime")
        File(tempDir, "folder").mkdir()
        for (i in 1..32) {
            File(tempDir, "folder ($i)").mkdir()
        }

        var thrown = false
        try {
            handler.createUniqueDirectory(tempDir, "folder")
        } catch (e: IOException) {
            thrown = true
        }
        assertThat(thrown).isTrue()
    }
}
