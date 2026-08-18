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

package com.android.filesapp.services.local.database

import android.os.UserHandle
import com.android.filesapp.shared.ItemId

/** Strongly-typed identity of a local files query. */
sealed interface QueryKey {
    /** The full database key string, including user prefix. */
    val databaseKey: String

    /** The user handle this query is executed for. */
    val userHandle: UserHandle

    /** Query for the children of a specific folder. */
    data class Children(override val userHandle: UserHandle, val parentItemId: ItemId) : QueryKey {
        override val databaseKey: String =
            "u${userHandle.identifier}:children:${parentItemId.source.value}:${parentItemId.internalId}"
    }

    /** Query for global recent files of a user across all data sources. */
    data class Recents(override val userHandle: UserHandle) : QueryKey {
        override val databaseKey: String = "u${userHandle.identifier}:recents"
    }

    /** Query for files matching a search term for a user across all data sources. */
    data class Search(override val userHandle: UserHandle, val queryText: String) : QueryKey {
        override val databaseKey: String = "u${userHandle.identifier}:search:$queryText"
    }

    /** Query for files matching a search term scoped to a directory. */
    data class ScopedSearch(
        override val userHandle: UserHandle,
        val parentItemId: ItemId,
        val queryText: String,
    ) : QueryKey {
        override val databaseKey: String =
            "u${userHandle.identifier}:scopedSearch:${parentItemId.source.value}:${parentItemId.internalId}:$queryText"
    }
}

/** Describes a query and its configurations (like caching). */
data class QueryDescriptor(val key: QueryKey) {

    /** The database key string, including the user prefix. */
    val queryKey: String
        get() = key.databaseKey

    val userHandle: UserHandle
        get() = key.userHandle

    companion object {
        fun forFolder(itemId: ItemId): QueryDescriptor =
            QueryDescriptor(QueryKey.Children(UserHandle.of(itemId.userId), itemId))

        fun forRecents(userHandle: UserHandle): QueryDescriptor =
            QueryDescriptor(QueryKey.Recents(userHandle))

        fun forSearch(userHandle: UserHandle, term: String): QueryDescriptor =
            QueryDescriptor(QueryKey.Search(userHandle, term))

        fun forScopedSearch(itemId: ItemId, term: String): QueryDescriptor =
            QueryDescriptor(QueryKey.ScopedSearch(UserHandle.of(itemId.userId), itemId, term))
    }
}
