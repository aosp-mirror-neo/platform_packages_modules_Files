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

package com.android.filesapp.clients.plugins.pickersaver.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverViewModel
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class PickerSaverActionsTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val isPrimaryActionEnabledFlow = MutableStateFlow(false)
    private val viewModel =
        mock<PickerSaverViewModel> {
            on { isPrimaryActionEnabled } doReturn isPrimaryActionEnabledFlow
        }

    @Test
    fun desktopCancelActionSlot_callsSecondaryActionClick() {
        composeTestRule.setContent { DesktopCancelActionSlot(viewModel) }

        composeTestRule.onNodeWithStringResId(R.string.dialog_cancel_button).performClick()
        verify(viewModel).onSecondaryActionClick()
    }

    @Test
    fun primaryActionButton_whenEnabled_callsPrimaryActionClick() {
        isPrimaryActionEnabledFlow.value = true
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.GetContent)
            ) {
                PrimaryActionButton(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.open_button).performClick()
        verify(viewModel).onPrimaryActionClick()
    }

    @Test
    fun primaryActionButton_whenDisabled_doesNotCallPrimaryActionClick() {
        isPrimaryActionEnabledFlow.value = false
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.GetContent)
            ) {
                PrimaryActionButton(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.open_button).performClick()
        verify(viewModel, never()).onPrimaryActionClick()
    }

    @Test
    fun createDocumentFileTextBox_displaysSupportingText_whenErrorIsNotNull() {
        val fileNameErrorFlow = MutableStateFlow<Int?>(R.string.file_name_error_empty)
        val fileNameFlow = MutableStateFlow("")
        whenever(viewModel.fileNameError).thenReturn(fileNameErrorFlow)
        whenever(viewModel.fileName).thenReturn(fileNameFlow)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.CreateDocument)
            ) {
                CreateDocumentFileTextBox(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.file_name_error_empty).assertExists()
    }

    @Test
    fun createDocumentFileTextBox_doesNotDisplaySupportingText_whenErrorIsNull() {
        val fileNameErrorFlow = MutableStateFlow<Int?>(null)
        val fileNameFlow = MutableStateFlow("my_file.pdf")
        whenever(viewModel.fileNameError).thenReturn(fileNameErrorFlow)
        whenever(viewModel.fileName).thenReturn(fileNameFlow)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.CreateDocument)
            ) {
                CreateDocumentFileTextBox(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.file_name_error_empty).assertDoesNotExist()
        composeTestRule.onNodeWithText("my_file.pdf").assertExists()
    }

    @Test
    fun createDocumentFileTextBox_onTextChange_callsSetFileName() {
        val fileNameErrorFlow = MutableStateFlow<Int?>(null)
        val fileNameFlow = MutableStateFlow("")
        whenever(viewModel.fileNameError).thenReturn(fileNameErrorFlow)
        whenever(viewModel.fileName).thenReturn(fileNameFlow)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.CreateDocument)
            ) {
                CreateDocumentFileTextBox(viewModel = viewModel)
            }
        }

        composeTestRule.onNode(hasSetTextAction()).performTextInput("new_file.txt")
        verify(viewModel).setFileName("new_file.txt")
    }

    @Test
    fun primaryActionButton_openDocumentTree_displaysSelectFolderButton() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalRuntimeConfiguration provides
                    RuntimeConfiguration(type = SessionType.OpenDocumentTree)
            ) {
                PrimaryActionButton(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.select_folder_button).assertExists()
    }
}
