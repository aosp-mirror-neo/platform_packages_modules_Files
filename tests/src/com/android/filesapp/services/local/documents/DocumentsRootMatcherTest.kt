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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.RootCategory
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentsRootMatcherTest {

    @Test
    fun match_mediaDocumentsProviderRoots() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_IMAGES,
                )
            )
            .isEqualTo(RootCategory.Images)

        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_VIDEOS,
                )
            )
            .isEqualTo(RootCategory.Video)

        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_AUDIO,
                )
            )
            .isEqualTo(RootCategory.Audio)

        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_DOCUMENTS,
                )
            )
            .isEqualTo(RootCategory.Documents)

        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MEDIA,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_FILES,
                )
            )
            .isEqualTo(RootCategory.Files)
    }

    @Test
    fun match_downloadsProviderRoot() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_DOWNLOADS,
                    rootId = "downloads",
                )
            )
            .isEqualTo(RootCategory.Downloads)
    }

    @Test
    fun match_externalStorageProviderRoots() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_STORAGE,
                    rootId = WellKnownDocumentsProviders.ROOT_ID_DEVICE,
                )
            )
            .isEqualTo(RootCategory.Local)

        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_STORAGE,
                    rootId = "secondary",
                    isLocalOnly = true,
                )
            )
            .isEqualTo(RootCategory.Sd)
    }

    @Test
    fun match_mtpProviderRoot() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_MTP,
                    rootId = "mtp_root",
                )
            )
            .isEqualTo(RootCategory.Mtp)
    }

    @Test
    fun match_vmProviderRoot() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = WellKnownDocumentsProviders.AUTHORITY_VM,
                    rootId = "vm_root",
                )
            )
            .isEqualTo(RootCategory.LinuxVm)
    }

    @Test
    fun match_unknownProvider_defaultsToOtherOrSdIfLocalOnly() {
        assertThat(
                matchDocumentsRootCategory(
                    authority = "com.example.cloud.documents",
                    rootId = "cloud_root",
                    isLocalOnly = false,
                )
            )
            .isEqualTo(RootCategory.Other)

        assertThat(
                matchDocumentsRootCategory(
                    authority = "com.example.local.documents",
                    rootId = "local_root",
                    isLocalOnly = true,
                )
            )
            .isEqualTo(RootCategory.Sd)
    }
}
