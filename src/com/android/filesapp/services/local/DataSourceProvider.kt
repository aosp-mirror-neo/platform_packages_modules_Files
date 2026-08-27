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

package com.android.filesapp.services.local

import android.content.Context
import android.os.UserHandle
import com.android.filesapp.services.local.documents.AuthoritySet
import com.android.filesapp.services.local.documents.DocumentsAuthority
import com.android.filesapp.services.local.documents.PackageMonitor
import com.android.filesapp.services.local.localstorage.LocalStorageDataSource
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.VersionedMap
import com.android.filesapp.shared.extensions.runInUserContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * A provider responsible for discovering and creating all available [DataSource]s for a given user.
 */
interface DataSourceProvider {
    /**
     * Discovers and creates all available [DataSource]s for the given [UserHandle].
     *
     * @param userHandle The context identifying the user to discover sources for.
     * @return A flow of events indicating data source availability.
     */
    fun observeDataSources(userHandle: UserHandle): Flow<VersionedMap<DataSourceName, DataSource>>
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
    private val pagedQueryManager: PagedQueryManager,
    private val serviceSessionContext: ServiceSessionContext,
) : DataSourceProvider {

    /** Stores all the discovered [DataSource]s for a [UserHandle]. */
    private val userHandleDataSources =
        SharedFlowMap<UserHandle, VersionedMap<DataSourceName, DataSource>>(serviceScope, 5.seconds)

    override fun observeDataSources(
        userHandle: UserHandle
    ): Flow<VersionedMap<DataSourceName, DataSource>> {
        return userHandleDataSources.getOrCreateStateFlow(userHandle, VersionedMap()) {
            flow {
                // Switch to the correct user context before building data sources
                context.runInUserContext(userHandle) { userContext ->
                    val fs =
                        LocalStorageDataSource(
                            userContext,
                            userHandle,
                            observationManager,
                            serviceScope,
                            backgroundDispatcher,
                            pagedQueryManager,
                        )
                    // Start with a singular filesystem data source that does not change.
                    var dataSources: VersionedMap<DataSourceName, DataSource> =
                        VersionedMap.of(fs.sourceName to fs)
                    emit(dataSources)

                    // Continuously monitor DocumentsProvider authorities.
                    var documentsAuthorities = AuthoritySet()
                    packageMonitor.observeDocumentsProviderAuthorities(userHandle).collect {
                        newAuthorities ->
                        val diff = newAuthorities.diff(documentsAuthorities)
                        documentsAuthorities = newAuthorities
                        val updatedSources =
                            (diff.added + diff.changed).map { authorityId ->
                                val sourceName = DocumentsAuthority.createSourceName(authorityId)
                                val source =
                                    DocumentsAuthority(
                                        userContext,
                                        userHandle,
                                        sourceName,
                                        authorityId,
                                        serviceScope,
                                        backgroundDispatcher,
                                        pagedQueryManager,
                                        serviceSessionContext,
                                    )
                                Pair(sourceName, source)
                            }
                        dataSources =
                            dataSources.updated(updatedSources).removed {
                                it in diff.removed.map(DocumentsAuthority::createSourceName)
                            }
                        emit(dataSources)
                    }
                }
            }
        }
    }
}
