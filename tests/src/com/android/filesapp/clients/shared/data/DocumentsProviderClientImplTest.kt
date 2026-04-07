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

package com.android.filesapp.clients.shared.data

import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.test.mock.MockContentProvider
import android.test.mock.MockContentResolver
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentsProviderClientImplTest {

    private lateinit var contentResolver: MockContentResolver
    private lateinit var client: DocumentsProviderClientImpl
    private val authority = "com.android.providers.media.documents"

    @Before
    fun setUp() {
        contentResolver = MockContentResolver()
        client = DocumentsProviderClientImpl(contentResolver)
    }

    @Test
    fun queryMediaProviderFileRecents_returnsResults_whenCursorNotNull() {
        setupProvider(MatrixCursor(arrayOf("col")))

        val results = client.queryMediaProviderFileRecents()

        assertThat(results).isNotNull()
    }

    @Test
    fun queryMediaProviderFileRecents_returnsNull_whenCursorIsNull() {
        setupProvider(null)

        val results = client.queryMediaProviderFileRecents()

        assertThat(results).isNull()
    }

    private fun setupProvider(cursor: Cursor?) {
        val provider =
            object : MockContentProvider() {
                override fun query(
                    uri: Uri,
                    projection: Array<out String>?,
                    selection: String?,
                    selectionArgs: Array<out String>?,
                    sortOrder: String?,
                ): Cursor? {
                    return cursor
                }
            }
        contentResolver.addProvider(authority, provider)
    }
}
