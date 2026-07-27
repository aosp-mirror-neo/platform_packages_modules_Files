/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients

import dagger.hilt.android.AndroidEntryPoint

/**
 * PickActivity acts as a dedicated ingress point for the picker interface. By having its own
 * concrete Activity class rather than an activity-alias, we can reliably apply specific themes such
 * as a translucent background for the bottom-sheet style layout.
 *
 * Note: This class intentionally remains empty. It relies entirely on Hilt generating a subclass
 * (Hilt_PickActivity) which inherits all layout, injection, and lifecycle initialization logic
 * directly from `MainActivity`.
 */
@AndroidEntryPoint(MainActivity::class) class PickActivity : Hilt_PickActivity()
