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

import android.Manifest.permission.MANAGE_DOCUMENTS
import android.content.pm.ProviderInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class LocalDocumentsProviderTest {

    @get:Rule var hiltRule = HiltAndroidRule(this)

    private lateinit var provider: LocalDocumentsProvider

    @Before
    fun setUp() {
        hiltRule.inject()
        provider = attachProvider()
    }

    @Test
    fun onCreate_succeedsAndQueryRootsReturnsEmptyCursor() {
        val roots = provider.queryRoots(null)

        assertThat(roots.count).isEqualTo(0)
    }

    @Test
    fun shutdown_whenInitialized_succeeds() {
        // TODO(b/532456438): Initialize the provider.

        val result = runCatching { provider.shutdown() }

        assertThat(result.isSuccess).isTrue()
    }

    @Test
    fun shutdown_whenUninitialized_succeeds() {

        val result = runCatching { provider.shutdown() }

        assertThat(result.isSuccess).isTrue()
    }

    private fun attachProvider(): LocalDocumentsProvider {
        val provider = LocalDocumentsProvider()
        val info =
            ProviderInfo().apply {
                authority = "com.android.filesapp.local.documents"
                exported = true
                grantUriPermissions = true
                readPermission = MANAGE_DOCUMENTS
                writePermission = MANAGE_DOCUMENTS
            }
        provider.attachInfo(ApplicationProvider.getApplicationContext(), info)
        return provider
    }
}
