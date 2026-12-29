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

import android.app.RemoteInput
import android.content.Intent
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.input.RemoteInputIntentHelper
import androidx.wear.input.wearableExtender
import com.music.spotui.wear.NowState
import com.music.spotui.wear.PhoneLink
import com.music.spotui.wear.R
import com.music.spotui.wear.WatchSettings
import com.music.spotui.wear.playback.WatchSpeaker
import com.music.spotui.wear.shared.WearProtocol
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** One entry of a library list the phone sent. */
private data class LibraryEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val browsable: Boolean,
    val playable: Boolean,
    val pinned: Boolean,
)

private fun entriesOf(items: String): List<LibraryEntry> {
    val list = JSONArray(items)
    return (0 until list.length()).map { i ->
        val row = list.getJSONObject(i)
        LibraryEntry(
            id = row.optString("id"),
            title = row.optString("title"),
            subtitle = row.optString("subtitle"),
            browsable = row.optBoolean("browsable"),
            playable = row.optBoolean("playable"),
            pinned = row.optBoolean("pinned"),
        )
    }
}

/**
 * A folder of the phone's library, the same tree the car shows: Home, Library, Podcasts and
 * Downloads at the top, then playlists, albums, artists and their songs.
 */
@Composable
fun LibraryScreen(id: String, title: String, onOpen: (String, String) -> Unit, onPlayed: () -> Unit) {
    EntriesScreen(
        title = title,
        kind = WearProtocol.Request.CHILDREN,
        argument = "parent",
        value = id,
        empty = stringResource(R.string.nothing_here),
        emptyIcon = WearIcons.Folder,
        onOpen = onOpen,
        onPlayed = onPlayed,
    )
}

/** Liked Songs and the playlists, with those pinned in the phone's library first; a tap plays one. */
@Composable
fun ShortcutsScreen(onPlayed: () -> Unit) {
    EntriesScreen(
        title = stringResource(R.string.playlists),
        kind = WearProtocol.Request.SHORTCUTS,
        argument = "for",
        value = "watch",
        empty = stringResource(R.string.nothing_here),
        emptyIcon = WearIcons.Queue,
        onOpen = { _, _ -> },
        onPlayed = onPlayed,
        play = WearProtocol.Request.PLAY_LIST,
    )
}

/**
 * What the phone finds for a spoken or typed text, in the order of the phone's own search. The
 * text is entered on the system's input page, which opens by itself the first time.
 */
@Composable
fun SearchScreen(onOpen: (String, String) -> Unit, onPlayed: () -> Unit) {
    val label = stringResource(R.string.search)
    var query by rememberSaveable { mutableStateOf("") }
    var asked by rememberSaveable { mutableStateOf(false) }
    val input = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.let(RemoteInput::getResultsFromIntent)?.getCharSequence(QUERY)?.toString()?.trim()
        if (!text.isNullOrEmpty()) query = text
    }
    val ask = {
        runCatching { input.launch(searchInput(label)) }
            .onFailure { Log.w("SpotishitWear", "No text input: ${it.javaClass.simpleName}") }
        Unit
    }
    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        ask()
    }
    EntriesScreen(
        title = label,
        kind = WearProtocol.Request.SEARCH,
        argument = "query",
        value = query,
        empty = stringResource(R.string.no_results),
        emptyIcon = WearIcons.Search,
        onOpen = onOpen,
        onPlayed = onPlayed,
    ) {
        item {
            ListRow(
                title = query.ifEmpty { stringResource(R.string.search_detail) },
                icon = WearIcons.Search,
                selected = true,
                onClick = ask,
            )
        }
    }
}

private const val QUERY = "query"

/** Opens the watch's own input page, with its keyboard and dictation. */
private fun searchInput(label: String): Intent {
    val field = RemoteInput.Builder(QUERY).setLabel(label).wearableExtender {
        setEmojisAllowed(false)
        setInputActionType(EditorInfo.IME_ACTION_SEARCH)
    }.build()
    return RemoteInputIntentHelper.createActionRemoteInputIntent().also {
        RemoteInputIntentHelper.putRemoteInputsExtra(it, listOf(field))
        RemoteInputIntentHelper.putTitleExtra(it, label)
    }
}

/**
 * The entries the phone answers to a request of [kind] whose [argument] is [value], below [head].
 * A tap opens a folder or plays an entry with a request of the kind [play]. Nothing is asked while [value] is empty. The answer is kept
 * with the page, so it is still there after the display was dimmed or a folder was opened.
 */
