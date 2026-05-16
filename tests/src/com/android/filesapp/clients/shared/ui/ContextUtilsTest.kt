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

package com.android.filesapp.clients.shared.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock

@RunWith(AndroidJUnit4::class)
class ContextUtilsTest {

    @Test
    fun findActivity_returnsActivity_whenContextIsActivity() {
        val activity = mock(ComponentActivity::class.java)
        val result = activity.findActivity<ComponentActivity>()
        assertThat(result).isEqualTo(activity)
    }

    @Test
    fun findActivity_returnsActivity_whenContextIsWrapped() {
        val activity = mock(ComponentActivity::class.java)
        val wrapper1 = ContextWrapper(activity)
        val wrapper2 = ContextWrapper(wrapper1)

        val result = wrapper2.findActivity<ComponentActivity>()
        assertThat(result).isEqualTo(activity)
    }

    @Test
    fun findActivity_throwsException_whenNoActivityInChain() {
        val context = mock(Context::class.java)
        val wrapper = ContextWrapper(context)
        assertThrows(IllegalStateException::class.java) {
            wrapper.findActivity<ComponentActivity>()
        }
    }

    @Test
    fun findActivity_throwsException_whenActivityIsWrongType() {
        val activity = mock(Activity::class.java)
        val wrapper = ContextWrapper(activity)
        assertThrows(IllegalStateException::class.java) {
            wrapper.findActivity<ComponentActivity>()
        }
    }

    @Test
    fun findActivityOrNull_returnsNull_whenNoActivityInChain() {
        val context = mock(Context::class.java)
        val wrapper = ContextWrapper(context)
        val result = wrapper.findActivityOrNull<ComponentActivity>()
        assertThat(result).isNull()
    }

    @Test
    fun findActivityOrNull_returnsNull_whenActivityIsWrongType() {
        val activity = mock(Activity::class.java)
        val wrapper = ContextWrapper(activity)
        val result = wrapper.findActivityOrNull<ComponentActivity>()
        assertThat(result).isNull()
    }
}
