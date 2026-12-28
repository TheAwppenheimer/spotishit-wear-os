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

import android.media.AudioManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.music.spotui.wear.NowState
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.R
import com.music.spotui.wear.playback.WatchSpeaker
import com.music.spotui.wear.shared.WearProtocol
import kotlin.math.PI
import kotlin.math.abs
import kotlinx.coroutines.delay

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
    val showArtworkOverlay by remember { derivedStateOf { artworkRevealState.value > 0.01f } }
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
    val speaker by WatchSpeaker.state.collectAsState()
    val tone by animateColorAsState(WearColors.coverTone(now.accent), tween(600), label = "tone")
    val onWatch = now.onWatch && speaker.active
    // The output picker and playback handoff can move focus away from this screen.
    // Restore rotary focus whenever Now Playing resumes or the output changes.
    WhileInFront(onWatch) { focus.requestFocus() }
    LaunchedEffect(now.trackId, onWatch) {
        lastTurn = 0L
        rotaryRemainder = 0f
    }
    val playing = if (onWatch) speaker.playing else now.playing
    val loading = if (onWatch) speaker.buffering else now.loading
    val duration = if (onWatch && speaker.durationMs > 0) speaker.durationMs else now.durationMs
    val width = LocalConfiguration.current.screenWidthDp
    // Buttons and gaps shrink on a small watch, so that they stay round and inside the ring.
    val fit = (width / FULL_WIDTH_DP).coerceAtMost(1f)
    val onWatchSong = if (onWatch) now.queue.firstOrNull { it.row == speaker.row } else null
    val title = onWatchSong?.title ?: now.title
    val artist = onWatchSong?.artist ?: now.artist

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
                        val base = if (elapsed - lastTurn < 1200L && lastTurn != 0L) seekTarget else if (onWatch) WatchSpeaker.positionMs() else now.positionNow()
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
            ProgressRing(tone, duration, moving = if (onWatch) playing else now.moving, since = if (onWatch) speaker else now) {
                if (onWatch) WatchSpeaker.positionMs() else now.positionNow()
            }
        }

        if (!now.known) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Message(
                    text = if (reachable) stringResource(R.string.waiting_for_phone) else stringResource(R.string.open_on_phone),
                    icon = WearIcons.Phone,
                    action = stringResource(R.string.try_again),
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
            // Keep the text clear of the progress ring, which curves in at the height of the title.
            Column(
                modifier = Modifier.fillMaxWidth(0.66f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title.ifEmpty { stringResource(R.string.nothing_playing) },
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
                    !reachable && !onWatch -> stringResource(R.string.phone_not_connected)
                    onWatch -> stringResource(R.string.on_this_watch)
                    now.onWatch -> stringResource(R.string.paused_on_watch)
                    else -> stringResource(R.string.on_your_phone)
                },
                onWatch = now.onWatch,
                tone = tone,
                modifier = Modifier.widthIn(max = width.dp * 0.78f),
                onClick = onOutput,
            )
            Spacer(Modifier.height(3.dp * fit))
            // The arrows point to the song before and after in every language, so their places stay as well.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * fit)) {
                    RoundButton(WearIcons.Previous, stringResource(R.string.previous), 42.dp * fit, onClick = { previous(context, onWatch) })
                    // Keep the same footprint while buffering so the surrounding controls never jump.
                    Box(Modifier.size(64.dp * fit), contentAlignment = Alignment.Center) {
                        RoundButton(
                            icon = if (playing) WearIcons.Pause else WearIcons.Play,
                            label = if (playing) stringResource(R.string.pause) else stringResource(R.string.play),
                            size = 58.dp * fit,
                            filled = true,
                            accent = tone,
                            subLabel = if (volumeMode) stringResource(R.string.volume) else stringResource(R.string.seek),
                            onClick = { toggle(context, now, onWatch) },
                            onDoubleClick = {
                                volumeMode = !volumeMode
                                rotaryRemainder = 0f
                                lastTurn = 0L
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                        )
                        if (loading) Spinner(64.dp * fit, tone.copy(alpha = 0.8f))
                    }
                    RoundButton(WearIcons.Next, stringResource(R.string.next), 42.dp * fit, onClick = { PhoneLink.command(context, WearProtocol.Command.NEXT) })
                }
            }
            Spacer(Modifier.height(8.dp * fit))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * fit)) {
                if (now.savable) RoundButton(
                    icon = if (now.liked) WearIcons.HeartFilled else WearIcons.Heart,
                    label = if (now.liked) stringResource(R.string.unlike) else stringResource(R.string.like),
                    size = 32.dp * fit,
                    tint = if (now.liked) WearColors.Green else WearColors.Text,
                    onClick = { PhoneLink.command(context, WearProtocol.Command.LIKE) },
                )
                RoundButton(WearIcons.Queue, stringResource(R.string.queue), 32.dp * fit, onClick = onQueue)
                RoundButton(WearIcons.More, stringResource(R.string.more), 32.dp * fit, onClick = onMore)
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
private fun SpeakerChip(text: String, onWatch: Boolean, tone: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (onWatch) tone.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        WearIcon(if (onWatch) WearIcons.Watch else WearIcons.Phone, if (onWatch) tone else WearColors.TextDim, 12.dp)
        Spacer(Modifier.width(4.dp))
        Text(text, color = if (onWatch) tone else WearColors.TextDim, fontFamily = Montserrat, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The time over the revealed cover, or over a note when the song has none. A tap brings the controls
 * back, as a swipe up does.
 */
@Composable
private fun CoverClockOverlay(modifier: Modifier, hasArtwork: Boolean, onClose: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            // A dark edge at the top, so the time reads on a light cover.
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.25f to Color.Transparent))
            .clickable(interactionSource = null, indication = null, onClick = onClose),
    ) {
        if (!hasArtwork) WearIcon(WearIcons.Note, WearColors.TextDim, 48.dp)
        TimeText()
    }
}

/**
 * The song's progress as an arc along the round screen's edge. While [moving] it goes on by one pixel
 * at a time and is drawn without the rest of the page; [since] is the report [position] counts from.
 */
@Composable
private fun ProgressRing(tone: Color, durationMs: Long, moving: Boolean, since: Any, position: () -> Long) {
    fun share() = if (durationMs > 0) (position().toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val progress = remember { Animatable(share()) }
    val pixels = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() } * PI.toFloat()
    WhileInFront(since, durationMs, moving) {
        if (abs(share() - progress.value) * pixels > RING_JUMP_PX) progress.animateTo(share(), tween(250))
        progress.snapTo(share())
        while (moving && progress.value < 1f) {
            delay((durationMs / pixels).toLong().coerceAtLeast(MOTION_STEP_MS))
            progress.snapTo(share())
        }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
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
        if (progress.value > 0f) {
            drawArc(
                color = tone,
                startAngle = -90f,
                sweepAngle = 360f * progress.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** The width of the screen for which the page is laid out. */
private const val FULL_WIDTH_DP = 225f

/** A change of the progress larger than this many pixels is a seek or another song, to which the ring glides. */
private const val RING_JUMP_PX = 4f
