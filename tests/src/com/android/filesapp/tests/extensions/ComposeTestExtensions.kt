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

package com.android.filesapp.tests.extensions

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.android.filesapp.clients.shared.composables.fileview.HasFocusRing
import com.android.filesapp.clients.shared.composables.fileview.ItemOpacity

/**
 * Extension function to find a node with a given string resource ID by resolving it to its actual
 * value, optionally formatting it with [formatArgs].
 */
fun ComposeTestRule.onNodeWithStringResId(
    @StringRes resId: Int,
    vararg formatArgs: Any,
): SemanticsNodeInteraction {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return onNodeWithText(context.getString(resId, *formatArgs))
}

/**
 * Extension function to find a node with a given content description string resource ID by
 * resolving it to its actual content description value (using [onNodeWithContentDescription]),
 * optionally formatting it with [formatArgs]. For matching nodes by text, use
 * [onNodeWithStringResId].
 */
fun ComposeTestRule.onNodeWithContentDescriptionResId(
    @StringRes resId: Int,
    vararg formatArgs: Any,
): SemanticsNodeInteraction {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return onNodeWithContentDescription(context.getString(resId, *formatArgs))
}

/**
 * Extension function to perform key presses on a node matching [matcher]. When multiple keys are
 * provided, all leading keys are held down as modifiers while the last key is pressed, and then the
 * modifiers are released in reverse order.
 */
fun ComposeTestRule.performKeyPress(matcher: SemanticsMatcher, keys: List<Key>) {
    onNode(matcher).performMultiModalInput {
        val modifiers = keys.dropLast(1)
        for (modifier in modifiers) {
            key { keyDown(modifier) }
        }
        keys.lastOrNull()?.let { pressedKey -> key { pressKey(pressedKey) } }
        for (modifier in modifiers.asReversed()) {
            key { keyUp(modifier) }
        }
    }
}

/**
 * Extension function to perform key presses on a focusable node matching [fileName]. When multiple
 * keys are provided, all leading keys are held down as modifiers while the last key is pressed, and
 * then the modifiers are released in reverse order.
 */
fun ComposeTestRule.performKeyPress(fileName: String, keys: List<Key>) {
    performKeyPress(isFocusable().and(hasAnyDescendant(hasText(fileName))), keys)
}

/** Returns a [SemanticsMatcher] that matches nodes with the specified [ItemOpacity]. */
fun hasItemOpacity(opacity: Float): SemanticsMatcher =
    SemanticsMatcher.expectValue(ItemOpacity, opacity)

/** Asserts that the node or any of its ancestors has the specified [ItemOpacity]. */
fun SemanticsNodeInteraction.assertItemOpacity(opacity: Float): SemanticsNodeInteraction =
    assert(hasItemOpacity(opacity).or(hasAnyAncestor(hasItemOpacity(opacity))))

/**
 * Extension function to assert that a node matching [fileName] has a focus ring drawn around it.
 */
fun ComposeTestRule.assertHasFocusRing(fileName: String) {
    onNode(SemanticsMatcher.keyIsDefined(HasFocusRing).and(hasAnyDescendant(hasText(fileName))))
        .assert(SemanticsMatcher.expectValue(HasFocusRing, true))
}

/**
 * Extension function to assert that a node matching [fileName] does not have a focus ring drawn
 * around it.
 */
fun ComposeTestRule.assertDoesNotHaveFocusRing(fileName: String) {
    onNode(SemanticsMatcher.keyIsDefined(HasFocusRing).and(hasAnyDescendant(hasText(fileName))))
        .assert(SemanticsMatcher.expectValue(HasFocusRing, false))
}
