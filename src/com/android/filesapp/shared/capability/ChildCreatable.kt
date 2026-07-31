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

package com.android.filesapp.shared.capability

import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType

/**
 * Capability indicating that an item (like a Directory or Root) supports creating new children
 * (files or directories) within it.
 */
fun interface ChildCreatable {
    /**
     * Creates a new file or directory within this item.
     *
     * @param displayName The desired display name for the new item.
     * @param mimeType The strongly-typed MIME type of the new item.
     * @return The resulting [Item] upon successful creation.
     */
    suspend fun create(displayName: String, mimeType: MimeType): Result<Item>
}
