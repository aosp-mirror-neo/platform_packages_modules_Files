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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.PreviewDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class PreviewTopBarActionButtonTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val navigator = mock<Navigator>()

    @Test
    fun previewTopBarActionButton_clicksNavigateToPreviewDialog() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val buttonDescription = context.getString(R.string.preview_button_label)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                PreviewTopBarActionButton()
            }
        }

        composeTestRule.onNodeWithContentDescription(buttonDescription).performClick()

        verify(navigator).navigate(eq(PreviewDialog), any())
    }
}
