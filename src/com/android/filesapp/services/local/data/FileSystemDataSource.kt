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

package com.android.filesapp.services.local.data

import javax.inject.Singleton
import javax.inject.Inject

/** FileSystemDataSource provides access to the local filesystem using java.io.File APIs. */
@Singleton
class FileSystemDataSource @Inject constructor() {
    companion object {
        const val SOURCE_NAME = "local"
    }
    // TODO: Provide Filesystem
}
