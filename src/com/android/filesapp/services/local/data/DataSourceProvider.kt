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

package com.android.filesapp.services.local.data

import android.content.Context
import android.os.UserHandle
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.services.local.ServiceCoroutineScope
import com.android.filesapp.services.local.documents.DocumentsDataSource
import com.android.filesapp.services.local.documents.PackageMonitor
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.extensions.runInUserContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * A provider responsible for discovering and creating all available [DataSource]s for a given user.
 */
interface DataSourceProvider {
    /**
     * Discovers and creates all available [DataSource]s for the given [UserHandle].
     *
     * @param userHandle The context identifying the user to discover sources for.
     * @return A map of source names to their corresponding [DataSource] implementations.
     */
    fun createDataSources(userHandle: UserHandle): Map<DataSourceName, DataSource>
}

/** The default implementation of [DataSourceProvider] that adds local filesystem storage. */
class DefaultDataSourceProvider
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val observationManager: ObservationManager,
    private val packageMonitor: PackageMonitor,
    @param:ServiceCoroutineScope private val serviceScope: CoroutineScope,
    @param:Background val backgroundDispatcher: CoroutineDispatcher,
) : DataSourceProvider {

    override fun createDataSources(userHandle: UserHandle): Map<DataSourceName, DataSource> {

        val sources = mutableMapOf<DataSourceName, DataSource>()

        // Switch to the correct user context before building data sources
        context.runInUserContext(userHandle) { userCtx ->
            val fileSystemDataSource =
                FileSystemDataSource(
                    userCtx,
                    userHandle,
                    observationManager,
                    serviceScope,
                    backgroundDispatcher,
                )
            sources[fileSystemDataSource.sourceName] = fileSystemDataSource
            val documentsDataSource =
                DocumentsDataSource(
                    userCtx,
                    userHandle,
                    packageMonitor,
                    serviceScope,
                    backgroundDispatcher,
                )
            sources[documentsDataSource.sourceName] = documentsDataSource
        }

        return sources
    }
}
