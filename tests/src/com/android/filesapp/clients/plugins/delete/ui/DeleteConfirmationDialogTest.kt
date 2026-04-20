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

package com.android.filesapp.clients.plugins.delete.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class DeleteConfirmationDialogTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun deleteConfirmationDialog_confirmClicksCallOnConfirm() {
        val onConfirm = mock<() -> Unit>()
        val onDismiss = mock<() -> Unit>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val deleteButtonText = context.getString(R.string.delete_button)

        composeTestRule.setContent {
            DeleteConfirmationDialog(onConfirm = onConfirm, onDismiss = onDismiss)
        }

        composeTestRule.onNodeWithText(deleteButtonText).performClick()

        verify(onConfirm).invoke()
    }

    @Test
    fun deleteConfirmationDialog_cancelClicksCallOnDismiss() {
        val onConfirm = mock<() -> Unit>()
        val onDismiss = mock<() -> Unit>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cancelButtonText = context.getString(R.string.dialog_cancel_button)

        composeTestRule.setContent {
            DeleteConfirmationDialog(onConfirm = onConfirm, onDismiss = onDismiss)
        }

        composeTestRule.onNodeWithText(cancelButtonText).performClick()

        verify(onDismiss).invoke()
    }

    @Test
    fun deleteConfirmationDialog_rendersMessage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val messageText = context.getString(R.string.delete_confirmation_message)

        composeTestRule.setContent { DeleteConfirmationDialog(onConfirm = {}, onDismiss = {}) }

        composeTestRule.onNodeWithText(messageText).assertExists()
    }
}
