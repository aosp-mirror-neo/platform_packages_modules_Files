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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties

/**
 * A layout that wraps the application content in an adaptive container when in picker mode.
 *
 * On mobile devices, it leverages the Material 3 [ModalBottomSheet] to provide an idiomatic
 * experience. Dragging and dismissal are strictly restricted to the top handle and scrim to prevent
 * accidental closing when interacting with the application content.
 *
 * On desktop devices, it renders the content within a centered [Dialog] with 5% margins on all
 * sides, allowing the background application to remain partially visible through the scrim.
 *
 * @param onDismiss Callback invoked when the user dismisses the picker.
 * @param content The main application content to be displayed in the layout.
 */
@Composable
fun PickerLayout(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val adaptiveProperties = LocalAdaptiveProperties.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (adaptiveProperties.isDesktop) {
            DesktopPickerLayout(onDismiss, content)
        } else {
            MobilePickerLayout(onDismiss, content)
        }
    }
}

@Composable
private fun DesktopPickerLayout(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().testTag("DialogWindow"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(0.9f).testTag("PickerSheet"),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobilePickerLayout(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // A NestedScrollConnection that consumes all leftover scroll/velocity. This prevents the
    // bottom sheet from intercepting "overflow" scroll events to trigger dismissal.
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = available

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                available
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier =
            Modifier.fillMaxSize()
                .wrapContentHeight(Alignment.Bottom)
                .fillMaxHeight(0.9f)
                .fillMaxWidth()
                .testTag("PickerSheet"),
        sheetState = sheetState,
        dragHandle = {
            Box(Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.padding(vertical = 22.dp).align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Box(Modifier.size(width = 32.dp, height = 4.dp))
                }
            }
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        // We use fillMaxSize() here because the sheet itself is strictly constrained to 90%
        // of the screen height. The nestedScroll modifier consumes vertical
        // gestures to ensure only the drag handle can move the sheet.
        Box(
            modifier =
                Modifier.fillMaxSize().navigationBarsPadding().nestedScroll(nestedScrollConnection)
        ) {
            content()
        }
    }
}
