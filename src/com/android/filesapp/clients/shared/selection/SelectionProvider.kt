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

package com.android.filesapp.clients.shared.selection

import androidx.compose.runtime.staticCompositionLocalOf
import com.android.filesapp.shared.Item

/**
 * CompositionLocal for [Selection].
 *
 * This value is constructed by Hilt (scoped to [ActivityRetainedComponent]) and injected into the
 * [MainActivity], then passed through to the Compose tree via this CompositionLocal.
 *
 * Since the [Selection] is a singleton that survives the Activity lifetime (including configuration
 * changes), it is safe and efficient to use [staticCompositionLocalOf], which avoids the overhead
 * of tracking individual reads for recomposition.
 */
val LocalSelection = staticCompositionLocalOf<Selection<Item>> { error("No Selection provided") }
