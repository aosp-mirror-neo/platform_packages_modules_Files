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

package com.android.filesapp.clients.shared.glide

import androidx.annotation.ColorInt
import com.android.filesapp.shared.capability.SourceAttributable

/**
 * Wraps a [SourceAttributable] capability with a target tint color for dynamic theme adaptation.
 * [SourceAttributable.getIcon] returns a [ConstantState], and thus we need to create a [Drawable]
 * and tint it to ensure dynamic colours work.
 */
data class ThemedIconModel(val capability: SourceAttributable, @ColorInt val tintColor: Int? = null)
