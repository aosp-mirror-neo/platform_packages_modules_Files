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
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import androidx.paging.PagingSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.services.local.PackedItem
import com.android.filesapp.services.local.PackedItemType
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Correspondence.from
import com.google.common.truth.IterableSubject
import com.google.common.truth.Truth.assertThat
import java.io.FileNotFoundException
import java.io.FileOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
class DocumentsAuthorityTest {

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

    fun sourceName(suffix: String) = DocumentsAuthority.createSourceName(authId(suffix))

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
                    DocumentsContract.Root.COLUMN_FLAGS,
                    DocumentsContract.Root.COLUMN_ICON,
                ),
            )
        for (root in roots) {
            cursor.addRow(arrayOf<Any>(root.id, "doc_${root.id}", root.title, 123L, 1000L, 0, 0))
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
                    DocumentsContract.Document.COLUMN_FLAGS,
                ),
            )
        for (doc in docs) {
            cursor.addRow(
                arrayOf(doc.id, doc.displayName, doc.size, doc.lastModified, doc.mimeType, 0)
            )
        }
        return cursor
    }

    private fun TestScope.createDataSource(): DocumentsAuthority {
        return DocumentsAuthority(
            mockContext,
            userHandle,
            sourceName("a"),
            authId("a"),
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

            assertThat(roots).isRootsList("A1", "A2")
            val root = roots.find { it.displayName == "A1" }!!
            assertThat(root.displayName).isEqualTo("A1")
            assertThat(root.id)
                .isEqualTo(
                    ItemId(
                        sourceName("a"),
                        DocumentsContract.buildRootUri("org.example.a.documents", "root-a1")
                            .toString(),
                        0,
                    )
                )
            assertThat(root.availableBytes).isEqualTo(123L)
            assertThat(root.totalBytes).isEqualTo(1000L)
        }

    @Test
    fun testResolveRoot() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri("org.example.a.documents", "root-a1")
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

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
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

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

            val uriResolvable = requireNotNull(item.capabilities.uriResolvable)
            assertThat(uriResolvable.resolve(false)).isEqualTo(uri)
        }

    @Test
    fun testOpenFile() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(authority, docId)
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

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
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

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

            val uriResolvable = requireNotNull(item.capabilities.uriResolvable)
            assertThat(uriResolvable.resolve(false)).isEqualTo(uri)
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
            assertThat(response.error.message).contains("source mismatch")
        }

    @Test
    fun testResolveItem_notFound() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri("org.example.a.documents", "non-existent")
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

            val response =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Error<Item>>()
                    .first()

            assertThat(response.error).isInstanceOf(FileNotFoundException::class.java)
        }

    private fun <T> verifyFlag(flagValue: Int, factory: (Int) -> T, accessor: (T) -> Boolean) {
        val flagsWith = factory(flagValue)
        assertThat(accessor(flagsWith)).isTrue()

        val flagsWithout = factory(0)
        assertThat(accessor(flagsWithout)).isFalse()
    }

    @Test
    fun testDocumentFlags() {
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_WRITE, ::DocumentFlags) {
            it.supportsWrite
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_DELETE, ::DocumentFlags) {
            it.supportsDelete
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_THUMBNAIL, ::DocumentFlags) {
            it.supportsThumbnail
        }
        verifyFlag(DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE, ::DocumentFlags) {
            it.dirSupportsCreate
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_RENAME, ::DocumentFlags) {
            it.supportsRename
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_COPY, ::DocumentFlags) {
            it.supportsCopy
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_MOVE, ::DocumentFlags) {
            it.supportsMove
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_REMOVE, ::DocumentFlags) {
            it.supportsRemove
        }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_SETTINGS, ::DocumentFlags) {
            it.supportsSettings
        }
        verifyFlag(DocumentsContract.Document.FLAG_PARTIAL, ::DocumentFlags) { it.isPartial }
        verifyFlag(DocumentsContract.Document.FLAG_SUPPORTS_METADATA, ::DocumentFlags) {
            it.hasMetadata
        }
    }

    @Test
    fun testRootFlags() {
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_CREATE, ::RootFlags) { it.supportsCreate }
        verifyFlag(DocumentsContract.Root.FLAG_LOCAL_ONLY, ::RootFlags) { it.isLocalOnly }
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_RECENTS, ::RootFlags) { it.supportsRecents }
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_SEARCH, ::RootFlags) { it.supportsSearch }
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_IS_CHILD, ::RootFlags) {
            it.supportsIsChild
        }
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_EJECT, ::RootFlags) { it.supportsEject }
        verifyFlag(DocumentsContract.Root.FLAG_EMPTY, ::RootFlags) { it.isEmpty }
        verifyFlag(DocumentsContract.Root.FLAG_HAS_SETTINGS, ::RootFlags) { it.hasSettings }
        verifyFlag(DocumentsContract.Root.FLAG_SUPPORTS_QUERY_TRASH, ::RootFlags) {
            it.supportsQueryTrash
        }
        verifyFlag(DocumentsContract.Root.FLAG_LIMITED_FUNCTIONALITY_WHEN_OFFLINE, ::RootFlags) {
            it.isLimitedFunctionalityWhenOffline
        }
        verifyFlag(DocumentsContract.Root.FLAG_ADVANCED, ::RootFlags) { it.isAdvanced }
    }

    @Test
    fun testSourceAttributableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri("org.example.a.documents", "root-a1")
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

            val mockConstantState = mock<Drawable.ConstantState>()
            val mockDrawable = mock<Drawable>()
            whenever(mockDrawable.constantState).thenReturn(mockConstantState)
            whenever(mockPackageManager.getApplicationIcon(eq("org.example.a")))
                .thenReturn(mockDrawable)

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            val sourceAttributable = item.capabilities.sourceAttributable
            assertThat(sourceAttributable).isNotNull()

            val result = requireNotNull(sourceAttributable).getIcon()
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrNull()).isEqualTo(mockConstantState)
        }

    @Test
    fun testUriResolvableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val docId = "doc2"
            val uri = DocumentsContract.buildDocumentUri(authority, docId)
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

            fakeDocuments[uri] = listOf(FakeDocument(docId, "Document 2"))

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<Item>>()
                    .first()
                    .data

            val uriResolvable = item.capabilities.uriResolvable
            assertThat(uriResolvable).isNotNull()

            val result = requireNotNull(uriResolvable).resolve(false)
            assertThat(result).isEqualTo(uri)
        }

    @Test
    fun testChildren_directory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"

            fakeDocuments[DocumentsContract.buildChildDocumentsUri(authority, parentId)] =
                listOf(
                    FakeDocument("file1", "File 1"),
                    FakeDocument("dir2", "Directory 2", mimeType = MimeType.Dir.value),
                )

            val response =
                dataSource
                    .children(
                        ItemId(
                            sourceName("a"),
                            DocumentsContract.buildDocumentUri(authority, parentId).toString(),
                            0,
                        )
                    )
                    .filterIsInstance<LoadingResponse.Success<List<PackedItem>>>()
                    .first()

            with(response.data) {
                assertThat(this).hasSize(2)
                assertThat(this[0].displayName).isEqualTo("File 1")
                assertThat(this[0].mimeType).isEqualTo("text/plain")
                assertThat(this[1].displayName).isEqualTo("Directory 2")
                assertThat(this[1].mimeType).isEqualTo(MimeType.Dir.value)
            }
        }

    @Test
    fun testChildren_root() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"

            fakeDocuments[DocumentsContract.buildChildDocumentsUri(authority, "doc_root-a1")] =
                listOf(FakeDocument("file1", "File 1"))

            val response =
                dataSource
                    .children(
                        ItemId(
                            sourceName("a"),
                            DocumentsContract.buildRootUri(authority, "root-a1").toString(),
                            0,
                        )
                    )
                    .filterIsInstance<LoadingResponse.Success<List<PackedItem>>>()
                    .first()

            with(response.data) {
                assertThat(this).hasSize(1)
                assertThat(this[0].displayName).isEqualTo("File 1")
            }
        }

    @Test
    fun testChildren_error() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"

            val response =
                dataSource
                    .children(
                        ItemId(
                            sourceName("a"),
                            DocumentsContract.buildDocumentUri(authority, parentId).toString(),
                            0,
                        )
                    )
                    .filterIsInstance<LoadingResponse.Error<List<PackedItem>>>()
                    .first()

            assertThat(response.error).isInstanceOf(java.io.IOException::class.java)
        }

    @Test
    fun testChildren_invalidation() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val parentId = "dir1"
            val childrenUri = DocumentsContract.buildChildDocumentsUri(authority, parentId)

            fakeDocuments[childrenUri] = listOf(FakeDocument("file1", "File 1"))

            val results = mutableListOf<LoadingResponse<List<PackedItem>>>()
            backgroundScope.launch {
                dataSource
                    .children(
                        ItemId(
                            sourceName("a"),
                            DocumentsContract.buildDocumentUri(authority, parentId).toString(),
                            0,
                        )
                    )
                    .collect { results.add(it) }
            }

            assertThat(results).isNotEmpty()
            assertThat(results.last()).isInstanceOf(LoadingResponse.Success::class.java)
            with((results.last() as LoadingResponse.Success).data) {
                assertThat(this).hasSize(1)
                assertThat(this[0].displayName).isEqualTo("File 1")
            }

            // Trigger change
            fakeDocuments[childrenUri] =
                listOf(FakeDocument("file1", "File 1"), FakeDocument("file2", "File 2"))
            contentObservers[childrenUri]?.onChange(false)

            assertThat(results.last()).isInstanceOf(LoadingResponse.Success::class.java)
            with((results.last() as LoadingResponse.Success).data) {
                assertThat(this).hasSize(2)
                assertThat(this[1].displayName).isEqualTo("File 2")
            }
        }

    @Test
    fun testHydrate_file() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val uri = DocumentsContract.buildDocumentUri(authority, "doc1")
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.File,
                        itemId = itemId,
                        displayName = "Document 1",
                        size = 500L,
                        lastModifiedMs = 987654321L,
                        mimeType = "text/plain",
                    ),
                    ItemCapabilities.NONE,
                )

            assertThat(item).isInstanceOf(File::class.java)

            with(item as File) {
                assertThat(id).isEqualTo(itemId)
                assertThat(displayName).isEqualTo("Document 1")
                assertThat(size).isEqualTo(500L)
                assertThat(lastModifiedMs).isEqualTo(987654321L)
                assertThat(mimeType).isEqualTo(MimeType.File.Type("text", "plain"))
                with(capabilities) {
                    assertThat(uriResolvable).isNotNull()
                    assertThat(sourceAttributable).isNotNull()
                    assertThat(openable).isNotNull()
                    assertThat(uriResolvable!!.resolve(false)).isEqualTo(uri)
                }
            }
        }

    @Test
    fun testHydrate_directory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"
            val uri = DocumentsContract.buildDocumentUri(authority, "dir1")
            val itemId = ItemId(sourceName("a"), uri.toString(), 0)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Directory,
                        itemId = itemId,
                        displayName = "Directory 1",
                        size = null,
                        lastModifiedMs = 123456789L,
                        mimeType = MimeType.Dir.value,
                    ),
                    ItemCapabilities.NONE,
                )

            assertThat(item).isInstanceOf(Directory::class.java)
            with(item as Directory) {
                assertThat(id).isEqualTo(itemId)
                assertThat(displayName).isEqualTo("Directory 1")
                assertThat(lastModifiedMs).isEqualTo(123456789L)
                with(capabilities) {
                    assertThat(uriResolvable).isNotNull()
                    assertThat(sourceAttributable).isNotNull()
                    assertThat(openable).isNull()
                    assertThat(uriResolvable!!.resolve(false)).isEqualTo(uri)
                }
            }
        }

    // TODO(b/535759198): support hydrate on roots
    @Test
    fun testHydrate_root_throws() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val authority = "org.example.a.documents"

            var exception: Throwable? = null
            try {
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Root,
                        itemId =
                            ItemId(
                                sourceName("a"),
                                DocumentsContract.buildRootUri(authority, "root-a1").toString(),
                                0,
                            ),
                        displayName = "Root 1",
                        size = null,
                        lastModifiedMs = null,
                        mimeType = null,
                    ),
                    ItemCapabilities.NONE,
                )
            } catch (e: Throwable) {
                exception = e
            }

            assertThat(exception).isInstanceOf(IllegalStateException::class.java)
            assertThat(exception?.message).contains("hydrate should not be called on roots")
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
