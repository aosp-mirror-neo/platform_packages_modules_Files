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
package com.android.filesapp.services.local.documents

import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.provider.DocumentsContract
import android.util.Log
import com.android.filesapp.services.local.ObservationManager
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.VersionedMap
import com.android.filesapp.shared.extensions.runInUserContext
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

data class AuthorityId(val packageName: String, val authorityName: String)

typealias AuthoritySet = VersionedMap<AuthorityId, Unit>

/** Creates a new snapshot with authorities added/changed. */
fun AuthoritySet.authoritiesUpdated(authorities: List<AuthorityId>): AuthoritySet {
    return updated(authorities.map { Pair(it, Unit) })
}

/**
 * Creates a new snapshot for a package update, adding/changing authorities and removing stale ones.
 */
fun AuthoritySet.packageUpdated(
    updatedPackageName: String,
    authorities: List<AuthorityId>,
): AuthoritySet {
    val updatedVersions = items.toMutableMap()
    val newSet = authorities.toSet()
    updatedVersions.keys.removeAll { it.packageName == updatedPackageName && it !in newSet }
    for (authority in authorities) {
        val current = updatedVersions[authority]
        val nextVersion = (current?.version ?: 0) + 1
        updatedVersions[authority] = VersionedMap.Value(Unit, nextVersion)
    }
    return VersionedMap(updatedVersions)
}

/** Creates a new snapshot with all authorities of a package removed. */
fun AuthoritySet.packageRemoved(removedPackageName: String): AuthoritySet {
    return removed { it.packageName == removedPackageName }
}

@ServiceScoped
class PackageMonitor
@Inject
constructor(
    @ApplicationContext private val context: Context,
    @param:Background val backgroundDispatcher: CoroutineDispatcher,
    private val observationManager: ObservationManager,
) {
    companion object {
        const val TAG = "PackageMonitor"
    }

    fun observeDocumentsProviderAuthorities(userHandle: UserHandle): Flow<AuthoritySet> =
        channelFlow {
                var authoritySet = AuthoritySet()

                // Initial snapshot.
                authoritySet =
                    authoritySet.authoritiesUpdated(
                        loadDocumentsProviderAuthorities(userHandle, /* forPackage= */ null)
                    )
                send(authoritySet)

                // TODO(b/505174337): Fix the race between broadcast subscription and query.
                observationManager
                    .observeBroadcast(userHandle, ObservationManager.BroadcastType.PackageChanges)
                    .collect { event ->
                        val intent = event.asIntent()
                        val updatedPackage = intent.data?.schemeSpecificPart ?: return@collect
                        when (intent.action) {
                            Intent.ACTION_PACKAGE_ADDED,
                            Intent.ACTION_PACKAGE_CHANGED,
                            Intent.ACTION_PACKAGE_DATA_CLEARED -> {
                                val updated =
                                    loadDocumentsProviderAuthorities(userHandle, updatedPackage)
                                authoritySet = authoritySet.packageUpdated(updatedPackage, updated)
                                send(authoritySet)
                            }
                            Intent.ACTION_PACKAGE_REMOVED -> {
                                authoritySet = authoritySet.packageRemoved(updatedPackage)
                                send(authoritySet)
                            }
                        }
                    }
            }
            .conflate()

    private suspend fun loadDocumentsProviderAuthorities(
        userHandle: UserHandle,
        forPackage: String?,
    ): List<AuthorityId> =
        withContext(backgroundDispatcher) {
            val intent =
                Intent(DocumentsContract.PROVIDER_INTERFACE).apply {
                    forPackage?.let { setPackage(it) }
                }
            context
                .runInUserContext(userHandle) { userCtx ->
                    userCtx.packageManager
                        .queryIntentContentProviders(intent, 0)
                        .mapNotNull { it.providerInfo }
                        .map { AuthorityId(it.packageName, it.authority) }
                }
                .onFailure { e -> Log.e(TAG, "failed to query packages", e) }
                .getOrDefault(emptyList())
        }
}
