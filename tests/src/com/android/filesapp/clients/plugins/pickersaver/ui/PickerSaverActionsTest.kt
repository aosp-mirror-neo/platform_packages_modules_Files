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

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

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

        // R.string.dialog_cancel_button is "Cancel"
        composeTestRule.onNodeWithText("Cancel").performClick()
        verify(viewModel).onSecondaryActionClick()
    }

    @Test
    fun primaryActionButton_whenEnabled_callsPrimaryActionClick() {
        isPrimaryActionEnabledFlow.value = true
        composeTestRule.setContent {
            PrimaryActionButton(textResId = R.string.open_button, viewModel = viewModel)
        }

        // R.string.open_button is "Open"
        composeTestRule.onNodeWithText("Open").performClick()
        verify(viewModel).onPrimaryActionClick()
    }

    @Test
    fun primaryActionButton_whenDisabled_doesNotCallPrimaryActionClick() {
        isPrimaryActionEnabledFlow.value = false
        composeTestRule.setContent {
            PrimaryActionButton(textResId = R.string.open_button, viewModel = viewModel)
        }

        composeTestRule.onNodeWithText("Open").performClick()
        verify(viewModel, never()).onPrimaryActionClick()
    }
}
