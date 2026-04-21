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

package com.android.filesapp.shared.extensions

import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContextExtensionsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun requireSystemService_returnsService() {
        val connectivityManagerResult = context.requireSystemService<ConnectivityManager>()
        assertThat(connectivityManagerResult.isSuccess).isTrue()
        assertThat(connectivityManagerResult.getOrNull()).isNotNull()
    }

    @Test
    fun requireSystemService_returnsFailureWhenNotFound() {
        val wrappedContext =
            object : ContextWrapper(context) {
                override fun getSystemService(name: String): Any? {
                    return null
                }
            }

        val result = wrappedContext.requireSystemService<ConnectivityManager>()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        assertThat(result.exceptionOrNull())
            .hasMessageThat()
            .contains("A required System Service was null")
    }
}
