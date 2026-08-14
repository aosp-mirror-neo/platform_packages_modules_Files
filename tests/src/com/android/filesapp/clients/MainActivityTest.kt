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

package com.android.filesapp.clients

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.ComponentInfoFlags
import android.net.Uri
import android.view.WindowManager.PROPERTY_SUPPORTS_MULTI_INSTANCE_SYSTEM_UI
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.shared.capability.UriResolvable
import com.android.filesapp.tests.FilesAppTestModule
import com.google.common.truth.Truth.assertThat
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class MainActivityTest {

    @Module @InstallIn(SingletonComponent::class) class TestModule : FilesAppTestModule()

    @get:Rule val hiltRule = HiltAndroidRule(this)

    @EntryPoint
    @InstallIn(ActivityComponent::class)
    interface MainActivityTestEntryPoint {
        fun getSessionResult(): SessionResult
    }

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun mainActivity_getContent_returnsValidUriResult() = runTest {
        testSession(Intent.ACTION_GET_CONTENT) {
            val expectedUri = "content://foo/bar".toUri()
            finishWithResult(expectedUri)
            assertResultIsExpected(expectedUri)
            assertResultHasFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    @Test
    fun mainActivity_openDocument_returnsValidUriResult() = runTest {
        testSession(Intent.ACTION_OPEN_DOCUMENT) {
            val expectedUri = "content://foo/bar".toUri()
            finishWithResult(expectedUri)
            assertResultIsExpected(expectedUri)
            assertResultHasFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
    }

    @Test
    fun mainActivity_getContent_userCancels_returnsCanceledResult() = runTest {
        testSession(Intent.ACTION_GET_CONTENT) {
            cancelSession()
            assertResultIsCancelled()
        }
    }

    @Test
    fun mainActivity_hasMultiInstanceConfiguration() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val componentName = ComponentName(context, MainActivity::class.java)
        val packageManager = context.packageManager
        val activityInfo =
            packageManager.getActivityInfo(
                componentName,
                ComponentInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )

        assertThat(activityInfo.documentLaunchMode).isEqualTo(ActivityInfo.DOCUMENT_LAUNCH_ALWAYS)
        assertThat(activityInfo.taskAffinity).isNull()

        val property =
            packageManager.getProperty(PROPERTY_SUPPORTS_MULTI_INSTANCE_SYSTEM_UI, componentName)
        assertThat(property.isBoolean).isTrue()
        assertThat(property.boolean).isTrue()
    }

    private suspend fun testSession(action: String, block: suspend SessionTestContext.() -> Unit) {
        val intent =
            Intent(
                    action,
                    null,
                    ApplicationProvider.getApplicationContext(),
                    MainActivity::class.java,
                )
                .apply { type = "*/*" }

        val scenario = ActivityScenario.launchActivityForResult<MainActivity>(intent)
        lateinit var sessionResult: SessionResult
        scenario.onActivity { activity ->
            sessionResult =
                EntryPoints.get(activity, MainActivityTestEntryPoint::class.java).getSessionResult()
        }
        val context = SessionTestContext(scenario, sessionResult)
        context.block()
    }

    private class SessionTestContext(
        private val scenario: ActivityScenario<MainActivity>,
        private val sessionResult: SessionResult,
    ) {
        private val result
            get() = scenario.result

        /** Finishes the session by resolving the provided URI. */
        suspend fun finishWithResult(uri: Uri) {
            sessionResult.finishWithUriResolvers(listOf(UriResolvable { uri }), redacted = false)
        }

        /** Asserts the result intent matches the provided URI payload and is RESULT_OK. */
        fun assertResultIsExpected(expectedUri: Uri) {
            assertThat(result.resultCode).isEqualTo(Activity.RESULT_OK)
            assertThat(requireNotNull(result.resultData).data).isEqualTo(expectedUri)
        }

        /** Asserts the result intent possesses all the required permission bit flags. */
        fun assertResultHasFlags(flags: Int) {
            assertThat(requireNotNull(result.resultData).flags and flags).isEqualTo(flags)
        }

        /** Finishes the session by canceling it. */
        fun cancelSession() {
            sessionResult.cancel()
        }

        /** Asserts the result intent is RESULT_CANCELED. */
        fun assertResultIsCancelled() {
            assertThat(result.resultCode).isEqualTo(Activity.RESULT_CANCELED)
        }
    }
}
