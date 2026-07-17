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

package com.android.filesapp.providers.local

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class StorageVolumeTracker(private val context: Context) {
    private val cache = ConcurrentHashMap<String, File>()

    init {
        // TODO(b/532460222): Register broadcast receivers for volume changes.
        refresh()
    }

    fun refresh() {
        // TODO(b/535151005): Implement refresh logic.
    }

    fun getRoot(volumeId: String): File? {
        // TODO(b/535150985): Implement getRoot logic.
        return cache[volumeId]
    }
}
