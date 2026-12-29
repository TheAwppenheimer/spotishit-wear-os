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
import com.music.spotui.lyrics.LyricsTrackOffsets
import com.music.spotui.lyrics.SpicyData
import com.music.spotui.stream.Lang
import com.music.spotui.ui.widget.WidgetLyrics
import com.music.spotui.wear.shared.WearProtocol
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * The lyrics for the watch. They are loaded through [SpicyData], the same source and cache as the
 * lyrics screen, the widgets and the lock screen, and sent as whole lines with their start.
 */
internal object WearLyrics {
    /** Shorter than the time the watch waits for an answer. */
    private const val LOOKUP_MS = 25_000L

    /** The Data Layer carries messages of up to 100 KB; the lines stay well below it. */
    private const val MAX_BYTES = 80_000

    /** About what the JSON around a line's text takes. */
    private const val LINE_BYTES = 24

    /** Answers a [WearProtocol.Request.LYRICS]. Call on the main thread; throws when the lookup failed. */
    suspend fun answer(context: Context, request: JSONObject): JSONObject {
        val title = request.optString("title")
        val artist = request.optString("artist")
        val id = request.optString("trackId")
        val track = if (id.isNotBlank()) "spotify:track:$id" else ""
        val answered = CompletableDeferred<Pair<JSONObject?, String>>()
        var preview: JSONObject? = null
        SpicyData.request(
            context, track, title, artist, request.optString("album"), request.optLong("durationMs"),
            object : SpicyData.Callback {
                override fun done(data: JSONObject?, status: String, cached: Boolean) {
                    answered.complete(data to status)
                }

                // The lookup answers after saved lyrics only when it has others, or these were incomplete.
                override fun preview(data: JSONObject, incomplete: Boolean) {
                    preview = data
                    if (!incomplete) answered.complete(data to "")
                }
            },
        )
        val (found, status) = withTimeoutOrNull(LOOKUP_MS) { answered.await() } ?: (null to "")
        val data = found ?: preview
        if (data == null) {
            if (status == Lang.t("No lyrics for this song yet")) return reply(false, JSONArray())
            throw IOException("No lyrics answer")
        }
        // The timing from the lyrics settings and the one of this song, as on the lyrics screen.
        val offset = WidgetLyrics.offset(context) + LyricsTrackOffsets.get(context, LyricsTrackOffsets.song(track, title, artist))
        return convert(data, offset)
    }

    /** The answer with the lines of [data], each start moved by [offsetMs]. */
    internal fun convert(data: JSONObject, offsetMs: Long): JSONObject {
        val source = data.optJSONArray("lines") ?: JSONArray()
        val lines = (0 until source.length()).mapNotNull { source.optJSONObject(it) }.filter { it.optString("text").isNotBlank() }
        val mode = data.optString("mode")
        val synced = mode != "Static" && mode != "Instrumental" && lines.isNotEmpty() && lines.all { it.optLong("start", -1L) >= 0L }
        val out = JSONArray()
        var bytes = 0
        for (line in lines) {
            val text = line.optString("text").trim()
            bytes += text.toByteArray(Charsets.UTF_8).size + LINE_BYTES
            if (bytes > MAX_BYTES) break
            val row = JSONObject().put(WearProtocol.Lyrics.TEXT, text)
            if (synced) row.put(WearProtocol.Lyrics.START_MS, (line.optLong("start") + offsetMs).coerceAtLeast(0L))
            out.put(row)
        }
        return reply(synced, out)
    }

    private fun reply(synced: Boolean, lines: JSONArray): JSONObject =
        JSONObject().put(WearProtocol.Lyrics.SYNCED, synced).put(WearProtocol.Lyrics.LINES, lines)
}
