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
import com.music.spotui.wear.shared.WearProtocol
import org.json.JSONObject

/** One line of a song; [startMs] counts only in [Lyrics.synced] lyrics. */
data class LyricsLine(val text: String, val startMs: Long)

/** The lyrics of a song; without [lines] when it has none. */
data class Lyrics(val synced: Boolean, val lines: List<LyricsLine>) {
    /** The line sung at [positionMs], or -1 before the first one. */
    fun lineAt(positionMs: Long): Int = lines.indexOfLast { it.startMs <= positionMs + LEAD_MS }

    /** How much song time passes from [positionMs] until the next line, or null after the last one. */
    fun untilNext(positionMs: Long): Long? = lines.getOrNull(lineAt(positionMs) + 1)?.let { it.startMs - LEAD_MS - positionMs }

    companion object {
        /** A line is shown this long before it is sung, as on the phone's widgets. */
        const val LEAD_MS = 150L
    }
}

/** Asks the phone for lyrics and keeps those of the last song, which are sent only once. */
object WatchLyrics {
    @Volatile private var held: Pair<String, Lyrics>? = null

    /** What tells the songs apart. */
    fun key(song: QueueEntry): String = listOf(song.trackId, song.title, song.artist, song.album).joinToString("|")

    /** The lyrics of [song] when the watch has them. */
    fun held(song: QueueEntry): Lyrics? = held?.takeIf { it.first == key(song) }?.second

    /** The lyrics of [song], or null when the phone could not answer. */
    suspend fun load(context: Context, song: QueueEntry): Lyrics? {
        held(song)?.let { return it }
        val request = JSONObject()
            .put("kind", WearProtocol.Request.LYRICS)
            .put("trackId", song.trackId)
            .put("title", song.title)
            .put("artist", song.artist)
            .put("album", song.album)
            .put("durationMs", song.durationMs)
        val reply = PhoneLink.request(context, request) ?: return null
        val rows = reply.optJSONArray(WearProtocol.Lyrics.LINES) ?: return null
        val lines = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.map {
            LyricsLine(it.optString(WearProtocol.Lyrics.TEXT), it.optLong(WearProtocol.Lyrics.START_MS))
        }
        val lyrics = Lyrics(reply.optBoolean(WearProtocol.Lyrics.SYNCED), lines)
        if (lines.isNotEmpty()) held = key(song) to lyrics
        return lyrics
    }
}
