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

package com.android.filesapp.clients.core

import com.android.filesapp.clients.core.configuration.SessionResultDeferred
import com.android.filesapp.clients.core.configuration.SessionResultImpl
import com.android.filesapp.clients.core.launcher.ItemLauncherImpl
import com.android.filesapp.clients.core.localservice.LocalServiceForActiveUserConnectorImpl
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent

/**
 * Bridges the gap between the public shared interfaces and their private core implementations.
 *
 * This module is complementary to the [com.android.filesapp.clients.shared.ActivityModule] which
 * provides similarly scoped injectables to the app. The only difference is the implementations that
 * live in this module are private but the interfaces live within shared.
 *
 * Plugins which @Inject the shared interface [SessionResult] can do so because the build target
 * FilesAppShared is available to all plugins, whilst the
 * [com.android.filesapp.clients.MainActivity] has access to the internally available
 * [SessionResultDeferred] to listen to the result. This segregation ensures plugins can't listen
 * for results but can only act, whilst the build rules isolation keeps the internal implementation
 * unavailable at compile time.
 */
@Module
@InstallIn(ActivityRetainedComponent::class)
abstract class ActivityCoreModule {
    @Binds abstract fun bindSessionResult(impl: SessionResultImpl): SessionResult

    @Binds abstract fun bindSessionResultDeferred(impl: SessionResultImpl): SessionResultDeferred

    @Binds abstract fun bindItemLauncher(impl: ItemLauncherImpl): ItemLauncher

    @Binds
    abstract fun bindLocalServiceForActiveUserConnector(
        impl: LocalServiceForActiveUserConnectorImpl
    ): LocalServiceForActiveUserConnector
}
