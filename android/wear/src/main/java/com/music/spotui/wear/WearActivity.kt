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

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import com.music.spotui.wear.ui.AmbientNowPlayingScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.music.spotui.wear.shared.WearProtocol
import com.music.spotui.wear.ui.LibraryScreen
import com.music.spotui.wear.ui.LyricsScreen
import com.music.spotui.wear.ui.MoreScreen
import com.music.spotui.wear.ui.NowPlayingScreen
import com.music.spotui.wear.ui.OutputScreen
import com.music.spotui.wear.ui.QueueScreen
import com.music.spotui.wear.ui.RecognizeScreen
import com.music.spotui.wear.ui.SearchScreen
import com.music.spotui.wear.ui.ShortcutsScreen
import com.music.spotui.wear.ui.SleepScreen
import com.music.spotui.wear.ui.WearTheme

/**
 * Spotishit on the watch: Now Playing, the queue, lyrics, search, playlists, the phone's library,
 * the output choice, the sleep timer and song recognition. A swipe from the left goes back, as everywhere on Wear OS.
 */
class WearActivity : ComponentActivity() {

    /** A page the tile asked for ("recognize"), opened once. */
    private val requested = mutableStateOf<String?>(null)
    private var ambient by mutableStateOf(false)
    private var ambientTime by mutableLongStateOf(System.currentTimeMillis())
    private val ambientObserver by lazy {
        AmbientLifecycleObserver(this, mainExecutor, object : AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                ambientTime = System.currentTimeMillis()
                ambient = true
            }
            override fun onUpdateAmbient() { ambientTime = System.currentTimeMillis() }
            override fun onExitAmbient() { ambient = false }
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(ambientObserver)
        PhoneLink.start(this)
        // An activity that comes back has its pages already; the one of the tile would open a second time.
        if (savedInstanceState == null) requested.value = intent?.getStringExtra(EXTRA_ROUTE)
        setContent {
            // Both outlive the ambient view, which takes the pages off the screen: waking the watch
            // returns to the page that was open, as it was left.
            val nav = rememberSwipeDismissableNavController()
            val pages = rememberSaveableStateHolder()
            if (ambient) {
                AmbientNowPlayingScreen(ambientTime)
                return@setContent
            }
            pages.SaveableStateProvider("pages") {
                WearTheme {
                    val route = requested.value
                    LaunchedEffect(route) {
                        if (route == ROUTE_RECOGNIZE) {
                            nav.navigate("recognize?auto=true")
                            requested.value = null
                        }
                    }
                    SwipeDismissableNavHost(navController = nav, startDestination = "now") {
                        composable("now") {
                            NowPlayingScreen(
                                onQueue = { nav.navigate("queue") },
                                onMore = { nav.navigate("more") },
                                onOutput = { nav.navigate("output") },
                            )
                        }
                        composable("queue") {
                            QueueScreen(onPicked = { nav.popBackStack("now", inclusive = false) })
                        }
                        composable("more") {
                            MoreScreen(
                                onSearch = { nav.navigate("search") },
                                onLyrics = { nav.navigate("lyrics") },
                                onPlaylists = { nav.navigate("playlists") },
                                onSleep = { nav.navigate("sleep") },
                                onLibrary = { nav.navigate(libraryRoute(WearProtocol.ROOT, getString(R.string.your_library))) },
                                onRecognize = { nav.navigate("recognize?auto=true") },
                                onOutput = { nav.navigate("output") },
                            )
                        }
                        composable("lyrics") { LyricsScreen() }
                        composable("playlists") { ShortcutsScreen(onPlayed = { nav.popBackStack("now", inclusive = false) }) }
                        composable("sleep") { SleepScreen(onDone = { nav.popBackStack() }) }
                        composable("search") {
                            SearchScreen(
                                onOpen = { id, title -> nav.navigate(libraryRoute(id, title)) },
                                onPlayed = { nav.popBackStack("now", inclusive = false) },
                            )
                        }
                        composable("output") {
                            OutputScreen(onDone = { nav.popBackStack("now", inclusive = false) })
                        }
                        composable("recognize?auto={auto}") { entry ->
                            RecognizeScreen(
                                autoStart = entry.arguments?.getString("auto") == "true",
                                onPlayed = { nav.popBackStack("now", inclusive = false) },
                            )
                        }
                        composable("library/{id}/{title}") { entry ->
                            LibraryScreen(
                                id = entry.arguments?.getString("id").orEmpty(),
                                title = entry.arguments?.getString("title").orEmpty().trim(),
                                onOpen = { id, title -> nav.navigate(libraryRoute(id, title)) },
                                onPlayed = { nav.popBackStack("now", inclusive = false) },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested.value = intent.getStringExtra(EXTRA_ROUTE)
    }

    override fun onResume() {
        super.onResume()
        PhoneLink.refreshPhone(this)
    }

    private fun libraryRoute(id: String, title: String): String = "library/${Uri.encode(id)}/${Uri.encode(title.ifEmpty { " " })}"

    companion object {
        /** Intent extra naming the page to open. */
        const val EXTRA_ROUTE = "route"
        const val ROUTE_RECOGNIZE = "recognize"
    }
}