@Composable
private fun EntriesScreen(
    title: String,
    kind: String,
    argument: String,
    value: String,
    empty: String,
    emptyIcon: ImageVector,
    onOpen: (String, String) -> Unit,
    onPlayed: () -> Unit,
    play: String = WearProtocol.Request.PLAY,
    head: ScalingLazyListScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by rememberSaveable(value) { mutableStateOf<String?>(null) }
    val entries = remember(items) { items?.let(::entriesOf) }
    var failed by remember(value) { mutableStateOf(false) }
    var attempt by remember(value) { mutableIntStateOf(0) }
    var starting by remember(value) { mutableStateOf("") }
    var refused by remember(value) { mutableStateOf("") }
    LaunchedEffect(value, attempt) {
        if (value.isEmpty() || items != null) return@LaunchedEffect
        failed = false
        val list = PhoneLink.request(context, JSONObject().put("kind", kind).put(argument, value))?.optJSONArray("items")
        if (list == null) failed = true else items = list.toString()
    }
    ListScreen(title) {
        head()
        when {
            value.isEmpty() -> Unit
            failed -> item {
                Message(stringResource(R.string.load_failed), WearIcons.Phone, stringResource(R.string.try_again)) { attempt++ }
            }
            entries == null -> item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { Spinner() }
            }
            entries.isEmpty() -> item { Message(empty, emptyIcon) }
            else -> items(entries) { entry ->
                ListRow(
                    title = entry.title,
                    subtitle = when (entry.id) {
                        starting -> stringResource(R.string.starting_on_phone)
                        refused -> stringResource(R.string.load_failed)
                        else -> entry.subtitle
                    },
                    icon = when {
                        entry.pinned -> WearIcons.Pin
                        entry.browsable -> WearIcons.Folder
                        play == WearProtocol.Request.PLAY_LIST -> WearIcons.Queue
                        else -> WearIcons.Note
                    },
                ) {
                    if (entry.browsable) {
                        onOpen(entry.id, entry.title)
                    } else if (entry.playable) {
                        starting = entry.id
                        refused = ""
                        scope.launch {
                            val reply = PhoneLink.request(context, JSONObject().put("kind", play).put("item", entry.id))
                            if (reply?.optBoolean("ok") == true) return@launch onPlayed()
                            // Another entry may have been tapped since.
                            if (starting == entry.id) {
                                starting = ""
                                refused = entry.id
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Search, lyrics, playlists, library, recognition, output, the sleep timer, shuffle, repeat and whether lyrics keep the screen on. */
@Composable
fun MoreScreen(
    onSearch: () -> Unit,
    onLyrics: () -> Unit,
    onPlaylists: () -> Unit,
    onLibrary: () -> Unit,
    onRecognize: () -> Unit,
    onOutput: () -> Unit,
    onSleep: () -> Unit,
) {
    val context = LocalContext.current
    val now by PhoneLink.now.collectAsState()
    ListScreen("Spotishit") {
        item { ListRow(stringResource(R.string.search), stringResource(R.string.search_detail), WearIcons.Search, onClick = onSearch) }
        item { ListRow(stringResource(R.string.lyrics), stringResource(R.string.lyrics_detail), WearIcons.Lyrics, onClick = onLyrics) }
        if (now.edits) {
            item { ListRow(stringResource(R.string.playlists), icon = WearIcons.Queue, onClick = onPlaylists) }
        }
        item { ListRow(stringResource(R.string.your_library), stringResource(R.string.library_detail), WearIcons.Library, onClick = onLibrary) }
        item { ListRow(stringResource(R.string.whats_this_song), stringResource(R.string.recognize_detail), WearIcons.Mic, onClick = onRecognize) }
        item {
            ListRow(
                title = stringResource(R.string.play_on),
                subtitle = if (now.onWatch) stringResource(R.string.this_watch) else stringResource(R.string.your_phone),
                icon = if (now.onWatch) WearIcons.Watch else WearIcons.Phone,
                onClick = onOutput,
            )
        }
        if (now.edits) {
            item {
                val sleep = sleepStatus(now)
                ListRow(
                    title = stringResource(R.string.sleep_timer),
                    subtitle = sleep.short,
                    icon = WearIcons.Timer,
                    selected = sleep.mode != NowState.SLEEP_OFF,
                    onClick = onSleep,
                )
            }
        }
        item {
            ListRow(
                title = stringResource(R.string.shuffle),
                subtitle = if (now.shuffle) stringResource(R.string.on) else stringResource(R.string.off),
                icon = WearIcons.Shuffle,
                selected = now.shuffle,
            ) { PhoneLink.command(context, WearProtocol.Command.SHUFFLE) }
        }
        item {
            ListRow(
                title = stringResource(R.string.repeat),
                subtitle = when (now.repeat) {
                    1 -> stringResource(R.string.repeat_list)
                    2 -> stringResource(R.string.repeat_once)
                    3 -> stringResource(R.string.repeat_track)
                    else -> stringResource(R.string.off)
                },
                icon = WearIcons.Repeat,
                selected = now.repeat != 0,
            ) { PhoneLink.command(context, WearProtocol.Command.REPEAT) }
        }
        item {
            val stayOn by WatchSettings.lyricsScreenOn(context).collectAsState()
            ListRow(
                title = stringResource(R.string.keep_screen_on),
                subtitle = stringResource(R.string.lyrics) + " · " + stringResource(if (stayOn) R.string.on else R.string.off),
                icon = WearIcons.Watch,
                selected = stayOn,
            ) { WatchSettings.setLyricsScreenOn(context, !stayOn) }
        }
    }
}

/** Where the sound plays: the phone, or the watch's own speaker or Bluetooth headphones. */
@Composable
fun OutputScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val now by PhoneLink.now.collectAsState()
    val speaker by WatchSpeaker.state.collectAsState()
    ListScreen(stringResource(R.string.play_on)) {
        item {
            ListRow(
                title = stringResource(R.string.your_phone),
                subtitle = stringResource(R.string.your_phone_detail),
                icon = WearIcons.Phone,
                selected = !now.onWatch,
            ) {
                if (now.onWatch) {
                    if (speaker.active) {
                        WatchSpeaker.handBack(context)
                    } else {
                        PhoneLink.command(context, WearProtocol.Command.SPEAKER_PHONE + "${now.row}:${now.positionNow()}")
                    }
                }
                onDone()
            }
        }
        item {
            ListRow(
                title = stringResource(R.string.this_watch),
                subtitle = stringResource(R.string.this_watch_detail),
                icon = WearIcons.Watch,
                selected = now.onWatch,
            ) {
                if (!speaker.active) WatchSpeaker.begin(context)
                onDone()
            }
        }
        item {
            Message(stringResource(R.string.output_note))
        }
    }
}
