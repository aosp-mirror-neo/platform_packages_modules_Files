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
import com.android.filesapp.clients.shared.user.UserProfile.DisabledReason
import com.android.filesapp.clients.shared.user.UserProfile.ProfileType

/**
 * Represents a user profile in the system.
 *
 * @property handle The underlying [UserHandle] for this profile.
 * @property profileType The type of user profile.
 * @property labelRes The localized string resource for this profile's label. If 0, [systemLabel]
 *   should be used instead.
 * @property systemLabel A dynamic label provided by the system (e.g., for custom profiles).
 * @property isQuietMode Whether the profile is currently in quiet mode.
 * @property disabledReasons Reasons why this profile cannot be switched to.
 */
data class UserProfile(
    val handle: UserHandle,
    @StringRes val labelRes: Int = 0,
    val profileType: ProfileType = ProfileType.Personal,
    val systemLabel: String? = null,
    val isQuietMode: Boolean = false,
    val disabledReasons: Set<DisabledReason> = emptySet(),
) {
    /** Indicates if the profile is enabled for use. */
    val enabled = disabledReasons.isEmpty()

    /** The type of user profile. */
    enum class ProfileType {
        Personal,
        Work,
        PrivateSpace,
        Unknown,
    }

    /**
     * Why a particular profile cannot be enabled. (For determining specific error messages and
     * priority of messages)
     */
    enum class DisabledReason {
        UnknownProfile,
        CrossProfileNotAllowed,
        QuietMode,
    }
}

/** Represents the outcome of a profile switch action. */
sealed class ProfileSwitchOutcome {
    /** The profile switch was successful. */
    data object Success : ProfileSwitchOutcome()

    /** The profile switch was blocked. */
    data class Failure(val reasons: Set<DisabledReason>) : ProfileSwitchOutcome()
}

/**
 * Represents the current state of user profiles in the application.
 *
 * @property activeProfile The currently active user profile.
 * @property allProfiles The list of all available user profiles.
 */
data class UserProfileState(val activeProfile: UserProfile, val allProfiles: List<UserProfile>)
