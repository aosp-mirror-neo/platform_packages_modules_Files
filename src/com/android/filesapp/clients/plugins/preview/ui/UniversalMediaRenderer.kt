/*
 * Copyright (C) 2026 The Android Open Source Project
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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.filesapp.shared.File
import com.android.filesapp.shared.isAudio
import com.android.filesapp.shared.isImage
import com.android.filesapp.shared.isPdf
import com.android.filesapp.shared.isVideo

/**
 * Orchestrates media rendering for a [File].
 *
 * Routes the [File] to the appropriate specialized media renderer based on its MIME type.
 *
 * @param file The [File] to render.
 */
@Composable
fun UniversalMediaRenderer(file: File, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (file.capabilities.openable != null) {
            val mimeType = file.mimeType
            when {
                mimeType.isImage() -> {
                    ImagePreview(file = file)
                }
                mimeType.isVideo() -> {
                    // TODO: Implement Media3 video playback using openable.
                    UnsupportedPreview(file = file)
                }
                mimeType.isAudio() -> {
                    // TODO: Implement Media3 audio playback using openable.
                    UnsupportedPreview(file = file)
                }
                mimeType.isPdf() -> {
                    // TODO: Implement PDF rendering using openable.
                    UnsupportedPreview(file = file)
                }
                else -> {
                    UnsupportedPreview(file = file)
                }
            }
        } else {
            UnsupportedPreview(file = file)
        }
    }
}
