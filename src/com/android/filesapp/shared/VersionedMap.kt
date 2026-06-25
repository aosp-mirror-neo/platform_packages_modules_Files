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
package com.android.filesapp.shared

/**
 * A map of keys to versioned values, allowing to diff between different snapshots, including
 * changed values.
 */
open class VersionedMap<K, V>(val items: Map<K, Value<V>> = mapOf()) : AbstractMap<K, V>() {

    companion object {
        fun <K, V> of(vararg items: Pair<K, V>) =
            VersionedMap(items.associate { (k, v) -> Pair(k, Value(v, 1)) })
    }

    private class Entry<K, V>(override val key: K, override val value: V) : Map.Entry<K, V>

    override val entries: Set<Map.Entry<K, V>> by lazy {
        items.entries.map { Entry(it.key, it.value.item) }.toSet()
    }

    override val size: Int
        get() = items.size

    override val keys: Set<K>
        get() = items.keys

    override fun containsKey(key: K): Boolean {
        return items.containsKey(key)
    }

    override fun get(key: K): V? {
        return items[key]?.item
    }

    /** A wrapper for an item that associates it with a version. */
    data class Value<T>(val item: T, val version: Int)

    data class Diff<K>(
        val added: Set<K> = emptySet(),
        val changed: Set<K> = emptySet(),
        val removed: Set<K> = emptySet(),
    )

    /** Computes the difference between the current map and a [previous] one. */
    fun diff(previous: VersionedMap<K, V>): Diff<K> {
        val oldSet = previous.items.keys
        val newSet = items.keys
        return Diff(
            added = newSet - oldSet,
            changed =
                newSet
                    .intersect(oldSet)
                    .filter { key -> items[key]!!.version > previous.items[key]!!.version }
                    .toSet(),
            removed = oldSet - newSet,
        )
    }

    /** Creates a new map with the specified items updated. */
    fun updated(vararg itemsToUpdate: Pair<K, V>): VersionedMap<K, V> {
        return updated(itemsToUpdate.toList())
    }

    fun updated(itemsToUpdate: Iterable<Pair<K, V>>): VersionedMap<K, V> {
        val updatedItems = items.toMutableMap()
        for ((k, v) in itemsToUpdate) {
            val nextVersion = (updatedItems[k]?.version ?: 0) + 1
            updatedItems[k] = Value(v, nextVersion)
        }
        return VersionedMap(updatedItems)
    }

    /** Creates a new map with items removed that match the [predicate]. */
    fun removed(predicate: (K) -> Boolean): VersionedMap<K, V> {
        return VersionedMap(items.filterKeys { !predicate(it) })
    }

    override fun toString() = items.toString()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VersionedMap<*, *>) return false
        return items == other.items
    }

    override fun hashCode(): Int {
        return items.hashCode()
    }
}
