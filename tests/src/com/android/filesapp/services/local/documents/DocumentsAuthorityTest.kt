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
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.services.local.CacheDatabase
import com.android.filesapp.services.local.DbTestUtils
import com.android.filesapp.services.local.PackedItem
import com.android.filesapp.services.local.PackedItemType
import com.android.filesapp.services.local.PagedQueryManager
import com.android.filesapp.services.local.ServiceSessionContext
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.ExifOrientation
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Correspondence.from
import com.google.common.truth.IterableSubject
import com.google.common.truth.Truth.assertThat
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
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
    companion object {
        const val PACKAGE = "org.example.a"
        const val AUTHORITY = "$PACKAGE.documents"
        val AUTHORITY_ID = AuthorityId(PACKAGE, AUTHORITY)
    }

    data class FakeRoot(val id: String, val title: String, val flags: Int = 0)

    data class FakeDocument(
        val id: String,
        val displayName: String,
        val size: Long = 100L,
        val lastModified: Long = 123456789L,
        val mimeType: String = "text/plain",
        val flags: Int = 0,
        val children: List<FakeDocument> = emptyList(),
    )

    private val userHandle = UserHandle.of(0)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val mockContext = mock<Context>()
    private val mockContentResolver = mock<ContentResolver>()
    private val mockPackageManager = mock<PackageManager>()
    private val mockContentProviderClient = mock<ContentProviderClient>()
    private val mockPackageMonitor = mock<PackageMonitor>()

    // Fake package management.
    private lateinit var fakeRoots: MutableMap<AuthorityId, List<FakeRoot>>
    private lateinit var contentObservers: MutableMap<Uri, ContentObserver>
    // Fake document query results.
    private lateinit var fakeDocuments: MutableMap<Uri, List<FakeDocument>>
    // Fake document metadata.
    private lateinit var fakeDocumentMetadata: MutableMap<Uri, Bundle>
    // Fake document paths.
    private lateinit var fakeDocumentPaths: MutableMap<Uri, () -> DocumentsContract.Path?>

    private lateinit var database: CacheDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher)

        // Fake authorities.
        fakeRoots =
            mutableMapOf(
                AUTHORITY_ID to listOf(FakeRoot("root-a1", "A1"), FakeRoot("root-a2", "A2"))
            )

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
        whenever(mockContentResolver.acquireUnstableContentProviderClient(any<String>()))
            .thenAnswer { invocation ->
                val authority = invocation.getArgument<String>(0)
                fakeRoots.keys
                    .find { it.authorityName == authority }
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
                    anyOrNull<Bundle>(),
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
                    argThat {
                        path?.startsWith("/document") == true ||
                            path?.contains("/search") == true ||
                            path?.contains("/recent") == true
                    },
                    anyOrNull(),
                    anyOrNull<Bundle>(),
                    anyOrNull(),
                )
            )
            .thenAnswer { invocation ->
                val uri = invocation.getArgument<Uri>(0)
                fakeDocuments[uri]?.let { testDocumentsCursor(uri, it) }
            }
        contentObservers = mutableMapOf()

        // Fake getMetadata.
        fakeDocumentMetadata = mutableMapOf()
        whenever(
                mockContentResolver.call(
                    any<Uri>(),
                    eq("android:getDocumentMetadata"),
                    anyOrNull(),
                    any(),
                )
            )
            .thenAnswer { invocation ->
                val uri = invocation.getArgument<Uri>(0)
                fakeDocumentMetadata[uri]
            }
        whenever(
                mockContentResolver.call(
                    any<String>(),
                    eq("android:getDocumentMetadata"),
                    anyOrNull(),
                    any(),
                )
            )
            .thenAnswer { invocation ->
                val extras = invocation.getArgument<Bundle>(3)
                val uri = extras.getParcelable("uri", Uri::class.java)!!
                fakeDocumentMetadata[uri]
            }

        // Fake findDocumentPath.
        fakeDocumentPaths = mutableMapOf()
        whenever(
                mockContentResolver.call(
                    any<Uri>(),
                    argThat { this == "android:findDocumentPath" || this == "findDocumentPath" },
                    anyOrNull(),
                    anyOrNull(),
                )
            )
            .thenAnswer { invocation ->
                val uri = invocation.getArgument<Uri>(0)
                val answer = fakeDocumentPaths[uri] ?: return@thenAnswer null
                answer().let { Bundle().apply { putParcelable("result", it) } }
            }
        whenever(
                mockContentResolver.call(
                    any<String>(),
                    argThat { this == "android:findDocumentPath" || this == "findDocumentPath" },
                    anyOrNull(),
                    anyOrNull(),
                )
            )
            .thenAnswer { invocation ->
                val extras = invocation.getArgument<Bundle>(3)
                val uri = extras.getParcelable("uri", Uri::class.java)!!
                val answer = fakeDocumentPaths[uri] ?: return@thenAnswer null
                answer().let { Bundle().apply { putParcelable("result", it) } }
            }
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
            cursor.addRow(
                arrayOf<Any>(root.id, "doc_${root.id}", root.title, 123L, 1000L, root.flags, 0)
            )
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
                arrayOf<Any?>(
                    doc.id,
                    doc.displayName,
                    doc.size,
                    doc.lastModified,
                    doc.mimeType,
                    doc.flags,
                )
            )
        }
        return cursor
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.createDataSource(
        authorityId: AuthorityId = AUTHORITY_ID,
        userHandle: UserHandle = this@DocumentsAuthorityTest.userHandle,
        serviceSessionContext: ServiceSessionContext =
            ServiceSessionContext(this@DocumentsAuthorityTest.userHandle),
    ): DocumentsAuthority {
        return DocumentsAuthority(
            mockContext,
            userHandle,
            DataSourceName("com.android.filesapp.documentsprovider:${authorityId.authorityName}"),
            authorityId,
            backgroundScope,
            testDispatcher,
            PagedQueryManager(backgroundScope, database.cacheDatabaseDao()),
            serviceSessionContext,
        )
    }

    private fun createTestItemId(authority: String, internalId: Uri, userId: Int = 0) =
        ItemId(
            source = DataSourceName("com.android.filesapp.documentsprovider:$authority"),
            internalId = internalId.toString(),
            userId = userId,
        )

    @Test
    fun testRootAttributes() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()

            val rootsChannel = dataSource.observeRoots()
            val roots = rootsChannel.first { it.isNotEmpty() }

            assertThat(roots).isRootsList("A1", "A2")
            val root = roots.find { it.displayName == "A1" }!!
            assertThat(root.displayName).isEqualTo("A1")
            assertThat(root.itemId)
                .isEqualTo(
                    createTestItemId(
                        authority = AUTHORITY,
                        internalId = DocumentsContract.buildRootUri(AUTHORITY, "root-a1"),
                    )
                )
            assertThat(root.availableBytes).isEqualTo(123L)
            assertThat(root.totalBytes).isEqualTo(1000L)
        }

    @Test
    fun testResolveRoot() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val itemId =
                createTestItemId(
                    authority = AUTHORITY,
                    internalId = DocumentsContract.buildRootUri(AUTHORITY, "root-a1"),
                )

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                    .first()
                    .data

            assertThat(item)
                .isEqualTo(
                    PackedItem(
                        type = PackedItemType.Root,
                        itemId = itemId,
                        displayName = "A1",
                        size = null,
                        lastModifiedMs = null,
                        mimeType = null,
                        availableBytes = 123L,
                        totalBytes = 1000L,
                        itemCapabilities = Capability.PATH_QUERYABLE.mask,
                    )
                )
        }

    @Test
    fun testResolveFile() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)
            fakeDocuments[uri] =
                listOf(FakeDocument(docId, "Document 1", size = 250L, lastModified = 98765L))

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                    .first()
                    .data

            assertThat(item.displayName).isEqualTo("Document 1")
            assertThat(item.itemId).isEqualTo(itemId)
            assertThat(item.mimeType).isEqualTo("text/plain")
            assertThat(item.size).isEqualTo(250L)
            assertThat(item.lastModifiedMs).isEqualTo(98765L)
            assertThat(item.type).isEqualTo(PackedItemType.File)
        }

    @Test
    fun testResolveDirectory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "dir1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)
            fakeDocuments[uri] =
                listOf(FakeDocument(docId, "Directory 1", mimeType = MimeType.Dir.value))

            val item =
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                    .first()
                    .data

            assertThat(item.displayName).isEqualTo("Directory 1")
            assertThat(item.itemId).isEqualTo(itemId)
        }

    @Test
    fun testResolveItem_wrongSource() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val itemId =
                createTestItemId(
                    authority = "org.example.non-existent.documents",
                    internalId =
                        DocumentsContract.buildDocumentUri(
                            "org.example.non-existent.documents",
                            "some-id",
                        ),
                )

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
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, "non-existent")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = docUri)
            fakeDocuments[docUri] = emptyList()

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
    fun testChildren_directory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val parentId = "dir1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, parentId)
            val childrenUri = DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentId)
            val itemId = createTestItemId(authority = AUTHORITY, internalId = docUri)

            fakeDocuments[childrenUri] =
                listOf(
                    FakeDocument("file1", "File 1"),
                    FakeDocument("dir2", "Directory 2", mimeType = MimeType.Dir.value),
                )

            val response =
                dataSource
                    .children(itemId)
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
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val childrenUri = DocumentsContract.buildChildDocumentsUri(AUTHORITY, "doc_root-a1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = rootUri)
            fakeDocuments[childrenUri] = listOf(FakeDocument("file1", "File 1"))

            val response =
                dataSource
                    .children(itemId)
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
            val parentId = "dir1"
            val itemId =
                createTestItemId(
                    authority = AUTHORITY,
                    internalId = DocumentsContract.buildDocumentUri(AUTHORITY, parentId),
                )

            val response =
                dataSource
                    .children(itemId)
                    .filterIsInstance<LoadingResponse.Error<List<PackedItem>>>()
                    .first()

            assertThat(response.error).isInstanceOf(java.io.IOException::class.java)
        }

    @Test
    fun testChildren_invalidation() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val parentId = "dir1"
            val docId = DocumentsContract.buildDocumentUri(AUTHORITY, parentId)
            val childrenUri = DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentId)
            val itemId = createTestItemId(authority = AUTHORITY, internalId = docId)

            fakeDocuments[childrenUri] = listOf(FakeDocument("file1", "File 1"))

            val results = mutableListOf<LoadingResponse<List<PackedItem>>>()
            backgroundScope.launch { dataSource.children(itemId).collect { results.add(it) } }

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
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "doc1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.File,
                        itemId = itemId,
                        displayName = "Document 1",
                        size = 500L,
                        lastModifiedMs = 987654321L,
                        mimeType = "text/plain",
                        totalBytes = null,
                        availableBytes = null,
                    )
                )

            assertThat(item).isInstanceOf(File::class.java)
            with(item as File) {
                assertThat(id).isEqualTo(itemId)
                assertThat(displayName).isEqualTo("Document 1")
                assertThat(size).isEqualTo(500L)
                assertThat(lastModifiedMs).isEqualTo(987654321L)
                assertThat(mimeType).isEqualTo(MimeType.File.Type("text", "plain"))
                checkSourceAttributable(item = this)
                checkUriResolvable(item = this, expectedUri = uri)
                checkOpenable(item = this)
                assertThat(capabilities.pathQueryable).isNull()
            }
        }

    @Test
    fun testHydrate_file_withPathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "doc1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.File,
                        itemId = itemId,
                        displayName = "Document 1",
                        size = 500L,
                        lastModifiedMs = 987654321L,
                        mimeType = "text/plain",
                        totalBytes = null,
                        availableBytes = null,
                        itemCapabilities = Capability.PATH_QUERYABLE.mask,
                    )
                )

            assertThat(item).isInstanceOf(File::class.java)
            with(item as File) { assertThat(capabilities.pathQueryable).isNotNull() }
        }

    @Test
    fun testHydrate_directory() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "dir1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Directory,
                        itemId = itemId,
                        displayName = "Directory 1",
                        size = null,
                        lastModifiedMs = 123456789L,
                        mimeType = MimeType.Dir.value,
                        totalBytes = null,
                        availableBytes = null,
                    )
                )

            assertThat(item).isInstanceOf(Directory::class.java)
            with(item as Directory) {
                assertThat(id).isEqualTo(itemId)
                assertThat(displayName).isEqualTo("Directory 1")
                assertThat(lastModifiedMs).isEqualTo(123456789L)
                checkSourceAttributable(item = this)
                checkUriResolvable(item = this, expectedUri = uri)
                assertThat(capabilities.openable).isNull()
                assertThat(capabilities.searchable).isNull()
                assertThat(capabilities.pathQueryable).isNull()
            }
        }

    @Test
    fun testHydrate_directory_withSearchable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "dir1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Directory,
                        itemId = itemId,
                        displayName = "Directory 1",
                        size = null,
                        lastModifiedMs = 123456789L,
                        mimeType = MimeType.Dir.value,
                        totalBytes = null,
                        availableBytes = null,
                        itemCapabilities = Capability.SEARCHABLE.mask,
                    )
                )

            assertThat(item).isInstanceOf(Directory::class.java)
            with(item as Directory) { assertThat(capabilities.searchable).isNotNull() }
        }

    @Test
    fun testHydrate_directory_withPathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "dir1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Directory,
                        itemId = itemId,
                        displayName = "Directory 1",
                        size = null,
                        lastModifiedMs = 123456789L,
                        mimeType = MimeType.Dir.value,
                        totalBytes = null,
                        availableBytes = null,
                        itemCapabilities = Capability.PATH_QUERYABLE.mask,
                    )
                )

            assertThat(item).isInstanceOf(Directory::class.java)
            with(item as Directory) { assertThat(capabilities.pathQueryable).isNotNull() }
        }

    @Test
    fun testHydrate_root() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Root,
                        itemId = itemId,
                        displayName = "Root 1",
                        size = null,
                        lastModifiedMs = null,
                        mimeType = null,
                        totalBytes = 1000L,
                        availableBytes = 123L,
                    )
                )

            assertThat(item).isInstanceOf(Root::class.java)
            with(item as Root) {
                assertThat(id).isEqualTo(itemId)
                assertThat(displayName).isEqualTo("Root 1")
                assertThat(lastModifiedMs).isNull()
                assertThat(totalBytes).isEqualTo(1000L)
                assertThat(availableBytes).isEqualTo(123L)
                with(capabilities) {
                    assertThat(uriResolvable).isNull()
                    assertThat(sourceAttributable).isNotNull()
                    assertThat(openable).isNull()
                    assertThat(searchable).isNull()
                    assertThat(pathQueryable).isNull()
                }
            }
        }

    @Test
    fun testHydrate_root_withSearchable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Root,
                        itemId = itemId,
                        displayName = "Root 1",
                        size = null,
                        lastModifiedMs = null,
                        mimeType = null,
                        totalBytes = 1000L,
                        availableBytes = 123L,
                        itemCapabilities = Capability.SEARCHABLE.mask,
                    )
                )

            assertThat(item).isInstanceOf(Root::class.java)
            with(item as Root) { assertThat(capabilities.searchable).isNotNull() }
        }

    @Test
    fun testHydrate_root_withPathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val uri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val itemId = createTestItemId(authority = AUTHORITY, internalId = uri)

            val item =
                dataSource.hydrate(
                    PackedItem(
                        PackedItemType.Root,
                        itemId = itemId,
                        displayName = "Root 1",
                        size = null,
                        lastModifiedMs = null,
                        mimeType = null,
                        totalBytes = 1000L,
                        availableBytes = 123L,
                        itemCapabilities = Capability.PATH_QUERYABLE.mask,
                    )
                )

            assertThat(item).isInstanceOf(Root::class.java)
            with(item as Root) { assertThat(capabilities.pathQueryable).isNotNull() }
        }

    @Test
    fun testSearch_root_success() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val rootItemId = createTestItemId(authority = AUTHORITY, internalId = rootUri)

            val searchUri =
                DocumentsContract.buildSearchDocumentsUri(AUTHORITY, "root-a1", "query_term")
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, "doc1")
            val expectedDocItemId = createTestItemId(authority = AUTHORITY, internalId = docUri)
            fakeDocuments[searchUri] = listOf(FakeDocument("doc1", "Document 1", size = 500L))

            val result =
                dataSource.search(rootItemId, "query_term").first() as LoadingResponse.Success

            with(result.data.single()) {
                assertThat(displayName).isEqualTo("Document 1")
                assertThat(this.itemId).isEqualTo(expectedDocItemId)
                assertThat(size).isEqualTo(500L)
                assertThat(type).isEqualTo(PackedItemType.File)
                assertThat(mimeType).isEqualTo("text/plain")
            }
        }

    @Test
    fun testSearch_subtree_success() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val dirUri = DocumentsContract.buildDocumentUri(AUTHORITY, "dir1")
            val dirItemId = createTestItemId(authority = AUTHORITY, internalId = dirUri)

            val searchUri = DocumentsContract.buildSearchDocumentsUri(dirUri, "query_term")
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, "doc2")
            val expectedDocItemId = createTestItemId(authority = AUTHORITY, internalId = docUri)
            fakeDocuments[searchUri] = listOf(FakeDocument("doc2", "Document 2"))

            val result =
                dataSource.search(dirItemId, "query_term").first() as LoadingResponse.Success

            with(result.data.single()) {
                assertThat(displayName).isEqualTo("Document 2")
                assertThat(this.itemId).isEqualTo(expectedDocItemId)
            }
        }

    private suspend fun checkOpenable(item: Item) {
        val openable = item.capabilities.openable
        assertThat(openable).isNotNull()

        // Create an in-memory file.
        val fd = Os.memfd_create("test_open", 0)
        val pfd =
            FileOutputStream(fd).use { fos ->
                val bytes = "hello world".encodeToByteArray()
                fos.write(bytes)
                Os.lseek(fd, 0L, OsConstants.SEEK_SET)
                ParcelFileDescriptor.dup(fd)
            }
        whenever(mockContentResolver.openFileDescriptor(eq(item.id.internalId.toUri()), eq("r")))
            .thenReturn(pfd)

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

    private suspend fun checkSourceAttributable(item: Item) {
        val sourceAttributable = item.capabilities.sourceAttributable
        assertThat(sourceAttributable).isNotNull()

        val mockConstantState = mock<Drawable.ConstantState>()
        val mockDrawable = mock<Drawable>()
        whenever(mockDrawable.constantState).thenReturn(mockConstantState)
        whenever(mockPackageManager.getApplicationIcon(eq(PACKAGE))).thenReturn(mockDrawable)

        val result = requireNotNull(sourceAttributable).getIcon()
        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo(mockConstantState)
    }

    private fun checkUriResolvable(item: Item, expectedUri: Uri) {
        val uriResolvable = item.capabilities.uriResolvable

        assertThat(uriResolvable).isNotNull()
        assertThat(uriResolvable!!.resolve(false)).isEqualTo(expectedUri)
    }

    @Test
    fun testChildCreatableCapability_document_supportsCreate() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc2"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri)

            fakeDocuments[uri] =
                listOf(
                    FakeDocument(
                        docId,
                        "Document 2",
                        mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                        flags = DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE,
                    )
                )

            val item = resolveAndHydrate(dataSource, itemId)

            val childCreatable = item.capabilities.childCreatable
            assertThat(childCreatable).isNotNull()

            val newDocId = "doc_new"
            val newUri = DocumentsContract.buildDocumentUri(AUTHORITY, newDocId)
            val bundle = Bundle().apply { putParcelable("uri", newUri) }
            whenever(
                    mockContentResolver.call(
                        any<Uri>(),
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            whenever(
                    mockContentResolver.call(
                        any<String>(),
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            whenever(
                    mockContentProviderClient.call(
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            val newItemId = ItemId(DataSourceName("a"), newUri.toString(), 0)

            fakeDocuments[newUri] =
                listOf(FakeDocument(newDocId, "New Folder", mimeType = MimeType.Dir.value))

            val childResultItem = childCreatable!!.create("New Folder", MimeType.Dir)

            assertThat(childResultItem.isSuccess).isTrue()
            assertThat(childResultItem.getOrThrow().id.internalId).isEqualTo(newUri.toString())
        }

    @Test
    fun testChildCreatableCapability_document_noCreate() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc2"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri)

            fakeDocuments[uri] =
                listOf(
                    FakeDocument(
                        docId,
                        "Document 2",
                        mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                        flags = 0,
                    )
                )

            val item = resolveAndHydrate(dataSource, itemId)
            assertThat(item.capabilities.childCreatable).isNull()
        }

    @Test
    fun testChildCreatableCapability_root_supportsCreate() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootId = "root1"
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, rootId)

            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val rootItemId = createTestItemId(AUTHORITY, rootUri)

            fakeRoots[AUTHORITY_ID] =
                listOf(
                    FakeRoot(
                        id = rootId,
                        title = "Root 1",
                        flags = DocumentsContract.Root.FLAG_SUPPORTS_CREATE,
                    )
                )

            val item = resolveAndHydrate(dataSource, rootItemId)

            val childCreatable = item.capabilities.childCreatable
            assertThat(childCreatable).isNotNull()

            val newDocId = "doc_new"
            val newUri = DocumentsContract.buildDocumentUri(AUTHORITY, newDocId)
            val bundle = Bundle().apply { putParcelable("uri", newUri) }
            whenever(
                    mockContentResolver.call(
                        any<Uri>(),
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            whenever(
                    mockContentResolver.call(
                        any<String>(),
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            whenever(
                    mockContentProviderClient.call(
                        argThat { this == "android:createDocument" || this == "createDocument" },
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(bundle)
            val newItemId = ItemId(DataSourceName("a"), newUri.toString(), 0)

            fakeDocuments[newUri] =
                listOf(FakeDocument(newDocId, "New Folder", mimeType = MimeType.Dir.value))

            val childResultItem = childCreatable!!.create("New Folder", MimeType.Dir)

            assertThat(childResultItem.isSuccess).isTrue()
            assertThat(childResultItem.getOrThrow().id.internalId).isEqualTo(newUri.toString())
        }

    @Test
    fun testChildCreatableCapability_root_noCreate() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootId = "root1"
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, rootId)
            val rootItemId = createTestItemId(AUTHORITY, rootUri)
            val docId = "doc1"

            fakeRoots[AUTHORITY_ID] = listOf(FakeRoot(id = rootId, title = "Root 1", flags = 0))

            val item = resolveAndHydrate(dataSource, rootItemId)
            assertThat(item.capabilities.childCreatable).isNull()
        }

    @Test
    fun testResolveRoot_hasPathQueryableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val rootItemId = createTestItemId(AUTHORITY, rootUri)

            val item = resolveAndHydrate(dataSource, rootItemId)
            assertThat(item).isInstanceOf(Root::class.java)
            val pathQueryable = item.capabilities.pathQueryable
            assertThat(pathQueryable).isNotNull()

            val result = pathQueryable!!.path()
            assertThat(result.isSuccess).isTrue()
            with(result.getOrThrow()) {
                assertThat(root.id).isEqualTo(rootItemId)
                assertThat(dirs).isEmpty()
                assertThat(self.id).isEqualTo(rootItemId)
            }
        }

    @Test
    fun testResolveFile_directChildOfRoot_pathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val rootItemId = createTestItemId(AUTHORITY, rootUri)

            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Document 1"))
            fakeDocumentPaths[docUri] = {
                DocumentsContract.Path("root-a1", listOf("doc_root-a1", docId))
            }

            val item = resolveAndHydrate(dataSource, docItemId)
            assertThat(item).isInstanceOf(File::class.java)
            val pathQueryable = item.capabilities.pathQueryable
            assertThat(pathQueryable).isNotNull()

            val result = pathQueryable!!.path()
            assertThat(result.isSuccess).isTrue()
            with(result.getOrThrow()) {
                assertThat(root.id).isEqualTo(rootItemId)
                assertThat(dirs).isEmpty()
                assertThat(self.id).isEqualTo(docItemId)
            }
        }

    @Test
    fun testResolveNestedFile_pathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val dir1Id = "dir1"
            val dir2Id = "dir2"
            val docId = "nested_file"
            val dir1Uri = DocumentsContract.buildDocumentUri(AUTHORITY, dir1Id)
            val dir2Uri = DocumentsContract.buildDocumentUri(AUTHORITY, dir2Id)
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val dir1ItemId = createTestItemId(AUTHORITY, dir1Uri)
            val dir2ItemId = createTestItemId(AUTHORITY, dir2Uri)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            val rootUri = DocumentsContract.buildRootUri(AUTHORITY, "root-a1")
            val rootItemId = createTestItemId(AUTHORITY, rootUri)

            fakeDocuments[dir1Uri] =
                listOf(FakeDocument(dir1Id, "Dir 1", mimeType = MimeType.Dir.value))
            fakeDocuments[dir2Uri] =
                listOf(FakeDocument(dir2Id, "Dir 2", mimeType = MimeType.Dir.value))
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Nested File"))
            fakeDocumentPaths[docUri] = {
                DocumentsContract.Path("root-a1", listOf("doc_root-a1", dir1Id, dir2Id, docId))
            }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = item.capabilities.pathQueryable
            assertThat(pathQueryable).isNotNull()

            val result = pathQueryable!!.path()
            assertThat(result.isSuccess).isTrue()
            with(result.getOrThrow()) {
                assertThat(root.id).isEqualTo(rootItemId)
                assertThat(dirs.map { it.id }).containsExactly(dir1ItemId, dir2ItemId).inOrder()
                assertThat(self.id).isEqualTo(docItemId)
            }
        }

    @Test
    fun testPathQueryable_noPath_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Document 1"))
            fakeDocumentPaths[docUri] = { null }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        }

    @Test
    fun testPathQueryable_exception_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Document 1"))
            fakeDocumentPaths[docUri] = { throw Exception("simulated error") }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        }

    @Test
    fun testPathQueryable_error_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Document 1"))
            fakeDocumentPaths[docUri] = { throw UnsupportedOperationException("Not supported") }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull())
                .isInstanceOf(UnsupportedOperationException::class.java)
        }

    @Test
    fun testPathQueryable_rootNotFound_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "doc1"
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Document 1"))
            fakeDocumentPaths[docUri] = {
                DocumentsContract.Path("unknown-root", listOf("unknown-root-doc", docId))
            }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(FileNotFoundException::class.java)
        }

    @Test
    fun testPathQueryable_intermediateNotDirectory_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val file1Id = "file1"
            val docId = "doc2"
            val file1Uri = DocumentsContract.buildDocumentUri(AUTHORITY, file1Id)
            val docUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val docItemId = createTestItemId(AUTHORITY, docUri)

            fakeDocuments[file1Uri] =
                listOf(FakeDocument(file1Id, "File 1", mimeType = "text/plain"))
            fakeDocuments[docUri] = listOf(FakeDocument(docId, "Doc 2"))
            fakeDocumentPaths[docUri] = {
                DocumentsContract.Path("root-a1", listOf("doc_root-a1", file1Id, docId))
            }

            val item = resolveAndHydrate(dataSource, docItemId)
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        }

    private suspend fun resolveAndHydrate(dataSource: DocumentsAuthority, itemId: ItemId): Item {
        return dataSource.resolveAndHydrate(itemId).getOrThrow()
    }

    @Test
    fun testResolveImage_hasExifCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "image1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri)
            fakeDocuments[uri] =
                listOf(
                    FakeDocument(
                        docId,
                        "Image 1",
                        mimeType = "image/jpeg",
                        flags = DocumentsContract.Document.FLAG_SUPPORTS_METADATA,
                    )
                )
            fakeDocumentMetadata[uri] =
                Bundle().apply {
                    putBundle(
                        DocumentsContract.METADATA_EXIF,
                        Bundle().apply {
                            putString(ExifInterface.TAG_MAKE, "TestMake")
                            putString(ExifInterface.TAG_MODEL, "TestModel")
                            putString(ExifInterface.TAG_GPS_LATITUDE, "10/1,20/1,30/1")
                            putString(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
                            putString(ExifInterface.TAG_GPS_LONGITUDE, "40/1,50/1,60/1")
                            putString(ExifInterface.TAG_GPS_LONGITUDE_REF, "E")
                            putInt(ExifInterface.TAG_IMAGE_WIDTH, 100)
                            putInt(ExifInterface.TAG_IMAGE_LENGTH, 200)
                            putString(ExifInterface.TAG_DATETIME, "2026:07:13 17:08:10")
                            putInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_ROTATE_90,
                            )
                        },
                    )
                }

            val item = resolveAndHydrate(dataSource, itemId)

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File
            val exifRetrievable = fileItem.capabilities.exifMetadataRetrievable
            assertThat(exifRetrievable).isNotNull()

            val exifResult = exifRetrievable!!.getExif()
            assertThat(exifResult.exceptionOrNull()).isNull()
            val exifData = exifResult.getOrThrow()

            with(exifData) {
                assertThat(make).isEqualTo("TestMake")
                assertThat(model).isEqualTo("TestModel")
                assertThat(gpsCoordinates).isNotNull()
                assertThat(gpsCoordinates!!.latitude).isWithin(0.0001).of(10.34166)
                assertThat(gpsCoordinates!!.longitude).isWithin(0.0001).of(40.85)
                assertThat(width).isEqualTo(100)
                assertThat(height).isEqualTo(200)
                assertThat(dateTime).isEqualTo(Instant.parse("2026-07-13T17:08:10Z"))
                assertThat(orientation).isEqualTo(ExifOrientation.Rotate90)
            }
        }

    @Test
    fun testResolveImage_noExifCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val docId = "image1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri)
            // No FLAG_SUPPORTS_METADATA
            fakeDocuments[uri] =
                listOf(FakeDocument(docId, "Image 1", mimeType = "image/jpeg", flags = 0))

            val item = resolveAndHydrate(dataSource, itemId)

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File
            assertThat(fileItem.capabilities.exifMetadataRetrievable).isNull()
        }

    @Test
    fun testRecents_rootSupportsRecents_returnsSuccess() =
        runTest(testDispatcher) {
            val rootId = "root-recents"
            fakeRoots[AUTHORITY_ID] =
                listOf(
                    FakeRoot(
                        rootId,
                        "Recents Root",
                        flags = DocumentsContract.Root.FLAG_SUPPORTS_RECENTS,
                    )
                )
            val recentsUri = DocumentsContract.buildRecentDocumentsUri(AUTHORITY, rootId)
            fakeDocuments[recentsUri] =
                listOf(
                    FakeDocument(
                        "doc-recent-1",
                        displayName = "Recent File 1",
                        mimeType = "text/plain",
                    ),
                    FakeDocument(
                        "doc-recent-2",
                        displayName = "Recent File 2",
                        mimeType = "image/jpeg",
                    ),
                )
            val dataSource = createDataSource()
            val rootItemId =
                createTestItemId(AUTHORITY, DocumentsContract.buildRootUri(AUTHORITY, rootId))

            val flow = dataSource.recents(rootItemId)
            val response = flow.first()

            assertThat(response).isInstanceOf(LoadingResponse.Success::class.java)
            val data = (response as LoadingResponse.Success).data
            assertThat(data).hasSize(2)
            assertThat(data[0].displayName).isEqualTo("Recent File 1")
            assertThat(data[1].displayName).isEqualTo("Recent File 2")
        }

    @Test
    fun testRecents_rootNoRecentsSupport_returnsFailure() =
        runTest(testDispatcher) {
            val rootId = "root-no-recents"
            fakeRoots[AUTHORITY_ID] = listOf(FakeRoot(rootId, "No Recents Root", flags = 0))
            val dataSource = createDataSource()
            val rootItemId =
                createTestItemId(AUTHORITY, DocumentsContract.buildRootUri(AUTHORITY, rootId))

            val flow = dataSource.recents(rootItemId)
            val response = flow.first()

            assertThat(response).isInstanceOf(LoadingResponse.Error::class.java)
            assertThat((response as LoadingResponse.Error).error)
                .isInstanceOf(UnsupportedOperationException::class.java)
        }

    @Test
    fun testRecents_rootNotFound_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootItemId =
                createTestItemId(
                    AUTHORITY,
                    DocumentsContract.buildRootUri(AUTHORITY, "non-existent-root"),
                )

            val flow = dataSource.recents(rootItemId)
            val response = flow.first()

            assertThat(response).isInstanceOf(LoadingResponse.Error::class.java)
            assertThat((response as LoadingResponse.Error).error)
                .isInstanceOf(FileNotFoundException::class.java)
        }

    @Test
    fun testRecents_hiddenRoot_returnsFailure() =
        runTest(testDispatcher) {
            val rootId = "root-hidden"
            val mediaAuthorityId =
                AuthorityId(
                    "com.android.providers.media",
                    WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                )
            fakeRoots[mediaAuthorityId] =
                listOf(
                    FakeRoot(rootId, "Images", flags = DocumentsContract.Root.FLAG_SUPPORTS_RECENTS)
                )
            val dataSource = createDataSource(mediaAuthorityId)
            val rootItemId =
                createTestItemId(
                    WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    DocumentsContract.buildRootUri(
                        WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                        rootId,
                    ),
                )

            val flow = dataSource.recents(rootItemId)
            val response = flow.first()

            assertThat(response).isInstanceOf(LoadingResponse.Error::class.java)
            assertThat((response as LoadingResponse.Error).error)
                .isInstanceOf(UnsupportedOperationException::class.java)
        }

    @Test
    fun testUriResolvable_crossUser_containsUserIdInAuthority() =
        runTest(testDispatcher) {
            val sessionUserHandle = UserHandle.of(0)
            val otherUserHandle = UserHandle.of(10)
            val dataSource =
                createDataSource(
                    userHandle = otherUserHandle,
                    serviceSessionContext = ServiceSessionContext(sessionUserHandle),
                )
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri, userId = otherUserHandle.identifier)
            fakeDocuments[uri] = listOf(FakeDocument(docId, "Doc 1"))

            val item = resolveAndHydrate(dataSource, itemId)

            val expectedUri =
                DocumentsContract.buildDocumentUriAsUser(AUTHORITY, docId, otherUserHandle)
            checkUriResolvable(item = item, expectedUri = expectedUri)
        }

    @Test
    fun testUriResolvable_sameUser_doesNotContainUserIdInAuthority() =
        runTest(testDispatcher) {
            val userHandle = UserHandle.of(0)
            val dataSource =
                createDataSource(
                    userHandle = userHandle,
                    serviceSessionContext = ServiceSessionContext(userHandle),
                )
            val docId = "doc1"
            val uri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            val itemId = createTestItemId(AUTHORITY, uri, userId = userHandle.identifier)
            fakeDocuments[uri] = listOf(FakeDocument(docId, "Doc 1"))

            val item = resolveAndHydrate(dataSource, itemId)

            val expectedUri = DocumentsContract.buildDocumentUri(AUTHORITY, docId)
            checkUriResolvable(item = item, expectedUri = expectedUri)
        }
}

private fun IterableSubject.isRootsList(vararg expectedRoots: String) {
    comparingElementsUsing(
            from<PackedItem, String>(
                { actual, expected ->
                    actual.type == PackedItemType.Root && actual.displayName == expected
                },
                "is root with title",
            )
        )
        .containsExactlyElementsIn(expectedRoots)
}
