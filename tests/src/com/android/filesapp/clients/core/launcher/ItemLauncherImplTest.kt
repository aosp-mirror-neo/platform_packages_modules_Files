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

package com.android.filesapp.clients.core.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.UriResolvable
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ItemLauncherImplTest {

    private val context = mock<Context>()
    private val userContext = mock<Context>()
    private lateinit var itemLauncher: ItemLauncherImpl

    @Before
    fun setUp() {
        itemLauncher = ItemLauncherImpl(context)
    }

    @Test
    fun open_withValidFile_startsActivityInUserContext() = runTest {
        val testUri = Uri.parse("content://com.example/document.pdf")
        val userId = 10
        val userHandle = UserHandle.of(userId)
        whenever(context.createPackageContextAsUser(any(), any(), eq(userHandle)))
            .thenReturn(userContext)

        val file =
            createTestFile(
                userId = userId,
                capabilities = ItemCapabilities.with(uriResolvable = UriResolvable { testUri }),
                mimeType = MimeType.File("application/pdf"),
            )

        itemLauncher.open(file)

        val captor = argumentCaptor<Intent>()
        verify(userContext).startActivity(captor.capture())

        val launchedIntent = captor.firstValue
        assertThat(launchedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(launchedIntent.data).isEqualTo(testUri)
        assertThat(launchedIntent.type).isEqualTo("application/pdf")
        assertThat(launchedIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(launchedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isNotEqualTo(0)
    }

    @Test
    fun open_withoutUriResolvable_doesNotStartActivity() = runTest {
        val file = createTestFile()

        itemLauncher.open(file)

        verify(context, never()).createPackageContextAsUser(any(), any(), any())
        verify(context, never()).startActivity(any())
        verify(userContext, never()).startActivity(any())
    }
}
