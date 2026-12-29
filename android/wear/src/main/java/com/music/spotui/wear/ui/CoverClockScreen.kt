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

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.music.spotui.wear.R
import kotlinx.coroutines.delay

/** Clock and return control shown over the revealed artwork. */
@Composable
fun CoverClockOverlay(modifier: Modifier, hasArtwork: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    WhileInFront {
        while (true) {
            clock = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val time = DateFormat.getTimeFormat(context).format(clock)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = time,
            color = Color.White,
            fontFamily = Montserrat,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            style = TextStyle(shadow = Shadow(color = Color.Black, blurRadius = 8f)),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 36.dp),
        )
        if (!hasArtwork) Text(stringResource(R.string.no_artwork), color = WearColors.TextDim, fontSize = 13.sp)
        Text(
            text = stringResource(R.string.controls),
            color = Color.White,
            fontFamily = Montserrat,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                .clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}
