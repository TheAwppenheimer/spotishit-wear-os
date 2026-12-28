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
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import kotlin.math.abs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.music.spotui.wear.NowState
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.playback.WatchSpeaker
import com.music.spotui.wear.shared.WearProtocol
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The watch's Now Playing page: the cover behind everything, a progress ring along the edge of the
 * screen in the cover's colour, the song, the transport buttons and shortcuts to the queue, like
 * and more. While the watch is the speaker the buttons and the ring follow the watch's own player.
 */
@Composable
fun NowPlayingScreen(onQueue: () -> Unit, onMore: () -> Unit, onOutput: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    var volumeMode by rememberSaveable { mutableStateOf(false) }
    var reveal by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragStartReveal by remember { mutableFloatStateOf(0f) }
    var screenHeight by remember { mutableFloatStateOf(1f) }
    val artworkRevealState = animateFloatAsState(
        targetValue = reveal,
        animationSpec = if (dragging) snap() else tween(320),
        label = "artwork reveal",
    )
    val showArtworkOverlay by remember { androidx.compose.runtime.derivedStateOf { artworkRevealState.value > 0.01f } }
    val revealDrag = rememberDraggableState { delta ->
        reveal = (reveal + delta / screenHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
    BackHandler(enabled = reveal > 0f) { reveal = 0f }
    var rotaryRemainder by remember { mutableFloatStateOf(0f) }
    var seekTarget by remember { mutableLongStateOf(0L) }
    var lastTurn by remember { mutableLongStateOf(0L) }
    val now by PhoneLink.now.collectAsState()
    val cover by PhoneLink.cover.collectAsState()
    val reachable by PhoneLink.phoneReachable.collectAsState()
    // The controls only need changes to playback state, not every position tick.
    val speakerUi = remember { WatchSpeaker.state.map { it.copy(positionMs = 0L) }.distinctUntilChanged() }
    val speaker by speakerUi.collectAsState(initial = WatchSpeaker.state.value.copy(positionMs = 0L))
    val tone by animateColorAsState(WearColors.coverTone(now.accent), tween(600), label = "tone")
    val onWatch = now.onWatch && speaker.active
    val lifecycleOwner = LocalLifecycleOwner.current
    // The output picker and playback handoff can move focus away from this screen.
    // Restore rotary focus whenever Now Playing resumes or the output changes.
    LaunchedEffect(lifecycleOwner, onWatch) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            focus.requestFocus()
        }
    }
    LaunchedEffect(now.trackId, onWatch) {
        lastTurn = 0L
        rotaryRemainder = 0f
    }
    val playing = if (onWatch) speaker.playing else now.playing
    val loading = if (onWatch) speaker.buffering else now.loading
    val duration = if (onWatch && speaker.durationMs > 0) speaker.durationMs else now.durationMs
    val title = if (onWatch) now.queue.firstOrNull { it.row == speaker.row }?.title ?: now.title else now.title
    val artist = if (onWatch) now.queue.firstOrNull { it.row == speaker.row }?.artist ?: now.artist else now.artist

    Box(
        Modifier.fillMaxSize().background(WearColors.Black)
            .onSizeChanged { screenHeight = it.height.toFloat() }
            .draggable(
                state = revealDrag,
                orientation = Orientation.Vertical,
                onDragStarted = {
                    dragStartReveal = reveal
                    dragging = true
                },
                onDragStopped = {
                    val movement = reveal - dragStartReveal
                    dragging = false
                    reveal = when {
                        movement >= 0.10f -> 1f
                        movement <= -0.10f -> 0f
                        dragStartReveal >= 0.5f -> 1f
                        else -> 0f
                    }
                },
            )
            .focusRequester(focus)
            .onRotaryScrollEvent { event ->
                if (!now.known) return@onRotaryScrollEvent false
                rotaryRemainder += event.verticalScrollPixels
                // Normalize continuous rotary events into discrete steps.
                val steps = (rotaryRemainder / 120f).toInt().coerceIn(-5, 5)
                if (steps != 0) {
                    rotaryRemainder -= steps * 120f
                    val elapsed = SystemClock.elapsedRealtime()
                    if (volumeMode) {
                        repeat(abs(steps)) {
                            val up = steps > 0
                            if (onWatch) {
                                val audio = context.getSystemService(AudioManager::class.java)
                                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
                            } else {
                                PhoneLink.command(context, if (up) WearProtocol.Command.VOLUME_UP else WearProtocol.Command.VOLUME_DOWN)
                            }
                        }
                    } else if (duration > 0L) {
                        val base = if (elapsed - lastTurn < 1200L && lastTurn != 0L) seekTarget else if (onWatch) WatchSpeaker.state.value.positionMs else now.positionNow()
                        seekTarget = (base + steps * 5_000L).coerceIn(0L, duration)
                        if (onWatch) WatchSpeaker.seekTo(seekTarget)
                        else PhoneLink.command(context, WearProtocol.Command.SEEK + seekTarget)
                    }
                    lastTurn = elapsed
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                true
            }
            .focusable(),
    ) {
        ArtworkBackground(cover, tone) { artworkRevealState.value }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - artworkRevealState.value }) {
            LiveProgress(now, onWatch, tone)
        }

        if (!now.known) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Message(
                    text = if (reachable) "Waiting for Spotishit on your phone" else "Open Spotishit on your phone",
                    icon = WearIcons.Phone,
                    action = "Try again",
                    onAction = { PhoneLink.refreshPhone(context) },
                )
            }
            return@Box
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { translationY = artworkRevealState.value * screenHeight }
                .offset(y = (-3).dp).padding(horizontal = 12.dp),
        ) {
            // Keep text within the safe central width of a round display.
            Column(
                modifier = Modifier.fillMaxWidth(0.76f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title.ifEmpty { "Nothing playing" },
                    color = WearColors.Text,
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                )
                Text(
                    text = artist,
                    color = WearColors.TextDim,
                    fontFamily = Montserrat,
                    fontSize = 11.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                )
            }
            SpeakerChip(
                text = when {
                    !reachable && !onWatch -> "Phone not connected"
                    onWatch -> "On this watch"
                    now.onWatch -> "Paused on the watch"
                    else -> "On your phone"
                },
                onWatch = now.onWatch,
                tone = tone,
                onClick = onOutput,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundButton(WearIcons.Previous, "Previous", 42.dp, onClick = { previous(context, onWatch) })
                // Keep the same footprint while buffering so the surrounding controls never jump.
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    RoundButton(
                        icon = if (playing) WearIcons.Pause else WearIcons.Play,
                        label = if (playing) "Pause" else "Play",
                        size = 58.dp,
                        filled = true,
                        accent = tone,
                        subLabel = if (volumeMode) "Volume" else "Seek",
                        onClick = { toggle(context, now, onWatch) },
                        onDoubleClick = {
                            volumeMode = !volumeMode
                            rotaryRemainder = 0f
                            lastTurn = 0L
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                    )
                    if (loading) Spinner(64.dp, tone.copy(alpha = 0.8f))
                }
                RoundButton(WearIcons.Next, "Next", 42.dp, onClick = { PhoneLink.command(context, WearProtocol.Command.NEXT) })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundButton(
                    icon = if (now.liked) WearIcons.HeartFilled else WearIcons.Heart,
                    label = if (now.liked) "Remove from Liked Songs" else "Add to Liked Songs",
                    size = 32.dp,
                    tint = if (now.liked) WearColors.Green else WearColors.Text,
                    onClick = { PhoneLink.command(context, WearProtocol.Command.LIKE) },
                )
                RoundButton(WearIcons.Queue, "Queue", 32.dp, onClick = onQueue)
                RoundButton(WearIcons.More, "More", 32.dp, onClick = onMore)
            }
        }
        if (showArtworkOverlay) {
            CoverClockOverlay(
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = artworkRevealState.value },
                hasArtwork = cover != null,
                onClose = { reveal = 0f },
            )
        }
    }
}

