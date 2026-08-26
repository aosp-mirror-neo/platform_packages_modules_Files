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

package com.android.filesapp.services.local.localstorage

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.content.Context
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.UserHandle
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.R
import com.android.filesapp.services.local.CacheDatabase
import com.android.filesapp.services.local.DbTestUtils
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.services.local.PackedItem
import com.android.filesapp.services.local.PagedQueryManager
import com.android.filesapp.shared.ExifOrientation
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Truth.assertThat
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class LocalStorageDataSourceTest {

    @get:Rule val tempFolder = TemporaryFolder()

    private val userHandle = UserHandle.of(0)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private val mockContext = mock<Context>()
    private val mockObservationManager = mock<ObservationManager>()
    private val mockStorageManager = mock<StorageManager>()

    private lateinit var database: CacheDatabase
    private lateinit var spyContentResolver: ContentResolver

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher)

        spyContentResolver = spy(context.contentResolver)
        whenever(mockContext.contentResolver).thenReturn(spyContentResolver)
        whenever(mockContext.getSystemService(StorageManager::class.java))
            .thenReturn(mockStorageManager)
        whenever(mockObservationManager.observeBroadcast(any(), any()))
            .thenReturn(kotlinx.coroutines.flow.flowOf())
        setUpVolumeRoot(tempFolder.root)
    }

    private fun setUpVolumeRoot(rootFolder: java.io.File): StorageVolume {
        val mockVolume = mock<StorageVolume>()
        whenever(mockVolume.directory).thenReturn(rootFolder)
        whenever(mockVolume.isPrimary).thenReturn(true)
        whenever(mockVolume.isEmulated).thenReturn(false)
        whenever(mockVolume.getDescription(any())).thenReturn("Internal Storage")
        whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
        return mockVolume
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.createDataSource(): LocalStorageDataSource {
        return LocalStorageDataSource(
            mockContext,
            userHandle,
            mockObservationManager,
            testScope.backgroundScope,
            testDispatcher,
            PagedQueryManager(backgroundScope, database.cacheDatabaseDao()),
        )
    }

    suspend fun createTestFile(
        dataSource: LocalStorageDataSource,
        fileName: String,
    ): Pair<java.io.File, Item> {
        val tempFile = tempFolder.newFile(fileName)
        tempFile.writeText("Hello, LocalStorage!")
        val itemId =
            ItemId(LocalStorageDataSource.SOURCE_NAME, tempFile.absolutePath, userHandle.identifier)
        return Pair(
            tempFile,
            dataSource.hydrate(
                dataSource
                    .resolveItem(itemId)
                    .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                    .first()
                    .data
            ),
        )
    }

    @Test
    fun testResolveFile_hasOpenableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (_, item) = createTestFile(dataSource, "test_file.txt")

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File
            val openable = fileItem.capabilities.openable
            assertThat(openable).isNotNull()
        }

    @Test
    fun testOpenable_success() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (_, item) = createTestFile(dataSource, "test_file.txt")

            val openable = requireNotNull(item.capabilities.openable)

            val result = openable.open()
            assertThat(result.isSuccess).isTrue()

            val pfd = result.getOrThrow()
            assertThat(pfd).isNotNull()

            pfd.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    val content = fis.readBytes().decodeToString()
                    assertThat(content).isEqualTo("Hello, LocalStorage!")
                }
            }
        }

    @Test
    fun testResolveFile_hasSourceAttributableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val mockConstantState = mock<Drawable.ConstantState>()
            val mockDrawable = mock<Drawable>()
            whenever(mockDrawable.constantState).thenReturn(mockConstantState)
            whenever(mockContext.getDrawable(eq(R.drawable.ic_phone))).thenReturn(mockDrawable)

            val (_, item) = createTestFile(dataSource, "test_file.txt")
            val sourceAttributable = item.capabilities.sourceAttributable
            assertThat(sourceAttributable).isNotNull()

            val result = requireNotNull(sourceAttributable).getIcon()
            assertThat(result.isSuccess).isTrue()
            assertThat(result.getOrThrow()).isEqualTo(mockConstantState)
        }

    @Test
    fun testOpenable_failure_fileDeletedAfterResolve() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (tempFile, item) = createTestFile(dataSource, "test_file.txt")
            val openable = requireNotNull(item.capabilities.openable)

            // Delete the file before opening
            tempFile.delete()

            val result = openable.open()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(FileNotFoundException::class.java)
        }

    suspend fun createTestDirectory(
        dataSource: LocalStorageDataSource,
        dirName: String,
        writable: Boolean = true,
    ): Pair<java.io.File, Item> {
        val tempDir = tempFolder.newFolder(dirName)
        if (!writable) {
            tempDir.setWritable(false)
        }
        val itemId =
            ItemId(LocalStorageDataSource.SOURCE_NAME, tempDir.absolutePath, userHandle.identifier)
        val packedItem =
            dataSource
                .resolveItem(itemId)
                .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                .first()
                .data
        return Pair(tempDir, dataSource.hydrate(packedItem))
    }

    @Test
    fun testResolveDirectory_childCreatableCapability_writable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (_, item) = createTestDirectory(dataSource, "test_dir_write", writable = true)

            val childCreatable = requireNotNull(item.capabilities.childCreatable)
            val fileResult =
                childCreatable.create("test_child_file.txt", MimeType.File.Type("text", "plain"))
            assertThat(fileResult.isSuccess).isTrue()

            val dirResult = childCreatable.create("test_child_dir", MimeType.Dir)
            assertThat(dirResult.isSuccess).isTrue()
        }

    @Test
    fun testResolveDirectory_childCreatableCapability_nonWritable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (tempDir, item) = createTestDirectory(dataSource, "test_dir_read", writable = false)

            assertThat(item.capabilities.childCreatable).isNull()

            // Restore so that temporary folder can be deleted by JUnit
            tempDir.setWritable(true)
        }

    @Test
    fun testResolveImage_hasExifCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val file = tempFolder.newFile("test_image.jpg")
            val bitmap = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888)
            file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out) }
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_MAKE, "TestMake")
                setAttribute(ExifInterface.TAG_MODEL, "TestModel")
                setAttribute(ExifInterface.TAG_DATETIME, "2026:07:13 17:08:10")
                setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_ROTATE_90.toString(),
                )
                setLatLong(10.34166, 40.85)
                saveAttributes()
            }

            val itemId =
                ItemId(LocalStorageDataSource.SOURCE_NAME, file.absolutePath, userHandle.identifier)
            val item =
                dataSource.hydrate(
                    dataSource
                        .resolveItem(itemId)
                        .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                        .first()
                        .data
                )

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File

            val exifRetrievable = fileItem.capabilities.exifMetadataRetrievable
            assertThat(exifRetrievable).isNotNull()

            val exifResult = exifRetrievable!!.getExif()
            assertThat(exifResult.isSuccess).isTrue()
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
    fun testResolveTextFile_doesNotHaveExifCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (_, item) = createTestFile(dataSource, "test_file.txt")

            assertThat(item).isInstanceOf(File::class.java)
            val fileItem = item as File
            assertThat(fileItem.capabilities.exifMetadataRetrievable).isNull()
        }

    @Test
    fun testResolveRoot_hasPathQueryableCapability() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val rootItemId =
                ItemId(
                    LocalStorageDataSource.SOURCE_NAME,
                    tempFolder.root.absolutePath,
                    userHandle.identifier,
                )
            val item =
                dataSource.hydrate(
                    dataSource
                        .resolveItem(rootItemId)
                        .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                        .first()
                        .data
                )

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
            val (tempFile, item) = createTestFile(dataSource, "test_file.txt")

            val pathQueryable = item.capabilities.pathQueryable
            assertThat(pathQueryable).isNotNull()

            val result = pathQueryable!!.path()
            assertThat(result.isSuccess).isTrue()
            with(result.getOrThrow()) {
                assertThat(root.id.internalId).isEqualTo(tempFolder.root.absolutePath)
                assertThat(dirs).isEmpty()
                assertThat(self.id.internalId).isEqualTo(tempFile.absolutePath)
            }
        }

    @Test
    fun testResolveNestedFile_pathQueryable() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val subDir1 = tempFolder.newFolder("dir1")
            val subDir2 = java.io.File(subDir1, "dir2").apply { mkdir() }
            val file = java.io.File(subDir2, "nested_file.txt").apply { writeText("Nested") }
            val fileItemId =
                ItemId(LocalStorageDataSource.SOURCE_NAME, file.absolutePath, userHandle.identifier)
            val item =
                dataSource.hydrate(
                    dataSource
                        .resolveItem(fileItemId)
                        .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                        .first()
                        .data
                )

            val pathQueryable = item.capabilities.pathQueryable
            assertThat(pathQueryable).isNotNull()

            val result = pathQueryable!!.path()
            assertThat(result.isSuccess).isTrue()
            with(result.getOrThrow()) {
                assertThat(root.id.internalId).isEqualTo(tempFolder.root.absolutePath)
                assertThat(dirs.map { it.id.internalId })
                    .containsExactly(subDir1.absolutePath, subDir2.absolutePath)
                    .inOrder()
                assertThat(self.id.internalId).isEqualTo(file.absolutePath)
            }
        }

    @Test
    fun testPathQueryable_fileDeletedAfterResolve_returnsFailure() =
        runTest(testDispatcher) {
            val dataSource = createDataSource()
            val (tempFile, item) = createTestFile(dataSource, "test_file.txt")
            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)

            tempFile.delete()

            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(FileNotFoundException::class.java)
        }

    @Test
    fun testPathQueryable_fileOutsideRoots_returnsFailure() =
        runTest(testDispatcher) {
            val otherFolder = tempFolder.newFolder("isolated_root")
            setUpVolumeRoot(otherFolder)

            val dataSource = createDataSource()
            val fileOutside = tempFolder.newFile("outside.txt").apply { writeText("outside") }
            val fileItemId =
                ItemId(
                    LocalStorageDataSource.SOURCE_NAME,
                    fileOutside.absolutePath,
                    userHandle.identifier,
                )
            val item =
                dataSource.hydrate(
                    dataSource
                        .resolveItem(fileItemId)
                        .filterIsInstance<LoadingResponse.Success<PackedItem>>()
                        .first()
                        .data
                )

            val pathQueryable = requireNotNull(item.capabilities.pathQueryable)
            val result = pathQueryable.path()
            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        }

    @Test
    fun testRecents_primaryVolume_returnsSuccess() =
        runTest(testDispatcher) {
            val primaryFolder = tempFolder.newFolder("primary")
            val mockVolume = mock<StorageVolume>()
            whenever(mockVolume.directory).thenReturn(primaryFolder)
            whenever(mockVolume.isPrimary).thenReturn(true)
            whenever(mockVolume.isEmulated).thenReturn(true)
            whenever(mockVolume.getDescription(any())).thenReturn("Internal Storage")
            whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
            // Create some fake files on disk to pass the file.exists() check
            val file1 = tempFolder.newFile("primary/file1.txt")
            val file2 = tempFolder.newFile("primary/file2.jpg")

            // Mock MediaStore cursor results
            val cursor =
                MatrixCursor(
                    arrayOf(
                        MediaStore.Files.FileColumns.DATA,
                        MediaStore.Files.FileColumns.DISPLAY_NAME,
                        MediaStore.Files.FileColumns.SIZE,
                        MediaStore.Files.FileColumns.DATE_MODIFIED,
                        MediaStore.Files.FileColumns.MIME_TYPE,
                    )
                )
            cursor.addRow(arrayOf(file1.absolutePath, "file1.txt", 100L, 1000L, "text/plain"))
            cursor.addRow(arrayOf(file2.absolutePath, "file2.jpg", 200L, 2000L, "image/jpeg"))

            val mockProviderClient = mock<ContentProviderClient>()
            whenever(
                    spyContentResolver.acquireUnstableContentProviderClient(
                        eq(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL))
                    )
                )
                .thenReturn(mockProviderClient)
            whenever(
                    mockProviderClient.query(
                        eq(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)),
                        anyOrNull(),
                        anyOrNull(),
                        anyOrNull(),
                    )
                )
                .thenReturn(cursor)

            val dataSource = createDataSource()
            val roots = dataSource.observeRoots().first()
            val primaryRootId = roots.first().itemId

            val flow = dataSource.recents(primaryRootId)
            val response =
                flow.filterIsInstance<LoadingResponse.Success<List<PackedItem>>>().first()
            val data = response.data

            assertThat(data).hasSize(2)
            assertThat(data[0].displayName).isEqualTo("file1.txt")
            assertThat(data[0].size).isEqualTo(100L)
            assertThat(data[0].mimeType).isEqualTo("text/plain")
            assertThat(data[1].displayName).isEqualTo("file2.jpg")
            assertThat(data[1].size).isEqualTo(200L)
            assertThat(data[1].mimeType).isEqualTo("image/jpeg")
        }

    @Test
    fun testRecents_secondaryVolume_returnsFailure() =
        runTest(testDispatcher) {
            val sdFolder = tempFolder.newFolder("sd_card")
            val mockVolume = mock<StorageVolume>()
            whenever(mockVolume.directory).thenReturn(sdFolder)
            whenever(mockVolume.isPrimary).thenReturn(false)
            whenever(mockVolume.isEmulated).thenReturn(false)
            whenever(mockVolume.getDescription(any())).thenReturn("SD Card")
            whenever(mockStorageManager.storageVolumes).thenReturn(listOf(mockVolume))
            val dataSource = createDataSource()
            val roots = dataSource.observeRoots().first()
            val sdRootId = roots.first().itemId

            val flow = dataSource.recents(sdRootId)
            val response = flow.first()

            assertThat(response).isInstanceOf(LoadingResponse.Error::class.java)
            assertThat((response as LoadingResponse.Error).error)
                .isInstanceOf(UnsupportedOperationException::class.java)
        }
}
