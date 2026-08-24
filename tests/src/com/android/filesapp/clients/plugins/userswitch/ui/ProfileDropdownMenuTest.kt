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

import android.graphics.Bitmap
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfile.ProfileType
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

/** Unit tests for [ProfileDropdownMenu]. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ProfileDropdownMenuTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    private val myHandle = UserHandle.of(Process.myUserHandle().identifier)
    private val workHandle = UserHandle.of(myHandle.identifier + 1)
    private val privateHandle = UserHandle.of(myHandle.identifier + 2)

    private val personalProfile =
        UserProfile(
            handle = myHandle,
            labelRes = R.string.profile_label_personal,
            profileType = ProfileType.Personal,
        )
    private val workProfile =
        UserProfile(
            handle = workHandle,
            labelRes = R.string.profile_label_work,
            profileType = ProfileType.Work,
        )
    private val privateProfile =
        UserProfile(
            handle = privateHandle,
            labelRes = R.string.profile_label_private_space,
            profileType = ProfileType.PrivateSpace,
        )

    @Test
    fun activeAndInactiveProfiles_renderLabels() {
        composeTestRule.setContent {
            ProfileDropdownMenu(
                expanded = true,
                onDismissRequest = {},
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile, workProfile, privateProfile),
                onProfileSelected = {},
            )
        }

        composeTestRule.onNodeWithStringResId(R.string.profile_label_personal).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.profile_label_work).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.profile_label_private_space).assertExists()
    }

    @Test
    fun clickProfile_callsOnProfileSelectedAndDismiss() {
        val onProfileSelected = mock<(UserProfile) -> Unit>()
        val onDismissRequest = mock<() -> Unit>()

        composeTestRule.setContent {
            ProfileDropdownMenu(
                expanded = true,
                onDismissRequest = onDismissRequest,
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile, workProfile),
                onProfileSelected = onProfileSelected,
            )
        }

        composeTestRule.onNodeWithStringResId(R.string.profile_label_work).performClick()

        verify(onProfileSelected).invoke(workProfile)
        verify(onDismissRequest).invoke()
    }

    @Test
    fun customBadge_rendersWithoutThrowing() {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).asImageBitmap()

        composeTestRule.setContent {
            ProfileDropdownMenu(
                expanded = true,
                onDismissRequest = {},
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile),
                onProfileSelected = {},
                getBadge = { bitmap },
            )
        }

        composeTestRule.onNodeWithStringResId(R.string.profile_label_personal).assertExists()
    }
}
