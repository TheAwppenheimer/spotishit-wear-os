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
package com.music.spotui.wear.shared

/**
 * What the phone app and the watch app say to each other over the Wear OS Data Layer. Compiled into
 * both apps, so the two always agree.
 *
 * - The phone publishes the playing song as one data item at [NOW_PATH] (fields in [Now]).
 * - The watch sends short commands as messages to [COMMAND_PATH] (values in [Command]).
 * - Requests that need an answer (lists, a pick, a recognition, lyrics) go to [REQUEST_PATH] as JSON with
 *   an `id`; the phone answers on [REPLY_PATH] with the same `id`.
 * - When the watch is the speaker it reads the song's audio from the phone over a channel opened
 *   on [STREAM_PATH]: one request line of JSON, then the phone writes an HTTP/1.1 response with the
 *   requested byte range.
 */
object WearProtocol {
    const val NOW_PATH = "/spotishit/now"
    const val COMMAND_PATH = "/spotishit/command"
    const val REQUEST_PATH = "/spotishit/request"
    const val REPLY_PATH = "/spotishit/reply"
    const val STREAM_PATH = "/spotishit/stream"

    /** Capability the phone app declares in res/values/wear.xml, so the watch finds it. */
    const val PHONE_CAPABILITY = "spotishit_phone"

    /** Capability the watch app declares, so the phone knows a watch app is installed. */
    const val WATCH_CAPABILITY = "spotishit_watch"

    /** Fields of the now-playing data item. */
    object Now {
        const val TITLE = "title"
        const val ARTIST = "artist"
        const val ALBUM = "album"
        const val TRACK_ID = "trackId"
        const val DURATION_MS = "durationMs"
        const val POSITION_MS = "positionMs"
        /** Phone wall clock (ms) at which [POSITION_MS] was read. */
        const val POSITION_AT = "positionAt"
        const val PLAYING = "playing"
        /** How fast the position moves while playing; missing from phones that do not report it. */
        const val SPEED = "speed"
        const val LOADING = "loading"
        const val LIKED = "liked"
        /** False for a song that cannot be liked; missing from phones that do not report it. */
        const val SAVABLE = "savable"
        const val SHUFFLE = "shuffle"
        /** 0 off, 1 list, 2 once, 3 track. */
        const val REPEAT = "repeat"
        /** "phone" or "watch": which device plays the sound. */
        const val SPEAKER = "speaker"
        /** The current row of the phone's queue. */
        const val ROW = "row"
        /** JSON array of the current song and the songs after it (see [QueueRow]). */
        const val QUEUE = "queue"
        const val COVER = "cover"
        const val COVER_KEY = "coverKey"
        /** The cover's main colour as an ARGB int, for the watch's backdrop. */
        const val ACCENT = "accent"
        const val CONNECTED = "connected"
        const val STAMP = "stamp"
        /** What the phone app understands beyond the first protocol: [EDITS] or more; missing from older ones. */
        const val VERSION = "v"
        /** The sleep timer: 0 off, 1 a time, 2 the end of the song. */
        const val SLEEP = "sleep"
        /** What was left of a sleep timer with a time at [POSITION_AT]. */
        const val SLEEP_LEFT_MS = "sleepLeft"
        /** How long the music fades out before the sleep timer stops it. */
        const val SLEEP_FADE_MS = "sleepFade"

        /** The [VERSION] from which the phone has the sleep timer, queue edits and shortcuts. */
        const val EDITS = 1
    }

    /** Keys of one queue row in [Now.QUEUE]. */
    object QueueRow {
        const val ROW = "row"
        const val TRACK_ID = "id"
        const val TITLE = "t"
        const val ARTIST = "a"
        const val ALBUM = "al"
        const val DURATION_MS = "d"
        /**
         * The part of the queue the song is in: 1 for songs added by hand, 2 for the list that plays.
         * A song moves within its part only. Missing for a song that cannot be moved or removed.
         */
        const val GROUP = "g"
    }

    /** Command messages; a value after a colon is the command's argument. */
    object Command {
        const val TOGGLE = "toggle"
        const val PLAY = "play"
        const val PAUSE = "pause"
        const val NEXT = "next"
        const val PREVIOUS = "previous"
        const val LIKE = "like"
        const val SHUFFLE = "shuffle"
        const val REPEAT = "repeat"
        /** `seek:<ms>`. */
        const val SEEK = "seek:"
        /** Adjust the phone media volume by one system step. */
        const val VOLUME_UP = "volume:up"
        const val VOLUME_DOWN = "volume:down"
        /** `row:<index>`: play that row of the queue. */
        const val ROW = "row:"
        /** The watch becomes the speaker; the phone pauses and keeps the queue. */
        const val SPEAKER_WATCH = "speaker:watch"
        /** `speaker:phone:<row>:<ms>`: the phone plays again from that row and position. */
        const val SPEAKER_PHONE = "speaker:phone:"
        /** `watch:ended:<row>`: the watch finished that row; the phone moves to the next one. */
        const val WATCH_ENDED = "watch:ended:"
        /** `watch:skip:<row>`: the watch could not play that row; the phone moves past it. */
        const val WATCH_SKIP = "watch:skip:"
        /** The watch played the song of "Repeat once" again; the phone switches that mode off. */
        const val WATCH_REPEATED = "watch:repeated"
        /** `watch:state:<playing 0|1>:<ms>`: the watch's own play state while it is the speaker. */
        const val WATCH_STATE = "watch:state:"
        /** `sleep:<minutes>`, `sleep:+<minutes>` for more time, `sleep:song` or `sleep:off`. */
        const val SLEEP = "sleep:"
        /** Sent when the watch app opens, so the phone publishes a fresh state. */
        const val HELLO = "hello"
        /**
         * `hello:<stamp>`: the same from a watch app that names the state it holds ([Now.STAMP]) and
         * counts the position with [Now.SPEED] and not while [Now.LOADING]. The phone publishes only
         * when it has something newer.
         */
        const val HELLO_HOLDING = "hello:"
    }

    /** Request kinds. */
    object Request {
        const val CHILDREN = "children"
        const val PLAY = "play"
        const val SEARCH = "search"
        const val RECOGNIZE = "recognize"
        const val PLAY_RECOGNIZED = "playRecognized"
        /**
         * Removes the song at `row` of the queue. `trackId` and `title` name the song the watch
         * showed there: the answer has `ok` false when another one has taken its place.
         */
        const val QUEUE_REMOVE = "queueRemove"
        /** Moves the song at `row`, named as for [QUEUE_REMOVE], to the row `to`. */
        const val QUEUE_MOVE = "queueMove"
        /** Liked Songs and the playlists, with the ones pinned in the phone's library first. */
        const val SHORTCUTS = "shortcuts"
        /** Plays the whole list `item`, in random order when shuffle is on. */
        const val PLAY_LIST = "playList"
        /**
         * The lyrics of the song named by `trackId`, `title`, `artist`, `album` and `durationMs`;
         * the answer has the fields in [Lyrics]. A phone app without it answers with an `error`.
         */
        const val LYRICS = "lyrics"
    }

    /** Fields of the answer to [Request.LYRICS]. A song without lyrics has no [LINES]. */
    object Lyrics {
        /** True when every line has its time. */
        const val SYNCED = "synced"
        /** JSON array of the lines, in order. */
        const val LINES = "lines"
        const val TEXT = "t"
        /** When the line starts in the song, with the listener's timing already counted in. */
        const val START_MS = "ms"
    }

    /** The root of the library tree the watch browses; the same tree the car shows. */
    const val ROOT = "root"
}
