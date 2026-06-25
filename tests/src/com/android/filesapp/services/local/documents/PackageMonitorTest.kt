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

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.UserHandle
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.services.local.ObservationManager.BroadcastType
import com.android.filesapp.shared.VersionedMap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class PackageMonitorTest {

    val userHandle = UserHandle.of(0)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val mockContext = mock<Context>()
    private val mockPackageManager = mock<PackageManager>()
    private val mockObservationManager = mock<ObservationManager>()

    private lateinit var packageChangesFlow: MutableSharedFlow<ObservationManager.ObservationEvent>
    private lateinit var installedProviders: MutableMap<String, List<String>>

    private lateinit var packageMonitor: PackageMonitor

    @Before
    fun setUp() {
        whenever(mockContext.packageManager).thenReturn(mockPackageManager)
        whenever(mockContext.createPackageContextAsUser("android", 0, userHandle))
            .thenReturn(mockContext)

        installedProviders = mutableMapOf()
        packageChangesFlow = MutableSharedFlow()
        whenever(mockObservationManager.observeBroadcast(any(), eq(BroadcastType.PackageChanges)))
            .thenReturn(packageChangesFlow)

        whenever(mockPackageManager.queryIntentContentProviders(any<Intent>(), eq(0))).thenAnswer {
            invocation ->
            val intent = invocation.getArgument<Intent>(0)
            if (intent.action == DocumentsContract.PROVIDER_INTERFACE) {
                val forPackage = intent.`package`
                installedProviders
                    .filterKeys { forPackage == null || it == forPackage }
                    .flatMap { (pkg, auths) ->
                        auths.map { auth ->
                            ResolveInfo().apply {
                                providerInfo =
                                    ProviderInfo().apply {
                                        this.packageName = pkg
                                        this.name = "Provider($auth)"
                                        this.authority = auth
                                    }
                            }
                        }
                    }
            } else {
                emptyList()
            }
        }

        packageMonitor = PackageMonitor(mockContext, testDispatcher, mockObservationManager)
    }

    private suspend fun sendPackageEvent(action: String, packageName: String) {
        val intent = Intent(action).apply { data = Uri.parse("package:$packageName") }
        packageChangesFlow.emit(ObservationManager.ObservationEvent.ReceivedIntent(intent))
    }

    @Test
    fun testObserveDocumentsProviderAuthorities() =
        runTest(testDispatcher) {
            // Something for the initial query.
            installedProviders["org.example.init"] = listOf("org.example.init.a")

            val flow = packageMonitor.observeDocumentsProviderAuthorities(userHandle)
            val channel = flow.produceIn(backgroundScope)
            var previousSet = channel.receive()
            suspend fun receiveNextDiff(): VersionedMap.Diff<AuthorityId> {
                val newSet = channel.receive()
                val diff = newSet.diff(previousSet)
                previousSet = newSet
                return diff
            }

            // After the initial query.
            assertThat(previousSet.items.keys)
                .containsExactly(AuthorityId("org.example.init", "org.example.init.a"))

            // Add package `a` (authorities: `a1`, `a2`).
            installedProviders["org.example.a"] = listOf("org.example.a.a1", "org.example.a.a2")
            sendPackageEvent(Intent.ACTION_PACKAGE_ADDED, "org.example.a")

            var diff = receiveNextDiff()
            assertThat(diff.added)
                .containsExactly(
                    AuthorityId("org.example.a", "org.example.a.a1"),
                    AuthorityId("org.example.a", "org.example.a.a2"),
                )
            assertThat(diff.removed).isEmpty()
            assertThat(diff.changed).isEmpty()

            // Add package `b` (authorities: `b1`, `b2`).
            installedProviders["org.example.b"] = listOf("org.example.b.b1", "org.example.b.b2")
            sendPackageEvent(Intent.ACTION_PACKAGE_ADDED, "org.example.b")

            diff = receiveNextDiff()
            assertThat(diff.added)
                .containsExactly(
                    AuthorityId("org.example.b", "org.example.b.b1"),
                    AuthorityId("org.example.b", "org.example.b.b2"),
                )
            assertThat(diff.removed).isEmpty()
            assertThat(diff.changed).isEmpty()

            // Update package `b` (authorities: `b1`, `b2`, `b3`).
            installedProviders["org.example.b"] =
                listOf("org.example.b.b1", "org.example.b.b2", "org.example.b.b3")
            sendPackageEvent(Intent.ACTION_PACKAGE_CHANGED, "org.example.b")

            diff = receiveNextDiff()
            assertThat(diff.added).containsExactly(AuthorityId("org.example.b", "org.example.b.b3"))
            assertThat(diff.removed).isEmpty()
            assertThat(diff.changed)
                .containsExactly(
                    AuthorityId("org.example.b", "org.example.b.b1"),
                    AuthorityId("org.example.b", "org.example.b.b2"),
                )

            // Update package `b` (authorities: `b1`).
            installedProviders["org.example.b"] = listOf("org.example.b.b1")
            sendPackageEvent(Intent.ACTION_PACKAGE_CHANGED, "org.example.b")

            diff = receiveNextDiff()
            assertThat(diff.added).isEmpty()
            assertThat(diff.removed)
                .containsExactly(
                    AuthorityId("org.example.b", "org.example.b.b2"),
                    AuthorityId("org.example.b", "org.example.b.b3"),
                )
            assertThat(diff.changed)
                .containsExactly(AuthorityId("org.example.b", "org.example.b.b1"))

            // Remove package `a`.
            installedProviders.remove("org.example.a")
            sendPackageEvent(Intent.ACTION_PACKAGE_REMOVED, "org.example.a")

            diff = receiveNextDiff()
            assertThat(diff.added).isEmpty()
            assertThat(diff.removed)
                .containsExactly(
                    AuthorityId("org.example.a", "org.example.a.a1"),
                    AuthorityId("org.example.a", "org.example.a.a2"),
                )
            assertThat(diff.changed).isEmpty()
        }
}
