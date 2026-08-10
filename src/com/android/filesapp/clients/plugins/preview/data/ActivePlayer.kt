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

package com.android.filesapp.clients.plugins.preview.data

import androidx.media3.common.Player

/**
 * The active [Player] paired with the pager page it was built for.
 *
 * The page tag lets the UI bind a player to a surface only when it belongs to that page, preventing
 * an incoming page from briefly binding the outgoing page's player (which renders a stale frame).
 *
 * @property player The active media player.
 * @property page The pager page this player was created for.
 */
data class ActivePlayer(val player: Player, val page: Int)
