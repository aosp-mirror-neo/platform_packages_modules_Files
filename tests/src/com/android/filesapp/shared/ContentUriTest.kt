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

import android.net.Uri
import androidx.core.net.toUri
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ContentUriTest {

    @Test
    fun toDocumentUri_rootUri_returnsRoot() {
        val uri = "content://com.android.providers.media.documents/root/primary".toUri()

        val result = uri.toDocumentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.Root(
                    authority = "com.android.providers.media.documents",
                    rootId = "primary",
                )
            )
    }

    @Test
    fun toDocumentUri_treeUri_returnsTree() {
        val uri = "content://com.android.providers.media.documents/tree/tree123".toUri()

        val result = uri.toDocumentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.Tree(
                    authority = "com.android.providers.media.documents",
                    treeId = "tree123",
                )
            )
    }

    @Test
    fun toDocumentUri_treeDocumentUri_returnsTreeDocument() {
        val uri =
            "content://com.android.providers.media.documents/tree/tree123/document/doc456".toUri()

        val result = uri.toDocumentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.TreeDocument(
                    authority = "com.android.providers.media.documents",
                    treeId = "tree123",
                    documentId = "doc456",
                )
            )
    }

    @Test
    fun toDocumentUri_documentUri_returnsDocument() {
        val uri = "content://com.android.providers.media.documents/document/doc456".toUri()

        val result = uri.toDocumentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.Document(
                    authority = "com.android.providers.media.documents",
                    documentId = "doc456",
                )
            )
    }

    @Test
    fun toDocumentUri_withUserId_returnsDocument() {
        val uri = "content://0@com.android.providers.media.documents/document/doc456".toUri()

        val result = uri.toDocumentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.Document(
                    authority = "com.android.providers.media.documents",
                    documentId = "doc456",
                    userId = 0,
                )
            )
    }

    @Test
    fun toDocumentUri_invalidUserId_returnsFailure() {
        val nonNumericUserIdUri =
            "content://invalid@com.android.providers.media.documents/document/doc456".toUri()
        val emptyUserIdUri =
            "content://@com.android.providers.media.documents/document/doc456".toUri()
        val emptyAuthorityWithUserIdUri = "content://10@/document/doc456".toUri()

        assertThat(nonNumericUserIdUri.toDocumentUri().isFailure).isTrue()
        assertThat(emptyUserIdUri.toDocumentUri().isFailure).isTrue()
        assertThat(emptyAuthorityWithUserIdUri.toDocumentUri().isFailure).isTrue()
    }

    @Test
    fun toDocumentUri_nonContentScheme_returnsFailure() {
        val fileUri = "file:///root/primary".toUri()
        val httpUri = "http://com.android.providers.media.documents/document/doc456".toUri()
        val httpsUri = "https://example.com/tree/tree123".toUri()

        assertThat(fileUri.toDocumentUri().isFailure).isTrue()
        assertThat(httpUri.toDocumentUri().isFailure).isTrue()
        assertThat(httpsUri.toDocumentUri().isFailure).isTrue()
    }

    @Test
    fun toDocumentUri_missingAuthority_returnsFailure() {
        val uriWithoutAuthority = "content:///document/doc456".toUri()

        assertThat(uriWithoutAuthority.toDocumentUri().isFailure).isTrue()
    }

    @Test
    fun toDocumentUri_invalidPaths_returnsFailure() {
        val emptyUri = Uri.EMPTY
        val singleSegmentUri = "content://com.android.providers.media.documents/root".toUri()
        val threeSegmentUri =
            "content://com.android.providers.media.documents/root/primary/extra".toUri()
        val unknownSegmentUri =
            "content://com.android.providers.media.documents/other/primary".toUri()
        val invalidTreeDocumentSegmentUri =
            "content://com.android.providers.media.documents/tree/tree123/other/doc456".toUri()

        assertThat(emptyUri.toDocumentUri().isFailure).isTrue()
        assertThat(singleSegmentUri.toDocumentUri().isFailure).isTrue()
        assertThat(threeSegmentUri.toDocumentUri().isFailure).isTrue()
        assertThat(unknownSegmentUri.toDocumentUri().isFailure).isTrue()
        assertThat(invalidTreeDocumentSegmentUri.toDocumentUri().isFailure).isTrue()
    }

    @Test
    fun toContentUri_mediaUri_returnsMediaUri() {
        val uri = "content://media/external/images/media/123".toUri()

        val result = uri.toContentUri()

        assertThat(result.getOrNull()).isEqualTo(MediaUri(path = "/external/images/media/123"))
    }

    @Test
    fun toContentUri_mediaUriWithUserId_returnsMediaUri() {
        val uri = "content://10@media/external/images/media/123".toUri()

        val result = uri.toContentUri()

        assertThat(result.getOrNull())
            .isEqualTo(MediaUri(path = "/external/images/media/123", userId = 10))
    }

    @Test
    fun toContentUri_documentUri_returnsDocumentUri() {
        val uri = "content://com.android.providers.media.documents/document/doc456".toUri()

        val result = uri.toContentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                DocumentUri.Document(
                    authority = "com.android.providers.media.documents",
                    documentId = "doc456",
                )
            )
    }

    @Test
    fun toContentUri_otherUri_returnsOther() {
        val uri = "content://com.example.provider/custom/path/to/item".toUri()

        val result = uri.toContentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                ContentUri.Other(authority = "com.example.provider", path = "/custom/path/to/item")
            )
    }

    @Test
    fun toContentUri_otherUriWithUserId_returnsOther() {
        val uri = "content://5@com.example.provider/custom/path".toUri()

        val result = uri.toContentUri()

        assertThat(result.getOrNull())
            .isEqualTo(
                ContentUri.Other(
                    authority = "com.example.provider",
                    path = "/custom/path",
                    userId = 5,
                )
            )
    }

    @Test
    fun toMediaUri_mediaUri_returnsMediaUri() {
        val uri = "content://media/external/video/media/456".toUri()

        val result = uri.toMediaUri()

        assertThat(result.getOrNull()).isEqualTo(MediaUri(path = "/external/video/media/456"))
    }

    @Test
    fun toMediaUri_nonMediaUri_returnsFailure() {
        val docUri = "content://com.android.providers.media.documents/document/doc456".toUri()
        val otherUri = "content://com.example.provider/custom/path".toUri()

        assertThat(docUri.toMediaUri().isFailure).isTrue()
        assertThat(otherUri.toMediaUri().isFailure).isTrue()
    }

    @Test
    fun toUri_root_returnsCorrectUri() {
        val docUri =
            DocumentUri.Root(
                authority = "com.android.providers.media.documents",
                rootId = "primary",
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://com.android.providers.media.documents/root/primary".toUri())
    }

    @Test
    fun toUri_tree_returnsCorrectUri() {
        val docUri =
            DocumentUri.Tree(
                authority = "com.android.providers.media.documents",
                treeId = "tree123",
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://com.android.providers.media.documents/tree/tree123".toUri())
    }

    @Test
    fun toUri_treeDocument_returnsCorrectUri() {
        val docUri =
            DocumentUri.TreeDocument(
                authority = "com.android.providers.media.documents",
                treeId = "tree123",
                documentId = "doc456",
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo(
                "content://com.android.providers.media.documents/tree/tree123/document/doc456"
                    .toUri()
            )
    }

    @Test
    fun toUri_document_returnsCorrectUri() {
        val docUri =
            DocumentUri.Document(
                authority = "com.android.providers.media.documents",
                documentId = "doc456",
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://com.android.providers.media.documents/document/doc456".toUri())
    }

    @Test
    fun toUri_rootWithUserId_returnsCorrectUri() {
        val docUri =
            DocumentUri.Root(
                authority = "com.android.providers.media.documents",
                rootId = "primary",
                userId = 10,
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://10@com.android.providers.media.documents/root/primary".toUri())
    }

    @Test
    fun toUri_treeWithUserId_returnsCorrectUri() {
        val docUri =
            DocumentUri.Tree(
                authority = "com.android.providers.media.documents",
                treeId = "tree123",
                userId = 10,
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://10@com.android.providers.media.documents/tree/tree123".toUri())
    }

    @Test
    fun toUri_treeDocumentWithUserId_returnsCorrectUri() {
        val docUri =
            DocumentUri.TreeDocument(
                authority = "com.android.providers.media.documents",
                treeId = "tree123",
                documentId = "doc456",
                userId = 10,
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo(
                "content://10@com.android.providers.media.documents/tree/tree123/document/doc456"
                    .toUri()
            )
    }

    @Test
    fun toUri_documentWithUserId_returnsCorrectUri() {
        val docUri =
            DocumentUri.Document(
                authority = "com.android.providers.media.documents",
                documentId = "doc456",
                userId = 0,
            )

        val result = docUri.toUri()

        assertThat(result)
            .isEqualTo("content://0@com.android.providers.media.documents/document/doc456".toUri())
    }

    @Test
    fun toUri_mediaUri_returnsCorrectUri() {
        val mediaUri = MediaUri(path = "/external/images/media/123")

        val result = mediaUri.toUri()

        assertThat(result).isEqualTo("content://media/external/images/media/123".toUri())
    }

    @Test
    fun toUri_mediaUriWithUserId_returnsCorrectUri() {
        val mediaUri = MediaUri(path = "/external/images/media/123", userId = 10)

        val result = mediaUri.toUri()

        assertThat(result).isEqualTo("content://10@media/external/images/media/123".toUri())
    }

    @Test
    fun toUri_other_returnsCorrectUri() {
        val otherUri =
            ContentUri.Other(authority = "com.example.provider", path = "/custom/path/to/item")

        val result = otherUri.toUri()

        assertThat(result).isEqualTo("content://com.example.provider/custom/path/to/item".toUri())
    }

    @Test
    fun toUri_otherWithUserId_returnsCorrectUri() {
        val otherUri =
            ContentUri.Other(authority = "com.example.provider", path = "/custom/path", userId = 5)

        val result = otherUri.toUri()

        assertThat(result).isEqualTo("content://5@com.example.provider/custom/path".toUri())
    }
}
