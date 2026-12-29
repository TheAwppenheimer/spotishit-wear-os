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

import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.CurrentSongState
import com.music.spotui.stream.PlaybackQueue
import com.music.spotui.stream.QueueActions
import com.music.spotui.wear.shared.WearProtocol
import org.json.JSONObject

/**
 * The rows of the queue that the watch may move and remove, by the rules of the phone's queue page:
 * those after the song that plays, where the songs added by hand come first and stay together.
 */
internal class QueueEdits private constructor(
    private val queue: List<SongsModel>,
    /** The first row that may change. */
    private val first: Int,
    /** The first row after the phone's song, where the songs added by hand begin. */
    private val manualStart: Int,
    /** The tickets of the songs added by hand, in the order of their rows. */
    private val tickets: List<Long>,
) {
    /** The part of the queue that [row] is in ([WearProtocol.QueueRow.GROUP]), or 0 when it stays. */
    fun group(row: Int): Int = when {
        row < first || row !in queue.indices -> 0
        row < manualStart + tickets.size -> 1
        else -> 2
    }

    /** Carries out a [WearProtocol.Request.QUEUE_REMOVE] or [WearProtocol.Request.QUEUE_MOVE]; false when the queue is another one by now. */
    fun apply(request: JSONObject): Boolean {
        val row = request.optInt("row", -1)
        val group = group(row)
        if (group == 0) return false
        val song = queue[row]
        if (song.spotifyTrackId != request.optString("trackId") || song.title != request.optString("title")) return false
        if (request.optString("kind") == WearProtocol.Request.QUEUE_REMOVE) {
            return if (group == 1) PlaybackQueue.removeManual(tickets[row - manualStart]) else QueueActions.removeUpcoming(song, row)
        }
        val to = request.optInt("to", -1)
        if (to == row || group(to) != group) return false
        return if (group == 1) PlaybackQueue.moveManual(tickets[row - manualStart], to - manualStart) else QueueActions.moveUpcoming(row, to)
    }

    companion object {
        /** The rows of [state] while the watch shows [shownRow] as the song that plays, which differs from the phone's when the watch is the speaker. */
        fun of(state: CurrentSongState, shownRow: Int): QueueEdits {
            // Asked first: it may bring the queue up to date.
            val pending = PlaybackQueue.snapshot(state).pending
            val queue = state.queue.value
            val current = state.currentRow()
            if (current < 0) return QueueEdits(queue, queue.size, queue.size, emptyList())
            val tickets = pending.withIndex()
                .takeWhile { (index, entry) -> queue.getOrNull(current + 1 + index)?.id == entry.song?.id }
                .map { it.value.ticket }
            return QueueEdits(queue, maxOf(current, shownRow) + 1, current + 1, tickets)
        }
    }
}
