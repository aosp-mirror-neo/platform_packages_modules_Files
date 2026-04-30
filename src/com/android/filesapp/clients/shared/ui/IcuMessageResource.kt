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

package com.android.filesapp.clients.shared.ui

import android.icu.text.MessageFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.intl.LocaleList

/**
 * Resolves a string resource containing an ICU MessageFormat template (like complex plurals) and
 * formats it using the provided arguments.
 *
 * TODO(b/505228381): This utility is currently Composable-only. Add a non-Composable variant if
 *   required for use in ViewModels or other non-UI scopes.
 */
@Composable
fun icuMessageResource(@StringRes id: Int, arguments: Map<String, Any>): String {
    val pattern = stringResource(id)

    // Tie into Compose's locale list to ensure updates are respected
    val locale = LocaleList.current[0].platformLocale

    // Cache the MessageFormat parsing so we only re-evaluate when the pattern or locale changes
    val messageFormat = remember(pattern, locale) { MessageFormat(pattern, locale) }

    return messageFormat.format(arguments)
}
