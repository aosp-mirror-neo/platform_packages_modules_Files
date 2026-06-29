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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class VersionedMapTest {
    @Test
    fun testDiff_emptyToEmpty() {
        assertDiff(
            testMapOf().diff(testMapOf())
            // No diff
        )
    }

    @Test
    fun testDiff_added() {
        assertDiff(
            testMapOf("a" to "a1").diff(testMapOf()),
            // Diff
            added = setOf("a"),
        )
    }

    @Test
    fun testDiff_removed() {
        assertDiff(
            testMapOf().diff(testMapOf("a" to "a1")),
            // Diff
            removed = setOf("a"),
        )
    }

    @Test
    fun testDiff_changed_higherVersion() {
        val v1 = testMapOf("a" to "a1")
        val v2 = VersionedMap(mapOf("a" to VersionedMap.Value("a2", 2)))

        assertDiff(
            v2.diff(v1),
            // Diff
            changed = setOf("a"),
        )
    }

    @Test
    fun testDiff_changed_sameVersion() {
        assertDiff(
            testMapOf("a" to "a1").diff(testMapOf("a" to "a1"))
            // No diff
        )
    }

    @Test
    fun testDiff_changed_lowerVersion() {
        val v1 = testMapOf("a" to "a1")
        val v2 = VersionedMap(mapOf("a" to VersionedMap.Value("a2", 2)))

        assertDiff(
            v1.diff(v2)
            // No diff
        )
    }

    @Test
    fun testDiff_combined() {
        val map1 = testMapOf("kept" to "a1", "changed" to "a2", "removed" to "a3")
        val map2 =
            VersionedMap(
                mapOf(
                    "kept" to VersionedMap.Value("a1", 1),
                    "changed" to VersionedMap.Value("a2*", 2),
                    "added" to VersionedMap.Value("a4", 1),
                )
            )
        assertDiff(
            map2.diff(map1),
            // Diff
            added = setOf("added"),
            changed = setOf("changed"),
            removed = setOf("removed"),
        )
    }

    @Test
    fun testMutation() {
        val map1 = testMapOf("kept" to "a1", "changed" to "a2", "removed" to "a3")
        val map2 = map1.updated("changed" to "a2*")

        assertDiff(
            map2.diff(map1),
            // Diff
            changed = setOf("changed"),
        )

        val map3 = map2.removed { it == "removed" }

        assertDiff(
            map3.diff(map2),
            // Diff
            removed = setOf("removed"),
        )
        assertDiff(
            map3.diff(map1),
            // Diff
            changed = setOf("changed"),
            removed = setOf("removed"),
        )
    }

    @Test
    fun testEqualsAndHashCode() {
        val map1 = testMapOf("a" to "a1")
        val map2 = testMapOf("a" to "a1")
        val map3 = map2.updated("a" to "a3")
        val map4 = testMapOf("a" to "a3")

        assertThat(map1).isEqualTo(map2)
        assertThat(map1.hashCode()).isEqualTo(map2.hashCode())

        assertThat(map1).isNotEqualTo(map3)
        assertThat(map1).isNotEqualTo(map4)
    }

    @Test
    fun testMapInterface() {
        val map: Map<String, String> =
            VersionedMap(
                mapOf(
                    "a" to VersionedMap.Value("valueA", 1),
                    "b" to VersionedMap.Value("valueB", 2),
                )
            )

        assertThat(map.size).isEqualTo(2)
        assertThat(map.isEmpty()).isFalse()
        assertThat(map.containsKey("a")).isTrue()
        assertThat(map.containsKey("c")).isFalse()
        assertThat(map["a"]).isEqualTo("valueA")
        assertThat(map["b"]).isEqualTo("valueB")
        assertThat(map["c"]).isNull()
        assertThat(map.keys).containsExactly("a", "b")
        assertThat(map.values).containsExactly("valueA", "valueB")
    }

    private fun testMapOf(vararg entries: Pair<String, String>): VersionedMap<String, String> =
        VersionedMap.of(*entries)

    private fun <K> assertDiff(
        diff: VersionedMap.Diff<K>,
        added: Set<K> = emptySet(),
        changed: Set<K> = emptySet(),
        removed: Set<K> = emptySet(),
    ) {
        assertThat(diff.added).containsExactlyElementsIn(added)
        assertThat(diff.changed).containsExactlyElementsIn(changed)
        assertThat(diff.removed).containsExactlyElementsIn(removed)
    }
}
