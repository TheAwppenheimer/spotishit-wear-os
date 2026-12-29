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

import com.google.android.gms.wearable.DataMap
import com.music.spotui.wear.shared.WearProtocol
import com.music.spotui.wear.ui.clockText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the watch reads of the phone's report about the song. */
class NowStateTest {
    @Test
    fun aSongThatCannotBeLikedHasNoHeart() {
        val map = DataMap()
        assertTrue("a phone that does not report it", PhoneLink.parse(map).savable)
        map.putBoolean(WearProtocol.Now.SAVABLE, false)
        assertFalse(PhoneLink.parse(map).savable)
    }

    @Test
    fun anEpisodePlayedFasterMovesFaster() {
        val map = DataMap()
        assertEquals("a phone that does not report it", 1f, PhoneLink.parse(map).speed)
        map.putFloat(WearProtocol.Now.SPEED, 1.5f)
        val now = NowState(playing = true, positionMs = 10_000L, positionAtMs = 1_000L, durationMs = 3_600_000L, speed = PhoneLink.parse(map).speed)
        assertEquals(40_000L, now.positionNow(21_000L))
    }

    @Test
    fun aPhoneWithoutTheNewFunctionsIsNotAskedForThem() {
        val map = DataMap()
        assertFalse(PhoneLink.parse(map).edits)
        assertEquals(NowState.SLEEP_OFF, PhoneLink.parse(map).sleep())
        map.putInt(WearProtocol.Now.VERSION, WearProtocol.Now.EDITS)
        assertTrue(PhoneLink.parse(map).edits)
    }

    @Test
    fun theSleepTimerCountsDownOnTheWatch() {
        val now = NowState(positionAtMs = 1_000L, sleepMode = NowState.SLEEP_TIME, sleepLeftMs = 60_000L)
        assertEquals(40_000L, now.sleepLeft(21_000L))
        assertEquals(NowState.SLEEP_TIME, now.sleep(21_000L))
        assertEquals("over before the phone says so", NowState.SLEEP_OFF, now.sleep(61_000L))
        assertEquals("has no time", NowState.SLEEP_SONG, now.copy(sleepMode = NowState.SLEEP_SONG).sleep(90_000L))
        assertEquals("0:05", clockText(5_100L))
        assertEquals("1:02:45", clockText(3_765_000L))
    }

    @Test
    fun theTileIsDrawnAgainForEveryChangeItShows() {
        assertTrue("a new process does not know what the tile shows", SpotishitTile.shows(NowState()))
        val song = NowState(title = "Song", artist = "One", playing = true)
        SpotishitTile.shows(song)
        assertFalse("another position", SpotishitTile.shows(song.copy(positionMs = 9_000L, liked = true)))
        assertTrue("paused right after the song began", SpotishitTile.shows(song.copy(playing = false)))
        assertTrue("a cover version", SpotishitTile.shows(song.copy(artist = "Two", playing = false)))
    }
}
