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

import android.app.Application
import com.music.spotui.wear.shared.WearProtocol
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The lines the phone sends to the watch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WearLyricsTest {
    private fun data(mode: String, vararg lines: Pair<Long?, String>) = JSONObject().put("mode", mode).put(
        "lines",
        JSONArray().apply { lines.forEach { (start, text) -> put(JSONObject().put("text", text).apply { start?.let { put("start", it) } }) } },
    )

    private fun JSONObject.lines() = getJSONArray(WearProtocol.Lyrics.LINES).let { rows -> (0 until rows.length()).map { rows.getJSONObject(it) } }

    @Test
    fun timedLinesKeepTheirTimesWithTheListenersTiming() {
        val reply = WearLyrics.convert(data("Syllable", 100L to "One ", 2_000L to " ", 3_000L to "Two"), -300L)
        assertTrue(reply.getBoolean(WearProtocol.Lyrics.SYNCED))
        assertEquals(listOf("One", "Two"), reply.lines().map { it.getString(WearProtocol.Lyrics.TEXT) })
        assertEquals(listOf(0L, 2_700L), reply.lines().map { it.getLong(WearProtocol.Lyrics.START_MS) })
    }

    @Test
    fun linesWithoutTimesAreSentAsPlainText() {
        for (reply in listOf(WearLyrics.convert(data("Static", 0L to "One", 0L to "Two"), 0L), WearLyrics.convert(data("Line", 0L to "One", null to "Two"), 0L))) {
            assertFalse(reply.getBoolean(WearProtocol.Lyrics.SYNCED))
            assertEquals(2, reply.lines().size)
            assertFalse(reply.lines()[0].has(WearProtocol.Lyrics.START_MS))
        }
    }

    @Test
    fun aVeryLongTextFitsAMessage() {
        val reply = WearLyrics.convert(data("Line", *Array(5_000) { it * 1_000L to "ろくじゅうの歌詞の行 $it" }), 0L)
        assertTrue(reply.lines().size > 500)
        assertTrue(reply.toString().toByteArray().size < 100_000)
    }
}
