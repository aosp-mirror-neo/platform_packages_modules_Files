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

package com.android.filesapp.clients.shared.glide

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.capability.SourceAttributable
import com.bumptech.glide.Priority
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class SourceAttributableLoaderTest {

    private val capability = mock<SourceAttributable>()
    private val callback = mock<DataFetcher.DataCallback<in Drawable>>()
    private val options = Options()

    @Test
    fun loadData_success_vectorDrawable_appliesTint() {
        val model = ThemedIconModel(capability, Color.RED)
        val loader = SourceAttributableLoader()
        val loadData = loader.buildLoadData(model, 100, 100, options)

        val vectorDrawable = mock<VectorDrawable>()
        val mutatedDrawable = mock<VectorDrawable>()
        whenever(vectorDrawable.mutate()).doReturn(mutatedDrawable)

        val constantState = mock<Drawable.ConstantState>()
        whenever(constantState.newDrawable()).doReturn(vectorDrawable)

        runBlocking { whenever(capability.getIcon()).doReturn(Result.success(constantState)) }

        loadData!!.fetcher.loadData(Priority.NORMAL, callback)

        verify(mutatedDrawable).setTint(Color.RED)
        verify(callback).onDataReady(vectorDrawable)
    }

    @Test
    fun loadData_success_adaptiveIcon_withBackgroundOnly_appliesTintToBackground() {
        val model = ThemedIconModel(capability, Color.RED)
        val loader = SourceAttributableLoader()
        val loadData = loader.buildLoadData(model, 100, 100, options)

        val adaptiveIcon = mock<AdaptiveIconDrawable>()
        val backgroundDrawable = mock<Drawable>()
        val mutatedBackground = mock<Drawable>()
        whenever(adaptiveIcon.foreground).doReturn(null)
        whenever(adaptiveIcon.background).doReturn(backgroundDrawable)
        whenever(backgroundDrawable.mutate()).doReturn(mutatedBackground)

        val constantState = mock<Drawable.ConstantState>()
        whenever(constantState.newDrawable()).doReturn(adaptiveIcon)

        runBlocking { whenever(capability.getIcon()).doReturn(Result.success(constantState)) }

        loadData!!.fetcher.loadData(Priority.NORMAL, callback)

        verify(mutatedBackground).setTint(Color.RED)
        verify(callback).onDataReady(adaptiveIcon)
    }

    @Test
    fun loadData_failure_returnsException() {
        val model = ThemedIconModel(capability, Color.RED)
        val loader = SourceAttributableLoader()
        val loadData = loader.buildLoadData(model, 100, 100, options)
        val exception = Exception("Failed")

        runBlocking { whenever(capability.getIcon()).doReturn(Result.failure(exception)) }

        loadData!!.fetcher.loadData(Priority.NORMAL, callback)

        verify(callback).onLoadFailed(exception)
    }

    @Test
    fun handles_returnsTrue() {
        val model = ThemedIconModel(capability, Color.RED)
        val loader = SourceAttributableLoader()
        assertTrue(loader.handles(model))
    }
}
