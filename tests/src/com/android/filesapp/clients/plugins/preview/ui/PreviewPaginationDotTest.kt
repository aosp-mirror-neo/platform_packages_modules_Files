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

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented unit tests for [PreviewPaginationDot]. */
@RunWith(AndroidJUnit4::class)
class PreviewPaginationDotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun previewPaginationDot_rendersAndTriggersClickCallback() {
        var clicked = false
        composeTestRule.setContent {
            PreviewPaginationDot(isActive = true, onClick = { clicked = true })
        }

        val dotNode =
            composeTestRule.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            )

        dotNode.assertExists()
        dotNode.performTouchInput { click() }

        assertThat(clicked).isTrue()
    }

    @Test
    fun previewPaginationDot_performClick_triggersCallback() {
        var clicked = false
        composeTestRule.setContent {
            PreviewPaginationDot(isActive = true, onClick = { clicked = true })
        }

        val dotNode =
            composeTestRule.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            )

        dotNode.assertExists()
        dotNode.performClick()

        assertThat(clicked).isTrue()
    }
}
