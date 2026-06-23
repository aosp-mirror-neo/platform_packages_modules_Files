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
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import androidx.paging.PagingSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Correspondence.from
import com.google.common.truth.IterableSubject
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.FileNotFoundException
import java.io.FileOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
        val children: List<FakeDocument> = emptyList(),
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

            // Update authority `b` to trigger a reload, but remove it from fakeRoots
            // so that the query fails (returns null cursor) and emits LoadingResponse.Error.
            updatePackages {
                fakeRoots.remove(authId("b"))
                it.authoritiesUpdated(listOf(authId("b")))
            }

            // Roots from `b` should be hidden/removed due to the error.
            assertThat(receive()).isRootsList("C1*")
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
            assertThat((item as File).mimeType).isEqualTo(MimeType.File.Type("text", "plain"))
        }

    @Test
    fun testOpenFile() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(authority, docId)
            val itemId = ItemId(DocumentsDataSource.SOURCE_NAME, uri.toString(), 0)

            fakeDocuments[uri] = listOf(FakeDocument(docId, "Document 1"))

            // Create an in-memory file.
            val fd = Os.memfd_create("test_open", 0)
            val pfd =
                FileOutputStream(fd).use { fos ->
                    val bytes = "hello world".encodeToByteArray()
                    fos.write(bytes)
                    Os.lseek(fd, 0L, OsConstants.SEEK_SET)
                    ParcelFileDescriptor.dup(fd)
                }

            whenever(mockContentResolver.openFileDescriptor(eq(uri), eq("r"))).thenReturn(pfd)

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File
            val openable = fileItem.capabilities.openable
            assertThat(openable).isNotNull()

            val result = openable!!.open()
            assertThat(result.isSuccess).isTrue()

            val returnedPfd = result.getOrThrow()
            assertThat(returnedPfd).isNotNull()

            // Verify we can read from the fd.
            val content =
                ParcelFileDescriptor.AutoCloseInputStream(returnedPfd).use { fis ->
                    fis.readBytes().toString(Charsets.UTF_8)
                }
            assertThat(content).isEqualTo("hello world")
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
                listOf(FakeDocument(docId, "Directory 1", mimeType = MimeType.Dir.value))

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
            val itemId = ItemId(DataSourceName("other.source"), "some-id", 0)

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

    @Test
    fun testQueryable_itemCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val rootId = "root-a1"
            val rootUri = DocumentsContract.buildRootUri(authority, rootId)
            val rootItemId = ItemId(DocumentsDataSource.SOURCE_NAME, rootUri.toString(), 0)
            val childrenUri = DocumentsContract.buildChildDocumentsUri(authority, "doc_$rootId")
            val dir2ChildrenUri = DocumentsContract.buildChildDocumentsUri(authority, "dir2")

            fakeDocuments[childrenUri] =
                listOf(
                    FakeDocument("file1", "File 1"),
                    FakeDocument("dir2", "Directory 2", mimeType = MimeType.Dir.value),
                )

            fakeDocuments[dir2ChildrenUri] = listOf(FakeDocument("file3", "File 3"))

            val root =
                dataSource
                    .resolveItem(rootItemId)
                    .filterIsInstance<LoadingResponse.Success<Root>>()
                    .map { it.data }
                    .first()

            val result =
                root.capabilities.queryable!!.children(
                    backgroundScope,
                    SortState(Column.NAME, SortDirection.ASCENDING),
                )
            val pagingSource = result.pagingSourceFactory()
            val loadResult = pagingSource.loadRefresh().asPage()
            val items = loadResult.data

            assertThat(items).hasSize(2)
            assertThat(items[0].displayName).isEqualTo("File 1")
            assertThat(items[1].displayName).isEqualTo("Directory 2")

            val dir2 = items[1] as Directory
            val dir2Result =
                dir2.capabilities.queryable!!.children(
                    backgroundScope,
                    SortState(Column.NAME, SortDirection.ASCENDING),
                )
            val dir2PagingSource = dir2Result.pagingSourceFactory()
            val dir2LoadResult = dir2PagingSource.loadRefresh().asPage()
            val dir2Items = dir2LoadResult.data

            assertThat(dir2Items).hasSize(1)
            assertThat(dir2Items[0].displayName).isEqualTo("File 3")
        }

    @Test
    fun testQueryable_loadNextPage() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"
            val childrenUri = DocumentsContract.buildChildDocumentsUri(authority, parentId)

            val fakeDocs = (1..15).map { FakeDocument("file$it", "File $it") }
            fakeDocuments[childrenUri] = fakeDocs

            val queryable = dataSource.DocumentsQueryable(authority, parentId)
            val result =
                queryable.children(backgroundScope, SortState(Column.NAME, SortDirection.ASCENDING))
            val pagingSource = result.pagingSourceFactory()

            val loadResult = pagingSource.loadRefresh().asPage()

            val nextResult = pagingSource.loadAppend(loadResult.nextKey!!).asPage()

            val items = loadResult.data + nextResult.data

            assertThat(items).hasSize(15)
            assertThat(items[10].displayName).isEqualTo("File 11")
        }

    @Test
    fun testQueryable_invalidation() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"
            val childrenUri = DocumentsContract.buildChildDocumentsUri(authority, parentId)

            fakeDocuments[childrenUri] = listOf(FakeDocument("file1", "File 1"))

            val queryable = dataSource.DocumentsQueryable(authority, parentId)
            val result =
                queryable.children(backgroundScope, SortState(Column.NAME, SortDirection.ASCENDING))
            val pagingSource = result.pagingSourceFactory()

            var invalidated = false
            pagingSource.registerInvalidatedCallback { invalidated = true }

            // Trigger change
            fakeDocuments[childrenUri] =
                listOf(FakeDocument("file1", "File 1"), FakeDocument("file2", "File 2"))
            contentObservers[childrenUri]?.onChange(false)

            assertThat(invalidated).isTrue()
        }

    @Test
    fun testQueryable_error() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"

            // Query results are driven by fakeDocuments map. If a URI is missing,
            // the mock returns null, which observeQuery translates to an IOException.

            val queryable = dataSource.DocumentsQueryable(authority, parentId)
            val result =
                queryable.children(backgroundScope, SortState(Column.NAME, SortDirection.ASCENDING))
            val pagingSource = result.pagingSourceFactory()

            var exception: Throwable? = null
            try {
                val loadResult = pagingSource.loadRefresh()
                if (loadResult is PagingSource.LoadResult.Error<*, *>) {
                    exception = loadResult.throwable
                }
            } catch (e: Exception) {
                exception = e
            }

            assertThat(exception).isInstanceOf(java.io.IOException::class.java)
            assertThat(exception?.message).contains("query: null cursor")
        }
}

private fun IterableSubject.isRootsList(vararg expectedRoots: String) {
    comparingElementsUsing(
            from<Root, String>({ actual, expected -> actual.displayName == expected }, "equals")
        )
        .containsExactlyElementsIn(expectedRoots)
}

private suspend fun <K : Any, V : Any> PagingSource<K, V>.loadRefresh():
    PagingSource.LoadResult<K, V> {
    return load(
        PagingSource.LoadParams.Refresh(key = null, loadSize = 10, placeholdersEnabled = false)
    )
}

private fun <K : Any, V : Any> PagingSource.LoadResult<K, V>.asPage():
    PagingSource.LoadResult.Page<K, V> {
    check(this is PagingSource.LoadResult.Page)
    return this
}

private suspend fun <K : Any, V : Any> PagingSource<K, V>.loadAppend(
    key: K
): PagingSource.LoadResult<K, V> {
    return load(
        PagingSource.LoadParams.Append(key = key, loadSize = 10, placeholdersEnabled = false)
    )
}