private fun toggle(context: android.content.Context, now: NowState, onWatch: Boolean) {
    when {
        onWatch -> WatchSpeaker.toggle()
        // The watch was the speaker but its player has stopped (the watch app was closed): it
        // takes the sound again.
        now.onWatch -> WatchSpeaker.begin(context)
        else -> PhoneLink.command(context, WearProtocol.Command.TOGGLE)
    }
}

private fun previous(context: android.content.Context, onWatch: Boolean) {
    val player = WatchSpeaker.player()
    if (onWatch && player != null && player.currentPosition > 3_000L) {
        WatchSpeaker.seekTo(0L)
    } else {
        PhoneLink.command(context, WearProtocol.Command.PREVIOUS)
    }
}

/** Which device plays the sound; a tap opens the output choice. */
@Composable
private fun SpeakerChip(text: String, onWatch: Boolean, tone: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (onWatch) tone.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        WearIcon(if (onWatch) WearIcons.Watch else WearIcons.Phone, if (onWatch) tone else WearColors.TextDim, 12.dp)
        Spacer(Modifier.width(4.dp))
        Text(text, color = if (onWatch) tone else WearColors.TextDim, fontFamily = Montserrat, fontSize = 10.sp, maxLines = 1)
    }
}

/** Isolate position updates from the rest of the Now Playing layout. */
@Composable
private fun LiveProgress(now: NowState, onWatch: Boolean, tone: Color) {
    val speaker by WatchSpeaker.state.collectAsState()
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val watchPlaying = onWatch && speaker.playing
    LaunchedEffect(now.trackId, now.playing, onWatch, watchPlaying) {
        clock = System.currentTimeMillis()
        while (if (onWatch) watchPlaying else now.playing) {
            if (onWatch) WatchSpeaker.publish()
            clock = System.currentTimeMillis()
            delay(250)
        }
    }
    val duration = if (onWatch && speaker.durationMs > 0) speaker.durationMs else now.durationMs
    val position = if (onWatch) speaker.positionMs else now.positionNow(clock)
    val progress = animateFloatAsState(
        if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
        tween(250),
        label = "progress",
    )
    ProgressRing({ progress.value }, tone)
}

/** The song's progress as an arc along the round screen's edge. */
@Composable
private fun ProgressRing(progress: () -> Float, tone: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 5.dp.toPx()
        val inset = stroke / 2 + 2.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        drawArc(
            color = Color.White.copy(alpha = 0.12f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke),
        )
        val fraction = progress()
        if (fraction > 0f) {
            drawArc(
                color = tone,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}
