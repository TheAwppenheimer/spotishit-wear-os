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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which line of the lyrics is sung, and when the next one is due. */
class LyricsTest {
    private val lyrics = Lyrics(true, listOf(LyricsLine("One", 5_000), LyricsLine("Two", 8_000), LyricsLine("Both", 8_000), LyricsLine("End", 12_000)))

    @Test
    fun aLineIsSungFromItsStartToTheNextOne() {
        assertEquals(-1, lyrics.lineAt(0))
        assertEquals(0, lyrics.lineAt(5_000 - Lyrics.LEAD_MS))
        assertEquals(0, lyrics.lineAt(7_000))
        assertEquals(2, lyrics.lineAt(8_000))
        assertEquals(3, lyrics.lineAt(100_000))
    }

    @Test
    fun theNextLineIsWaitedFor() {
        assertEquals(5_000 - Lyrics.LEAD_MS, lyrics.untilNext(0))
        assertEquals(1_000 - Lyrics.LEAD_MS, lyrics.untilNext(7_000))
        assertNull(lyrics.untilNext(12_000))
    }
}
