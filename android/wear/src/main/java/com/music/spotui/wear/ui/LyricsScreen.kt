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

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Text
import com.music.spotui.wear.Lyrics
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.QueueEntry
import com.music.spotui.wear.R
import com.music.spotui.wear.WatchLyrics
import com.music.spotui.wear.WatchSettings
import com.music.spotui.wear.playback.WatchSpeaker
import com.music.spotui.wear.shared.WearProtocol
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** After a touch or a turn of the bezel the lines stay where they were put for this long. */
private const val READING_MS = 4_000L

/**
 * The lyrics of the playing song. Lines with times follow the song, and a tap on one goes there;
 * lyrics without times are a text to scroll.
 */
@Composable
fun LyricsScreen() {
    val context = LocalContext.current
    val now by PhoneLink.now.collectAsState()
    val speaker by WatchSpeaker.state.collectAsState()
    val onWatch = now.onWatch && speaker.active
    val song = now.queue.takeIf { onWatch }?.firstOrNull { it.row == speaker.row }
        ?: QueueEntry(now.row, now.trackId, now.title, now.artist, now.album, now.durationMs)
    if (song.title.isBlank()) {
        ListScreen(stringResource(R.string.lyrics)) {
            item { Message(stringResource(R.string.nothing_playing), WearIcons.Lyrics) }
        }
        return
    }
    // Another song starts with a page of its own, at its top.
    key(WatchLyrics.key(song)) {
        var lyrics by remember { mutableStateOf(WatchLyrics.held(song)) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        LaunchedEffect(attempt) {
            if (lyrics != null) return@LaunchedEffect
            failed = false
            lyrics = WatchLyrics.load(context, song)
            failed = lyrics == null
        }
        val shown = lyrics
        if (shown != null && shown.lines.isNotEmpty()) {
            val stayOn by WatchSettings.lyricsScreenOn(context).collectAsState()
            // Paused music lets the display go dark, so forgotten lyrics do not drain the battery.
            if (stayOn && (if (onWatch) speaker.playing else now.playing)) KeepScreenOn()
            Lines(
                title = song.title,
                lyrics = shown,
                tone = WearColors.coverTone(now.accent),
                moving = if (onWatch) speaker.playing else now.moving,
                speed = if (onWatch) 1f else now.speed,
                since = if (onWatch) speaker else now,
                position = { if (onWatch) WatchSpeaker.positionMs() else now.positionNow() },
                seek = { if (onWatch) WatchSpeaker.seekTo(it) else PhoneLink.command(context, WearProtocol.Command.SEEK + it) },
            )
        } else {
            val again = { lyrics = null; attempt++; Unit }
            ListScreen(song.title) {
                item {
                    when {
                        failed -> Message(stringResource(R.string.load_failed), WearIcons.Phone, stringResource(R.string.try_again), again)
                        shown == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { Spinner() }
                        else -> Message(stringResource(R.string.no_lyrics), WearIcons.Lyrics, stringResource(R.string.try_again), again)
                    }
                }
            }
        }
    }
}

/** Keeps the display from dimming while it is on the page. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** The lines themselves. [since] changes whenever [position] took a jump. */
@Composable
private fun Lines(
    title: String,
    lyrics: Lyrics,
    tone: Color,
    moving: Boolean,
    speed: Float,
    since: Any,
    position: () -> Long,
    seek: (Long) -> Unit,
) {
    val state = rememberScalingLazyListState()
    var current by remember { mutableIntStateOf(if (lyrics.synced) lyrics.lineAt(position()) else -1) }
    var touchedAt by remember { mutableLongStateOf(0L) }
    if (lyrics.synced) {
        WhileInFront(since, moving) {
            while (true) {
                val at = position()
                current = lyrics.lineAt(at)
                if (!moving) break
                val wait = lyrics.untilNext(at)?.let { (it / speed.coerceAtLeast(0.1f)).toLong() } ?: 1_000L
                delay(wait.coerceIn(30L, 1_000L))
            }
        }
        WhileInFront {
            var placed = false
            snapshotFlow { current to touchedAt }.collectLatest { (line, touched) ->
                val reading = if (touched == 0L) 0L else touched + READING_MS - SystemClock.uptimeMillis()
                if (reading > 0L) delay(reading)
                // The title is the first item of the list.
                val item = line.coerceAtLeast(0) + 1
                if (placed) state.animateScrollToItem(item) else state.scrollToItem(item)
                placed = true
            }
        }
    }
    val touched = Modifier
        .onPreRotaryScrollEvent {
            touchedAt = SystemClock.uptimeMillis()
            false
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    touchedAt = SystemClock.uptimeMillis()
                }
            }
        }
    ListScreen(title, touched, state) {
        itemsIndexed(lyrics.lines) { index, line ->
            val sung = index == current
            Text(
                text = line.text,
                color = if (sung) tone else if (lyrics.synced) WearColors.TextDim else WearColors.Text,
                fontFamily = Montserrat,
                fontWeight = if (lyrics.synced) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (lyrics.synced) 16.sp else 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = lyrics.synced) {
                        seek(line.startMs)
                        current = index
                        touchedAt = 0L
                    }
                    .semantics { if (sung) selected = true }
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }
    }
}
