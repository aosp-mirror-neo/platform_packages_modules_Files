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

package com.android.filesapp.services.local.fake

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.LocalServiceBinder

/**
 * An Android [Service] that exposes the [FakeLocalService] implementation.
 *
 * This can be swapped in the AndroidManifest.xml for [LocalBoundService] to facilitate local
 * development and testing without a real backend.
 */
class FakeLocalBoundService : Service() {

    private val localService: LocalService by lazy {
        FakeLocalService(
            fileSystem =
                InMemoryFileSystem(
                    listOf(
                        StaticDirectoryConfig(
                            "Photos",
                            listOf(
                                FakeFileConfig(
                                    "vacation.jpg",
                                    MimeType.File.Type("image", "jpeg"),
                                    1024 * 500,
                                ),
                                FakeFileConfig(
                                    "profile.png",
                                    MimeType.File.Type("image", "png"),
                                    1024 * 200,
                                ),
                                StaticDirectoryConfig(
                                    "2025",
                                    listOf(
                                        FakeFileConfig(
                                            "january.jpg",
                                            MimeType.File.Type("image", "jpeg"),
                                            1024 * 800,
                                        )
                                    ),
                                ),
                            ),
                        ),
                        EndlessDirectoryConfig("Logs"),
                    )
                ),
            docsProvider =
                InMemoryDocumentsProvider(
                    listOf(
                        StaticDirectoryConfig(
                            "Documents",
                            listOf(
                                FakeFileConfig(
                                    "resume.pdf",
                                    MimeType.File.Type("application", "pdf"),
                                    1024 * 100,
                                ),
                                FakeFileConfig(
                                    "budget.xlsx",
                                    MimeType.File.Type("application", "vnd.ms-excel"),
                                    1024 * 300,
                                ),
                            ),
                        )
                    )
                ),
        )
    }

    private val binder = LocalBinder()

    /** Binder class that provides access to the [LocalService] instance. */
    inner class LocalBinder : Binder(), LocalServiceBinder {
        /** Returns the [LocalService] instance associated with this service. */
        override fun getService(): LocalService = localService
    }

    override fun onBind(intent: Intent): IBinder {
        return binder
    }
}
