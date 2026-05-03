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

/**
 * A snapshot of the set of available document provider authorities, with a version per authority to
 * diff between sets.
 */
class AuthoritySet(val authorityVersion: Map<AuthorityId, Int> = mapOf()) {
    data class Diff(
        val added: Set<AuthorityId> = emptySet(),
        val changed: Set<AuthorityId> = emptySet(),
        val removed: Set<AuthorityId> = emptySet(),
    )

    /** Creates a new snapshot with authorities added/changed. */
    fun authoritiesUpdated(authorities: List<AuthorityId>): AuthoritySet {
        val updatedVersions = authorityVersion.toMutableMap()
        for (authority in authorities) {
            updatedVersions[authority] = (updatedVersions[authority] ?: 0) + 1
        }
        return AuthoritySet(updatedVersions)
    }

    /**
     * Creates a new snapshot for a package update, adding/changing authorities and removing stale
     * ones.
     */
    fun packageUpdated(updatedPackageName: String, authorities: List<AuthorityId>): AuthoritySet {
        val updatedVersions = authorityVersion.toMutableMap()
        val newSet = authorities.toSet()
        updatedVersions.keys.removeAll { it.packageName == updatedPackageName && it !in newSet }
        for (authority in authorities) {
            updatedVersions[authority] = (updatedVersions[authority] ?: 0) + 1
        }
        return AuthoritySet(updatedVersions)
    }

    /** Creates a new snapshot with all authorities of a package removed. */
    fun packageRemoved(removedPackageName: String): AuthoritySet {
        val updatedVersions = authorityVersion.filter { it.key.packageName != removedPackageName }
        return AuthoritySet(updatedVersions)
    }

    /** Computes the difference between the current set and a [previous] one. */
    fun diff(previous: AuthoritySet): Diff {
        val oldSet = previous.authorityVersion.keys.toSet()
        val newSet = authorityVersion.keys.toSet()
        return Diff(
            added = newSet - oldSet,
            changed =
                newSet
                    .intersect(oldSet)
                    .filter { key -> authorityVersion[key]!! > previous.authorityVersion[key]!! }
                    .toSet(),
            removed = oldSet - newSet,
        )
    }

    override fun toString() = authorityVersion.toString()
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
