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

package com.android.filesapp.shared.navigation

/**
 * Defines stable navigable routes within the application. This acts as a contract between plugins
 * by centralizing paths here, plugins can discover and navigate to routes advertised by others
 * (e.g., a roots plugin navigating to a specific directory) without relying on hardcoded strings.
 */
enum class Route(val path: String) {
    HOME("home"),
    DIRECTORY("directory"),
    RECENTS("recents"),
}
