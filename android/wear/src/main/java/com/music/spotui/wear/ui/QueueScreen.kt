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
package com.music.spotui.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.QueueEntry
import com.music.spotui.wear.R
import com.music.spotui.wear.playback.WatchSpeaker
import com.music.spotui.wear.shared.WearProtocol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** How long an edited queue may take to arrive after the phone has confirmed the edit. */
private const val EDITED_QUEUE_MS = 3_000L

/** The title and the edit button. */
private const val ITEMS_BEFORE_SONGS = 2

/**
 * The phone's queue from the playing song on; a tap plays that row. While it is edited, a tap on a
 * later song shows the buttons that move and remove it.
 */
@Composable
fun QueueScreen(onPicked: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now by PhoneLink.now.collectAsState()
    val speaker by WatchSpeaker.state.collectAsState()
    val current = if (now.onWatch && speaker.active && speaker.row >= 0) speaker.row else now.row
    val tone = WearColors.coverTone(now.accent)
    val noAnswer = stringResource(R.string.phone_no_answer)
    val songLeft = stringResource(R.string.song_left_queue)
    var editing by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    // One edit at a time: the rows of the next one are those of the queue it left behind.
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }

    /** Moves [entry] to the row [to], or removes it when that is null. */
    fun edit(entry: QueueEntry, to: Int?) {
        if (busy) return
        busy = true
        problem = ""
        val before = now.queue
        val request = JSONObject()
            .put("kind", if (to == null) WearProtocol.Request.QUEUE_REMOVE else WearProtocol.Request.QUEUE_MOVE)
            .put("row", entry.row)
            .put("trackId", entry.trackId)
            .put("title", entry.title)
        if (to != null) request.put("to", to)
        scope.launch {
            val reply = PhoneLink.request(context, request)
            if (reply?.optBoolean("ok") == true) {
                withTimeoutOrNull(EDITED_QUEUE_MS) { PhoneLink.now.first { it.queue != before } }
                selected = to ?: -1
            } else {
                problem = if (reply == null) noAnswer else songLeft
            }
            busy = false
        }
    }

    val list = rememberScalingLazyListState()
    val open = if (editing) now.queue.indexOfFirst { it.row == selected && it.group > 0 && it.row != current } else -1
    // The open song stays in the middle, also when it moves, so that its buttons are in reach.
    LaunchedEffect(open) { if (open >= 0) list.animateScrollToItem(ITEMS_BEFORE_SONGS + open) }

    ListScreen(stringResource(R.string.up_next), state = list) {
        if (now.queue.isEmpty()) {
            item { Message(stringResource(R.string.queue_empty), WearIcons.Queue) }
        }
        if (editing || now.queue.any { it.group > 0 }) {
            item {
                ListRow(
                    title = stringResource(if (editing) R.string.done else R.string.edit),
                    icon = WearIcons.Queue,
                    selected = editing,
                ) {
                    editing = !editing
                    selected = -1
                    problem = ""
                }
            }
        }
        items(now.queue) { entry ->
            val playingRow = entry.row == current
            val opened = entry == now.queue.getOrNull(open)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ListRow(
                    title = entry.title,
                    subtitle = if (opened && problem.isNotEmpty()) problem else entry.artist,
                    selected = playingRow || opened,
                    accent = tone,
                    trailing = if (playingRow) {
                        { PlayingBars(tone, if (now.onWatch) speaker.playing else now.playing) }
                    } else {
                        null
                    },
                ) {
                    if (!editing) {
                        PhoneLink.command(context, WearProtocol.Command.ROW + entry.row)
                        onPicked()
                    } else if (!busy) {
                        selected = if (opened) -1 else entry.row
                        problem = ""
                    }
                }
                if (opened) {
                    val part = now.queue.filter { it.group == entry.group && it.row > current }
                    EditButtons(
                        enabled = !busy,
                        first = entry.row == part.first().row,
                        last = entry.row == part.last().row,
                        onTop = { edit(entry, part.first().row) },
                        onUp = { edit(entry, entry.row - 1) },
                        onDown = { edit(entry, entry.row + 1) },
                        onRemove = { edit(entry, null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditButtons(
    enabled: Boolean,
    first: Boolean,
    last: Boolean,
    onTop: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
        RoundButton(WearIcons.Top, stringResource(R.string.move_to_top), 36.dp, onTop, enabled = enabled && !first)
        RoundButton(WearIcons.Up, stringResource(R.string.move_up), 36.dp, onUp, enabled = enabled && !first)
        RoundButton(WearIcons.Down, stringResource(R.string.move_down), 36.dp, onDown, enabled = enabled && !last)
        RoundButton(WearIcons.Remove, stringResource(R.string.remove), 36.dp, onRemove, enabled = enabled)
    }
}
