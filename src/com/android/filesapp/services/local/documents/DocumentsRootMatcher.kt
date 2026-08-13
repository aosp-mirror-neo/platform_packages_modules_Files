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

package com.android.filesapp.services.local.documents

import com.android.filesapp.shared.RootCategory

/** Defines authorities and root IDs for well-known system [android.provider.DocumentsProvider]s. */
object WellKnownDocumentsProviders {
    // ExternalStorageProvider.
    const val AUTHORITY_STORAGE = "com.android.externalstorage.documents"
    const val ROOT_ID_DEVICE = "primary"

    // DownloadStorageProvider.
    const val AUTHORITY_DOWNLOADS = "com.android.providers.downloads.documents"

    // MediaDocumentsProvider.
    const val AUTHORITY_MEDIA = "com.android.providers.media.documents"
    const val ROOT_ID_IMAGES = "images_root"
    const val ROOT_ID_VIDEOS = "videos_root"
    const val ROOT_ID_AUDIO = "audio_root"
    const val ROOT_ID_DOCUMENTS = "documents_root"
    const val ROOT_ID_FILES = "files_root"

    // MtpDocumentsProvider.
    const val AUTHORITY_MTP = "com.android.mtp.documents"

    // GuestDocumentsProvider.
    const val AUTHORITY_VM = "com.android.virtualization.terminal.guestdocuments"
}

/**
 * Matches known system [android.provider.DocumentsProvider] authorities and root IDs to their
 * semantic [RootCategory].
 *
 * @param authority The authority of the DocumentsProvider.
 * @param rootId The optional root ID from the DocumentsProvider.
 * @param isLocalOnly Whether the root defines
 *   [android.provider.DocumentsContract.Root.FLAG_LOCAL_ONLY].
 * @return The resolved [RootCategory].
 */
fun matchDocumentsRootCategory(
    authority: String?,
    rootId: String?,
    isLocalOnly: Boolean = false,
): RootCategory =
    when {
        // MediaDocumentsProvider roots.
        authority == WellKnownDocumentsProviders.AUTHORITY_MEDIA -> {
            when (rootId) {
                WellKnownDocumentsProviders.ROOT_ID_IMAGES -> RootCategory.Images
                WellKnownDocumentsProviders.ROOT_ID_VIDEOS -> RootCategory.Video
                WellKnownDocumentsProviders.ROOT_ID_AUDIO -> RootCategory.Audio
                WellKnownDocumentsProviders.ROOT_ID_DOCUMENTS -> RootCategory.Documents
                WellKnownDocumentsProviders.ROOT_ID_FILES -> RootCategory.Files
                else -> RootCategory.Other
            }
        }
        // DownloadStorageProvider roots.
        authority == WellKnownDocumentsProviders.AUTHORITY_DOWNLOADS -> RootCategory.Downloads
        // ExternalStorageProvider roots.
        authority == WellKnownDocumentsProviders.AUTHORITY_STORAGE -> {
            if (rootId == WellKnownDocumentsProviders.ROOT_ID_DEVICE) {
                RootCategory.Local
            } else if (isLocalOnly) {
                RootCategory.Sd
            } else {
                RootCategory.Other
            }
        }
        // MtpDocumentsProvider roots.
        authority == WellKnownDocumentsProviders.AUTHORITY_MTP -> RootCategory.Mtp
        // GuestDocumentsProvider roots.
        authority == WellKnownDocumentsProviders.AUTHORITY_VM -> RootCategory.LinuxVm
        isLocalOnly -> RootCategory.Sd
        else -> RootCategory.Other
    }
