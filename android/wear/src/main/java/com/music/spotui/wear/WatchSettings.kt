/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 */
package com.music.spotui.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The choices made on the watch, which stay on it. */
object WatchSettings {
    private const val PREFS = "watch_settings"
    private const val LYRICS_SCREEN_ON = "lyrics_screen_on"

    private var lyricsScreenOn: MutableStateFlow<Boolean>? = null

    /** Whether the display stays on while the lyrics are open and music plays; on until it is turned off. Main thread. */
    fun lyricsScreenOn(context: Context): StateFlow<Boolean> = held(context)

    fun setLyricsScreenOn(context: Context, on: Boolean) {
        held(context).value = on
        prefs(context).edit().putBoolean(LYRICS_SCREEN_ON, on).apply()
    }

    private fun held(context: Context): MutableStateFlow<Boolean> =
        lyricsScreenOn ?: MutableStateFlow(prefs(context).getBoolean(LYRICS_SCREEN_ON, true)).also { lyricsScreenOn = it }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
