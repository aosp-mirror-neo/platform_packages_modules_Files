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

package com.android.filesapp.clients.shared.user

import android.os.UserHandle
import androidx.annotation.StringRes

/**
 * Represents a user profile in the system.
 *
 * @property handle The underlying [UserHandle] for this profile.
 * @property labelRes The localized string resource for this profile's label. If 0, [systemLabel]
 *   should be used instead.
 * @property systemLabel A dynamic label provided by the system (e.g., for custom profiles).
 */
data class UserProfile(
    val handle: UserHandle,
    @StringRes val labelRes: Int = 0,
    val systemLabel: String? = null,
    val isQuietMode: Boolean = false,
)

/** Represents the outcome of a profile switch action. */
enum class ProfileSwitchOutcome {
    /** The profile switch was successful. */
    SUCCESS,
    /** The profile switch was blocked because cross-profile access is not allowed. */
    CROSS_PROFILE_NOT_ALLOWED,
}

/**
 * Represents the current state of user profiles in the application.
 *
 * @property activeProfile The currently active user profile.
 * @property allProfiles The list of all available user profiles.
 */
data class UserProfileState(val activeProfile: UserProfile, val allProfiles: List<UserProfile>)
