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

package com.android.filesapp.clients.shared.ui

import android.content.ContextWrapper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.tests.FilesAppTestModule
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltViewModel class TestViewModel @Inject constructor() : ViewModel()

@HiltViewModel class OtherTestViewModel @Inject constructor() : ViewModel()

/** Tests for [obtainViewModel] to ensure correct scoping and context handling. */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class ViewModelHelpersTest {

    @Module @InstallIn(SingletonComponent::class) class TestModule : FilesAppTestModule()

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun obtainViewModel_scopesToActivity_evenInsideNavHost() {
        var activityViewModel: TestViewModel? = null
        var navHostViewModel: TestViewModel? = null

        composeTestRule.setContent {
            activityViewModel = obtainViewModel<TestViewModel>()

            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "start") {
                composable("start") { navHostViewModel = obtainViewModel<TestViewModel>() }
            }
        }

        composeTestRule.waitForIdle()

        assertThat(activityViewModel).isNotNull()
        assertThat(activityViewModel).isSameInstanceAs(navHostViewModel)
    }

    @Test
    fun obtainViewModel_findsActivity_throughContextWrapper() {
        var activityViewModel: TestViewModel? = null
        var wrappedViewModel: TestViewModel? = null

        composeTestRule.setContent {
            activityViewModel = obtainViewModel<TestViewModel>()

            val wrappedContext = ContextWrapper(LocalContext.current)
            CompositionLocalProvider(LocalContext provides wrappedContext) {
                wrappedViewModel = obtainViewModel<TestViewModel>()
            }
        }

        composeTestRule.waitForIdle()

        assertThat(activityViewModel).isNotNull()
        assertThat(wrappedViewModel).isSameInstanceAs(activityViewModel)
    }

    @Test
    fun obtainViewModel_returnsDifferentInstances_forDifferentViewModels() {
        var viewModelA: TestViewModel? = null
        var viewModelB: OtherTestViewModel? = null

        composeTestRule.setContent {
            viewModelA = obtainViewModel<TestViewModel>()
            viewModelB = obtainViewModel<OtherTestViewModel>()
        }

        composeTestRule.waitForIdle()

        assertThat(viewModelA).isNotNull()
        assertThat(viewModelB).isNotNull()
        assertThat(viewModelA as ViewModel).isNotEqualTo(viewModelB as ViewModel)
    }
}
