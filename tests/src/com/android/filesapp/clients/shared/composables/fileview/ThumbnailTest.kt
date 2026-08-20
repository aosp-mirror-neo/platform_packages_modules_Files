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

package com.android.filesapp.clients.shared.composables.fileview

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.glide.ThemedIconModel
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.tests.HiltTestActivity
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class ThumbnailTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()

        // Register a fake Glide loader to intercept MimeType loads
        val context = ApplicationProvider.getApplicationContext<Context>()
        Glide.get(context)
            .registry
            .prepend(MimeType::class.java, Drawable::class.java, FakeMimeTypeLoader.Factory())
            .prepend(
                ThemedIconModel::class.java,
                Drawable::class.java,
                FakeThemedIconModelLoader.Factory(),
            )
    }

    @Test
    fun thumbnail_nullMimeType_showsFallback() {
        composeTestRule.setContent { Thumbnail(mimeType = MimeType.File.Unknown) }

        composeTestRule.onNodeWithTag("thumbnail_fallback").assertIsDisplayed()
    }

    @Test
    fun thumbnail_directoryMimeType_showsFallback() {
        composeTestRule.setContent { Thumbnail(mimeType = MimeType.Dir) }

        composeTestRule.onNodeWithTag("thumbnail_fallback").assertIsDisplayed()
    }

    @Test
    fun thumbnail_checkSelect_showsCheckIcon() {
        composeTestRule.setContent {
            Thumbnail(
                mimeType = MimeType.File.Type("text", "plain"),
                interactionState = ItemInteractionState.Selected(showCheckbox = true),
            )
        }

        composeTestRule.onNodeWithTag("thumbnail_check_select").assertIsDisplayed()
    }

    @Test
    fun thumbnail_highlighted_doesNotShowCheckIcon() {
        composeTestRule.setContent {
            Thumbnail(
                mimeType = MimeType.File.Type("text", "plain"),
                interactionState = ItemInteractionState.Selected(showCheckbox = false),
            )
        }

        composeTestRule.onNodeWithTag("thumbnail_check_select").assertDoesNotExist()
    }

    @Test
    fun thumbnail_emptyMimeType_showsFallback() {
        composeTestRule.setContent { Thumbnail(mimeType = MimeType.File.Unknown) }

        composeTestRule.onNodeWithTag("thumbnail_fallback").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun thumbnail_hasSourceAttributable_showsSourceAttributableImage() {
        val successConstantState = ColorDrawable(Color.BLUE).constantState!!
        composeTestRule.setContent {
            Thumbnail(
                mimeType = MimeType.File.Unknown,
                sourceAttributable = SourceAttributable { Result.success(successConstantState) },
            )
        }

        composeTestRule.onNodeWithTag("thumbnail_source_attributable_image").assertIsDisplayed()

        // Wait for Glide to successfully load it and ensure the fallback is not displayed
        composeTestRule.waitUntilDoesNotExist(
            hasTestTag("thumbnail_fallback"),
            timeoutMillis = 5000,
        )
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun thumbnail_fileMimeType_loadsIcon() {
        composeTestRule.setContent { Thumbnail(mimeType = MimeType.File.Type("text", "plain")) }

        // Wait for the Glide load to complete and show the success image.
        composeTestRule.waitUntilExactlyOneExists(
            hasTestTag("thumbnail_success_image"),
            timeoutMillis = 5000,
        )
    }

    private fun ComposeTestRule.onAllNodesWithTag(tag: String) =
        onNodeWithTag(tag, useUnmergedTree = true)
}

/** A fake Glide ModelLoader for testing. */
private class FakeMimeTypeLoader : ModelLoader<MimeType, Drawable> {
    override fun buildLoadData(model: MimeType, w: Int, h: Int, o: Options) =
        ModelLoader.LoadData(ObjectKey(model), Fetcher())

    override fun handles(model: MimeType) = true

    private class Fetcher : DataFetcher<Drawable> {
        override fun loadData(p: Priority, callback: DataFetcher.DataCallback<in Drawable>) {
            callback.onDataReady(ColorDrawable(Color.RED))
        }

        // Fake loader returns a static ColorDrawable and doesn't manage any external resources.
        override fun cleanup() {}

        // Fake loader completes nearly instantaneously; there is no need for cancellation.
        override fun cancel() {}

        override fun getDataClass() = Drawable::class.java

        override fun getDataSource() = DataSource.LOCAL
    }

    class Factory : ModelLoaderFactory<MimeType, Drawable> {
        override fun build(multiFactory: MultiModelLoaderFactory) = FakeMimeTypeLoader()

        override fun teardown() {}
    }
}

/** A fake Glide ModelLoader for ThemedIconModel testing. */
private class FakeThemedIconModelLoader : ModelLoader<ThemedIconModel, Drawable> {
    override fun buildLoadData(model: ThemedIconModel, w: Int, h: Int, o: Options) =
        ModelLoader.LoadData(ObjectKey(model), Fetcher(model))

    override fun handles(model: ThemedIconModel) = true

    private class Fetcher(private val model: ThemedIconModel) : DataFetcher<Drawable> {
        override fun loadData(p: Priority, callback: DataFetcher.DataCallback<in Drawable>) {
            runBlocking {
                model.capability
                    .getIcon()
                    .fold(
                        onSuccess = { callback.onDataReady(it.newDrawable()) },
                        onFailure = { callback.onLoadFailed(it as? Exception ?: Exception(it)) },
                    )
            }
        }

        override fun cleanup() {}

        override fun cancel() {}

        override fun getDataClass() = Drawable::class.java

        override fun getDataSource() = DataSource.LOCAL
    }

    class Factory : ModelLoaderFactory<ThemedIconModel, Drawable> {
        override fun build(multiFactory: MultiModelLoaderFactory) = FakeThemedIconModelLoader()

        override fun teardown() {}
    }
}
