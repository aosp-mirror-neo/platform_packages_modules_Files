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

package com.android.filesapp.tests.helpers

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.UserHandle
import com.android.filesapp.clients.core.localservice.LocalServiceForActiveUserImpl
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.RootCategory
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ParentQueryable
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.shared.localservice.LocalService

private val fakeSourceAttributable = SourceAttributable {
    Result.success(requireNotNull(ColorDrawable(Color.GRAY).constantState))
}

// Shared root instance for testing
val DEFAULT_TEST_ROOT =
    Root(
        id = ItemId(DataSourceName("test"), "root", 0),
        displayName = "Test Root",
        lastModifiedMs = 0L,
        totalBytes = 1024L * 1024 * 100,
        availableBytes = 1024L * 1024 * 50,
        capabilities = ItemCapabilities.with(sourceAttributable = fakeSourceAttributable),
    )

// Creates a File with sensible defaults for testing
fun createTestFile(
    id: String = "1",
    displayName: String = "test.txt",
    lastModifiedMs: Long = 0L,
    capabilities: ItemCapabilities =
        ItemCapabilities.with(sourceAttributable = fakeSourceAttributable),
    parent: Container = DEFAULT_TEST_ROOT,
    mimeType: MimeType.File = MimeType.File.Type("text", "plain"),
    size: Long = 1024L,
    source: DataSourceName = DataSourceName("test"),
    userId: Int = 0,
) =
    File(
        id = ItemId(source, id, userId),
        displayName = displayName,
        lastModifiedMs = lastModifiedMs,
        capabilities = capabilities,
        mimeType = mimeType,
        size = size,
    )

// Creates a Directory with sensible defaults for testing
fun createTestDirectory(
    id: String = "2",
    displayName: String = "Test Directory",
    lastModifiedMs: Long = 0L,
    parent: Container = DEFAULT_TEST_ROOT,
    capabilities: ItemCapabilities =
        ItemCapabilities.with(
            parentQueryable = ParentQueryable { parent },
            sourceAttributable = fakeSourceAttributable,
        ),
    source: DataSourceName = DataSourceName("test"),
    userId: Int = 0,
) =
    Directory(
        id = ItemId(source, id, userId),
        displayName = displayName,
        lastModifiedMs = lastModifiedMs,
        capabilities = capabilities,
    )

// Creates a Root with sensible defaults for testing
fun createTestRoot(
    id: String = "root",
    displayName: String = "Test Root",
    lastModifiedMs: Long = 0L,
    capabilities: ItemCapabilities =
        ItemCapabilities.with(sourceAttributable = fakeSourceAttributable),
    totalBytes: Long = 1024L * 1024 * 100,
    availableBytes: Long = 1024L * 1024 * 50,
    source: DataSourceName = DataSourceName("test"),
    userId: Int = 0,
    isLocalOnly: Boolean = false,
    category: RootCategory = RootCategory.Other,
) =
    Root(
        id = ItemId(source, id, userId),
        displayName = displayName,
        lastModifiedMs = lastModifiedMs,
        capabilities = capabilities,
        totalBytes = totalBytes,
        availableBytes = availableBytes,
        isLocalOnly = isLocalOnly,
        category = category,
    )

/** Helper to wrap a [LocalService] for testing. */
fun LocalService.asUserContext(
    userHandle: UserHandle = UserHandle.of(0)
): LocalServiceForActiveUser = LocalServiceForActiveUserImpl(this, userHandle)
