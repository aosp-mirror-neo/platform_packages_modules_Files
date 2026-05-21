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

package com.android.filesapp.clients.core.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(AndroidJUnit4::class)
class PickerLayoutTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun mobile_heightIsConstrainedTo90PercentOfScreen() {
        withPickerLayout(isDesktop = false) { Box(modifier = Modifier.fillMaxSize()) }

        // Wait for bottom sheet to fully settle
        composeTestRule.waitForIdle()

        val screenBounds = composeTestRule.onNodeWithTag("Screen").getUnclippedBoundsInRoot()
        val availableHeight = screenBounds.bottom - screenBounds.top

        // The PickerSheet tag is applied directly to the sheet modifier
        val sheetBounds = composeTestRule.onNodeWithTag("PickerSheet").getUnclippedBoundsInRoot()
        val sheetHeight = sheetBounds.bottom - sheetBounds.top

        // Layout is strictly constrained to 90% of the available window height.
        val expectedHeight = availableHeight * 0.9f

        // Allow a minimal 1dp tolerance for float-to-dp rendering variations
        assertThat(sheetHeight.value).isWithin(1f).of(expectedHeight.value)
    }

    @Test
    fun desktop_sizeIsConstrainedTo90PercentOfScreen() {
        withPickerLayout(isDesktop = true) { Box(modifier = Modifier.fillMaxSize()) }

        composeTestRule.waitForIdle()

        // For the desktop Dialog, we measure the bounds of the internal DialogWindow (which is
        // fillMaxSize) and compare the PickerSheet (which is fillMaxSize(0.9f)) against it.
        // This ensures the 90% calculation is deterministic regardless of the host screen size.
        val windowBounds = composeTestRule.onNodeWithTag("DialogWindow").getUnclippedBoundsInRoot()
        val availableWidth = windowBounds.right - windowBounds.left
        val availableHeight = windowBounds.bottom - windowBounds.top

        val sheetBounds = composeTestRule.onNodeWithTag("PickerSheet").getUnclippedBoundsInRoot()
        val sheetWidth = sheetBounds.right - sheetBounds.left
        val sheetHeight = sheetBounds.bottom - sheetBounds.top

        val expectedWidth = availableWidth * 0.9f
        val expectedHeight = availableHeight * 0.9f

        assertThat(sheetWidth.value).isWithin(1f).of(expectedWidth.value)
        assertThat(sheetHeight.value).isWithin(1f).of(expectedHeight.value)
    }

    @Test
    fun swipeUpOnContent_scrollsListAndDoesNotDismissSheet() {
        var dismissCalled = false

        withPickerLayout(isDesktop = false, onDismiss = { dismissCalled = true }) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("ScrollableContent"),
            ) {
                items(100) { index ->
                    Text("Item $index", modifier = Modifier.testTag("Item_$index"))
                }
            }
        }

        composeTestRule.waitForIdle()

        // Perform a swipe up directly on the content area
        composeTestRule.onNodeWithTag("ScrollableContent").performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()

        // The sheet should NOT be dismissed because the gesture is consumed/isolated
        assertThat(dismissCalled).isFalse()

        // Verify that the list actually scrolled
        composeTestRule.onNodeWithTag("Item_0").assertIsNotDisplayed()
    }

    /**
     * Helper to set up the [PickerLayout] with specific [AdaptiveProperties].
     *
     * It wraps the content in [BoxWithConstraints] to provide realistic window size class mapping.
     */
    private fun withPickerLayout(
        isDesktop: Boolean,
        onDismiss: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        composeTestRule.setContent {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().testTag("Screen")) {
                val adaptiveProperties =
                    AdaptiveProperties(
                        WindowSizeClass.calculateFromSize(DpSize(maxWidth, maxHeight)),
                        isDesktop = isDesktop,
                    )

                CompositionLocalProvider(LocalAdaptiveProperties provides adaptiveProperties) {
                    PickerLayout(onDismiss = onDismiss, content = content)
                }
            }
        }
    }
}
