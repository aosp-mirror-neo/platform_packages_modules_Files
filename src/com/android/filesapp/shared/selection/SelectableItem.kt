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

package com.android.filesapp.shared.selection

/**
 * The standard data structure for selectable content in the Files app. Designed to wrap various
 * file types or metadata into a uniform selectable object.
 *
 * TODO(b/466858418): This needs to have some ID to enforce uniqueness in the selection set, the
 *   [displayName] is not currently sufficient to guarantee this.
 */
data class SelectableItem(val displayName: String)
