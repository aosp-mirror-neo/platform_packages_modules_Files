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

package com.android.filesapp.clients.plugins.userswitch.ui

import android.content.Context
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.tests.HiltTestActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class UserSwitchActionButtonTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    private val myHandle = UserHandle.of(Process.myUserHandle().identifier)
    private val otherHandle = UserHandle.of(myHandle.identifier + 1)

    private val personalProfile = UserProfile(myHandle, R.string.profile_label_personal)
    private val workProfile = UserProfile(otherHandle, R.string.profile_label_work)

    @Test
    fun activeProfile_showsWithActiveLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val contentDescription =
            context.getString(R.string.user_profile_switcher_content_description)

        composeTestRule.setContent {
            UserSwitchActionButton(
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile, workProfile),
                onProfileSelected = {},
            )
        }

        // Open menu
        composeTestRule.onNodeWithContentDescription(contentDescription).performClick()

        // Verify Personal is (Active)
        val personalLabel = context.getString(R.string.profile_label_personal)
        val activeLabel = context.getString(R.string.active_profile_label, personalLabel)

        composeTestRule.onNodeWithText(activeLabel).assertExists()

        // Verify Work is not (Active)
        val workLabel = context.getString(R.string.profile_label_work)
        composeTestRule.onNodeWithText(workLabel).assertExists()
    }

    @Test
    fun clickProfile_callsChangeProfile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val contentDescription =
            context.getString(R.string.user_profile_switcher_content_description)
        val onProfileSelected = mock<(UserProfile) -> Unit>()

        composeTestRule.setContent {
            UserSwitchActionButton(
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile, workProfile),
                onProfileSelected = onProfileSelected,
            )
        }

        // Open menu
        composeTestRule.onNodeWithContentDescription(contentDescription).performClick()

        // Click Work profile
        val workLabel = context.getString(R.string.profile_label_work)
        composeTestRule.onNodeWithText(workLabel).performClick()

        // Verify callback was called
        verify(onProfileSelected).invoke(workProfile)
    }

    @Test
    fun singleProfile_hidesButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val contentDescription =
            context.getString(R.string.user_profile_switcher_content_description)

        composeTestRule.setContent {
            UserSwitchActionButton(
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile),
                onProfileSelected = {},
            )
        }

        composeTestRule.onNodeWithContentDescription(contentDescription).assertDoesNotExist()
    }
}
