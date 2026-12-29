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
package com.music.spotui.lyrics

import android.app.Application
import android.content.Context
import android.os.Looper
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.wear.WearLyrics
import com.music.spotui.wear.shared.WearProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the watch is told about a song's lyrics, from the lookup to the answer. Each test has its own track. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WearLyricsAnswerTest {
    private class Fake(val lyrics: () -> JSONObject?) : LyricsSources() {
        override fun online(context: Context) = true
        override fun selectedSong(): SongsModel? = null
        override fun imported(context: Context, spotifyId: String): JSONObject? = null
        override fun front() = false
        override fun clientKey(context: Context) = ""
        override fun providers(spotifyId: String, title: String, artist: String, album: String, duration: Long): JSONObject? = lyrics()
        override fun hasExtensions() = false
        override fun extensions(spotifyId: String, title: String, artist: String, album: String, duration: Long, start: Boolean, omitted: MutableList<String>): JSONObject? = null
        override fun spotify(context: Context, spotifyId: String): JSONObject? = null
        override fun lrclib(title: String, artist: String, album: String, duration: Long): JSONObject? = null
        override fun surfaces(context: Context, spotifyId: String, title: String, artist: String) = Unit
    }

    private val app: Application get() = RuntimeEnvironment.getApplication()

    @After
    fun realSources() {
        SpicyData.sources = LyricsSources()
    }

    @kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun ask(track: String): JSONObject {
        val request = JSONObject().put("trackId", track).put("title", "Song $track").put("artist", "Artist").put("album", "Album").put("durationMs", 200_000L)
        val reply = CoroutineScope(Dispatchers.Main.immediate).async { WearLyrics.answer(app, request) }
        val end = System.currentTimeMillis() + 10_000
        while (!reply.isCompleted && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        return reply.getCompleted()
    }

    @Test
    fun theLinesComeWithTheTimingOfTheSettingsAndOfTheSong() {
        val track = "2222222222222222222221"
        SpicyData.sources = Fake {
            JSONObject().put("mode", "Line").put("source", "Test").put(
                "lines",
                JSONArray()
                    .put(JSONObject().put("text", "First line").put("start", 1_000).put("end", 3_000))
                    .put(JSONObject().put("text", "Second line").put("start", 3_000).put("end", 5_000)),
            )
        }
        app.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE).edit().putInt("spicy_lyrics_offset", 200).commit()
        LyricsTrackOffsets.set(app, "spotify:track:$track", 300)
        // The second answer comes from the lyrics kept in memory.
        repeat(2) {
            val reply = ask(track)
            assertTrue(reply.getBoolean(WearProtocol.Lyrics.SYNCED))
            val lines = reply.getJSONArray(WearProtocol.Lyrics.LINES)
            assertEquals("First line", lines.getJSONObject(0).getString(WearProtocol.Lyrics.TEXT))
            assertEquals(1_500L, lines.getJSONObject(0).getLong(WearProtocol.Lyrics.START_MS))
            assertEquals(3_500L, lines.getJSONObject(1).getLong(WearProtocol.Lyrics.START_MS))
        }
    }

    @Test
    fun aSongWithoutLyricsHasNoLines() {
        SpicyData.sources = Fake { null }
        val reply = ask("2222222222222222222222")
        assertFalse(reply.getBoolean(WearProtocol.Lyrics.SYNCED))
        assertEquals(0, reply.getJSONArray(WearProtocol.Lyrics.LINES).length())
    }
}
