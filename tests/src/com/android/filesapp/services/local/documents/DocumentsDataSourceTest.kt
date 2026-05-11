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
package com.android.filesapp.services.local.documents

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.ResolveInfo
import android.database.ContentObserver
import android.database.MatrixCursor
import android.net.Uri
import android.os.UserHandle
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Correspondence.from
import com.google.common.truth.IterableSubject
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.FileNotFoundException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsDataSourceTest {

    data class FakeRoot(val id: String, val title: String)

    data class FakeDocument(
        val id: String,
        val displayName: String,
        val size: Long = 100L,
        val lastModified: Long = 123456789L,
        val mimeType: String = "text/plain",
    )

    fun authId(suffix: String) = AuthorityId("org.example.$suffix", "org.example.$suffix.documents")

    private val userHandle = UserHandle.of(0)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val mockContext = mock<Context>()
    private val mockContentResolver = mock<ContentResolver>()
    private val mockPackageManager = mock<PackageManager>()
    private val mockContentProviderClient = mock<ContentProviderClient>()
    private val mockPackageMonitor = mock<PackageMonitor>()

    // Fake package management.
    private lateinit var fakeRoots: MutableMap<AuthorityId, List<FakeRoot>>
    private lateinit var authorityChangesFlow: MutableStateFlow<AuthoritySet>
    private lateinit var contentObservers: MutableMap<Uri, ContentObserver>
    // Fake document query results.
    private lateinit var fakeDocuments: MutableMap<Uri, List<FakeDocument>>

    @Before
    fun setUp() {
        // Fake authorities.
        fakeRoots =
            mutableMapOf(
                authId("a") to listOf(FakeRoot("root-a1", "A1"), FakeRoot("root-a2", "A2")),
                authId("b") to listOf(FakeRoot("root-b1", "B1"), FakeRoot("root-b2", "B2")),
            )
        // The real implementation sends a non-empty initial value.
        authorityChangesFlow =
            MutableStateFlow(AuthoritySet().authoritiesUpdated(fakeRoots.keys.toList()))
        whenever(mockPackageMonitor.observeDocumentsProviderAuthorities(userHandle))
            .thenReturn(authorityChangesFlow)

        // Fake ContentProviderClient.
        whenever(mockContext.contentResolver).thenReturn(mockContentResolver)
        whenever(mockContext.packageManager).thenReturn(mockPackageManager)
        whenever(mockContentResolver.acquireUnstableContentProviderClient(any<Uri>())).thenAnswer {
            invocation ->
            val uri = invocation.getArgument<Uri>(0)
            fakeRoots.keys
                .find { it.authorityName == uri.authority }
                ?.let { mockContentProviderClient }
        }
        // Needed by DocumentsContract.{isRootUri,isDocumentUri}
        whenever(mockPackageManager.queryIntentContentProviders(any<Intent>(), eq(0))).thenAnswer {
            invocation ->
            val intent = invocation.getArgument<Intent>(0)
            if (intent.action == DocumentsContract.PROVIDER_INTERFACE) {
                val forPackage = intent.`package`
                fakeRoots
                    .filterKeys { forPackage == null || it.packageName == forPackage }
                    .map { (authId, _) ->
                        ResolveInfo().apply {
                            providerInfo =
                                ProviderInfo().apply {
                                    this.packageName = authId.packageName
                                    this.name = "Provider(${authId.authorityName})"
                                    this.authority = authId.authorityName
                                }
                        }
                    }
            } else {
                emptyList()
            }
        }

        // Fake document queries.
        fakeDocuments = mutableMapOf()
        whenever(
                mockContentProviderClient.query(
                    // Raw string check to avoid calls into package manager.
                    argThat { path?.startsWith("/root") ?: false },
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                )
            )
            .thenAnswer { invocation ->
                val uri = invocation.getArgument<Uri>(0)
                fakeRoots.keys
                    .find { it.authorityName == uri.authority }
                    ?.let { testRootsCursor(uri, fakeRoots[it] ?: emptyList()) }
            }
        whenever(
                mockContentProviderClient.query(
                    // Raw string check to avoid calls into package manager.
                    argThat { path?.startsWith("/document") ?: false },
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                    anyOrNull(),
                )
            )
            .thenAnswer { invocation ->
                val uri = invocation.getArgument<Uri>(0)
                fakeDocuments[uri]?.let { testDocumentsCursor(uri, it) }
            }
        contentObservers = mutableMapOf()
    }

    private fun updatePackages(block: (AuthoritySet) -> AuthoritySet) {
        authorityChangesFlow.value = block(authorityChangesFlow.value)
    }

    private inner class TestCursor(val uri: Uri, columnNames: Array<String>) :
        MatrixCursor(columnNames) {
        override fun registerContentObserver(observer: ContentObserver) {
            contentObservers[uri] = observer
        }

        override fun unregisterContentObserver(observer: ContentObserver?) {
            // Only one observer per URI in tests.
            contentObservers.remove(uri)
        }
    }

    private fun testRootsCursor(uri: Uri, roots: List<FakeRoot>): MatrixCursor {
        // TODO(b/505174337): Return requested columns.
        val cursor =
            TestCursor(
                uri,
                arrayOf(
                    DocumentsContract.Root.COLUMN_ROOT_ID,
                    DocumentsContract.Root.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Root.COLUMN_TITLE,
                    DocumentsContract.Root.COLUMN_AVAILABLE_BYTES,
                    DocumentsContract.Root.COLUMN_CAPACITY_BYTES,
                ),
            )
        for (root in roots) {
            cursor.addRow(arrayOf<Any>(root.id, "doc_${root.id}", root.title, 123L, 1000L))
        }
        return cursor
    }

    private fun testDocumentsCursor(uri: Uri, docs: List<FakeDocument>): MatrixCursor {
        // TODO(b/505174337): Return requested columns.
        val cursor =
            TestCursor(
                uri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                ),
            )
        for (doc in docs) {
            cursor.addRow(
                arrayOf(doc.id, doc.displayName, doc.size, doc.lastModified, doc.mimeType)
            )
        }
        return cursor
    }

    private fun TestScope.createDataSource(): DocumentsDataSource {
        return DocumentsDataSource(
            mockContext,
            userHandle,
            mockPackageMonitor,
            backgroundScope,
            testDispatcher,
        )
    }

    @Test
    fun testRootAttributes() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootsChannel = dataSource.observeRoots()

            val roots = rootsChannel.first { it.isNotEmpty() }

            assertThat(roots).isRootsList("A1", "A2", "B1", "B2")
            val root = roots.find { it.displayName == "A1" }!!
            assertThat(root.displayName).isEqualTo("A1")
            assertThat(root.id)
                .isEqualTo(
                    ItemId(
                        DocumentsDataSource.SOURCE_NAME,
                        DocumentsContract.buildRootUri("org.example.a.documents", "root-a1")
                            .toString(),
                        0,
                    )
                )
            assertThat(root.availableBytes).isEqualTo(123L)
            assertThat(root.totalBytes).isEqualTo(1000L)
        }

    @Test
    fun testRootChanges() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootsChannel = dataSource.observeRoots().produceIn(backgroundScope)

            fun receive(): List<Root> {
                val result = rootsChannel.tryReceive()
                assertWithMessage("channel not empty").that(result.isSuccess).isTrue()
                return result.getOrThrow()
            }

            // Initial state.
            assertThat(receive()).isEmpty()
            assertThat(receive()).isRootsList("A1", "A2", "B1", "B2")

            // Add new authority `c`.
            updatePackages {
                fakeRoots[authId("c")] = listOf(FakeRoot("root-c1", "C1"))
                it.authoritiesUpdated(listOf(authId("c")))
            }
            assertThat(receive()).isRootsList("A1", "A2", "B1", "B2", "C1")

            // Add new root to authority `c`.
            updatePackages {
                fakeRoots[authId("c")] =
                    listOf(FakeRoot("root-c1", "C1"), FakeRoot("root-c2", "C2"))
                it.authoritiesUpdated(listOf(authId("c")))
            }
            assertThat(receive()).isRootsList("A1", "A2", "B1", "B2", "C1", "C2")

            // Remove root from authority `b`.
            updatePackages {
                fakeRoots[authId("b")] = listOf(FakeRoot("root-b1", "B1"))
                it.authoritiesUpdated(listOf(authId("b")))
            }
            assertThat(receive()).isRootsList("A1", "A2", "B1", "C1", "C2")

            // Update authority `b` (only root title).
            updatePackages {
                fakeRoots[authId("b")] = listOf(FakeRoot("root-b1", "B1*"))
                it.authoritiesUpdated(listOf(authId("b")))
            }
            assertThat(receive()).isRootsList("A1", "A2", "B1*", "C1", "C2")

            // Update authority `b` without changing anything.
            updatePackages { it.authoritiesUpdated(listOf(authId("b"))) }
            assertThat(rootsChannel.tryReceive().getOrNull()).isNull()

            // Remove authority `a`.
            updatePackages {
                fakeRoots.remove(authId("a"))
                it.packageRemoved("org.example.a")
            }
            assertThat(receive()).isRootsList("B1*", "C1", "C2")

            // Update roots of authority `c` via roots URI.
            fakeRoots[authId("c")] = listOf(FakeRoot("root-c1", "C1*"))
            val rootsUri = DocumentsContract.buildRootsUri("org.example.c.documents")
            contentObservers[rootsUri]?.onChange(false)
            assertThat(receive()).isRootsList("B1*", "C1*")
        }

    @Test
    fun testResolveRoot() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri("org.example.a.documents", "root-a1")
            val itemId = ItemId(DocumentsDataSource.SOURCE_NAME, uri.toString(), 0)

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            assertThat(item).isInstanceOf(Root::class.java)
            assertThat(item.displayName).isEqualTo("A1")
            assertThat(item.id).isEqualTo(itemId)
        }

    @Test
    fun testResolveFile() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(authority, docId)
            val itemId = ItemId(DocumentsDataSource.SOURCE_NAME, uri.toString(), 0)

            fakeDocuments[uri] = listOf(FakeDocument(docId, "Document 1"))

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            assertThat(item).isInstanceOf(File::class.java)
            assertThat(item.displayName).isEqualTo("Document 1")
            assertThat(item.id).isEqualTo(itemId)
            assertThat((item as File).mimeType).isEqualTo("text/plain")
        }

    @Test
    fun testResolveDirectory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val docId = "dir1"
            val uri = DocumentsContract.buildDocumentUri(authority, docId)
            val itemId = ItemId(DocumentsDataSource.SOURCE_NAME, uri.toString(), 0)

            fakeDocuments[uri] =
                listOf(
                    FakeDocument(
                        docId,
                        "Directory 1",
                        mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                    )
                )

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            assertThat(item).isInstanceOf(Directory::class.java)
            assertThat(item.displayName).isEqualTo("Directory 1")
            assertThat(item.id).isEqualTo(itemId)
        }

    @Test
    fun testResolveItem_wrongSource() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val itemId = ItemId("other.source", "some-id", 0)

            val response =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Error<Item>>()
                    .first()

            assertThat(response.error).isInstanceOf(IllegalArgumentException::class.java)
            assertThat(response.error.message).contains("not a DocumentsProvider item")
        }

    @Test
    fun testResolveItem_notFound() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri("org.example.a.documents", "non-existent")
            val itemId = ItemId(DocumentsDataSource.SOURCE_NAME, uri.toString(), 0)

            val response =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Error<Item>>()
                    .first()

            assertThat(response.error).isInstanceOf(FileNotFoundException::class.java)
        }
}

private fun IterableSubject.isRootsList(vararg expectedRoots: String) {
    comparingElementsUsing(
            from<Root, String>({ actual, expected -> actual.displayName == expected }, "equals")
        )
        .containsExactlyElementsIn(expectedRoots)
}
