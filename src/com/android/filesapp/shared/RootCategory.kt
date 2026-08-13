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

package com.android.filesapp.shared

/**
 * Defines the semantic category of a storage root.
 *
 * This provides a datasource-agnostic signal indicating the type of storage represented by a root.
 * Frontends are responsible for mapping categories to visual priorities and presentation styles.
 */
enum class RootCategory {
    /** Recents shortcut/root. */
    Recents,

    /** Home screen shortcut/root. */
    HomeScreen,

    /** Images media library root. */
    Images,

    /** Videos media library root. */
    Video,

    /** Audio media library root. */
    Audio,

    /** Documents media library root. */
    Documents,

    /** Standard download storage directory. */
    Downloads,

    /** Screenshots media root. */
    Screenshots,

    /** Primary internal device storage. */
    Local,

    /** Linux VM storage root. */
    LinuxVm,

    /** MTP storage device root. */
    Mtp,

    /** SD card removable storage root. */
    Sd,

    /** USB drive removable storage root. */
    Usb,

    /** Trash bin root. */
    Trash,

    /** System files root. */
    Files,

    /** Third-party application and cloud storage providers. */
    Other,

    /** Roots that should be hidden from the sidebar roots list. */
    Hidden,
}
