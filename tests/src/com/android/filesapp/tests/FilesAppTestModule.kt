/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.tests

import android.content.Context
import com.android.filesapp.shared.plugin.PluginManager
import dagger.Module
import dagger.Provides
import dagger.hilt.migration.DisableInstallInCheck
import javax.inject.Singleton
import org.mockito.Mockito.mock

/**
 * A basic Hilt test module that resolves common injected dependencies. Tests can install extend and
 * install this module to customize dependencies on a per test suite basis and avoid a lot of DI
 * setup of classes that may not be used in the test cases.
 *
 * For the purposes of the test case, all of these values are provided as [@Singleton] to ensure
 * that each injector receives the same value.
 *
 * This module does not provide overrides for CoroutineScope bindings, as those should be provided
 * by the test class directly via [@BindValue] and [TestScope]
 *
 * Note: This module is not actually Installed into the Hilt graph. @DisableInstallInCheck prevents
 * this module from being installed, each test will extend & install this module independently.
 */
@Module
@DisableInstallInCheck
abstract class FilesAppTestModule {

    @Singleton
    @Provides
    fun provideTestMockContext(): Context {
        return mock(Context::class.java)
    }

    @Singleton
    @Provides
    fun providePluginManager(): PluginManager {
        return PluginManager(emptyList())
    }
}
