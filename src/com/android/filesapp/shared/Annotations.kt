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

import javax.inject.Qualifier

/**
 * Qualifies a [kotlinx.coroutines.CoroutineScope] that lives for the application process and
 * performs work on a background dispatcher.
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationBackground

/**
 * Qualifies a [kotlinx.coroutines.CoroutineDispatcher] that represents the shared background
 * dispatcher.
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class Background

/** Qualifies a [kotlinx.coroutines.CoroutineDispatcher] that represents the main dispatcher. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class Main
