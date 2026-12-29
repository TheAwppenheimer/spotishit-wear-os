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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.wear.compose.foundation.lazy.items
import com.music.spotui.wear.NowState
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.R
import com.music.spotui.wear.shared.WearProtocol
import java.util.Locale
import kotlinx.coroutines.delay

/** The sleep timer as it is now: its mode, a [short] text for a list and a [long] one. */
internal class SleepStatus(val mode: Int, val short: String, val long: String)

/** The sleep timer of [now], which counts down while the page is in front. */
@Composable
internal fun sleepStatus(now: NowState): SleepStatus {
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    WhileInFront(now.sleepMode, now.sleepLeftMs, now.positionAtMs) {
        clock = System.currentTimeMillis()
        while (now.sleep(clock) == NowState.SLEEP_TIME) {
            delay(now.sleepLeft(clock) % 1_000L + 20L)
            clock = System.currentTimeMillis()
        }
    }
    val off = stringResource(R.string.off)
    return when (val mode = now.sleep(clock)) {
        NowState.SLEEP_TIME -> clockText(now.sleepLeft(clock)).let { SleepStatus(mode, it, stringResource(R.string.sleep_in).replace("{}", it)) }
        NowState.SLEEP_SONG -> SleepStatus(mode, stringResource(R.string.end_of_song), stringResource(R.string.sleep_after_song))
        else -> SleepStatus(mode, off, off)
    }
}

/** A time such as 3:07 or 1:02:45. */
internal fun clockText(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0L) + 500L) / 1_000L
    val hours = seconds / 3_600L
    return if (hours == 0L) {
        String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L)
    } else {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, seconds / 60L % 60L, seconds % 60L)
    }
}

private val MINUTES = listOf(5, 10, 15, 30, 45, 60, 90)

/** Stops the music after a time or at the end of the song: the phone's own sleep timer. */
@Composable
fun SleepScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val now by PhoneLink.now.collectAsState()
    val status = sleepStatus(now)
    fun send(choice: String) = PhoneLink.command(context, WearProtocol.Command.SLEEP + choice)
    ListScreen(stringResource(R.string.sleep_timer)) {
        if (status.mode != NowState.SLEEP_OFF) {
            item { Message(status.long, WearIcons.Timer) }
            item { ListRow(stringResource(R.string.turn_off), icon = WearIcons.Remove) { send("off") } }
        }
        if (status.mode == NowState.SLEEP_TIME) {
            item { ListRow(stringResource(R.string.plus_5_minutes)) { send("+5") } }
            item { ListRow(stringResource(R.string.plus_15_minutes)) { send("+15") } }
        }
        item {
            ListRow(stringResource(R.string.end_of_song), selected = status.mode == NowState.SLEEP_SONG) {
                send("song")
                onDone()
            }
        }
        items(MINUTES) { minutes ->
            ListRow(stringResource(R.string.minutes).replace("{}", "$minutes")) {
                send("$minutes")
                onDone()
            }
        }
    }
}
