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

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cache a small blurred image so the GPU need not blur the entire display every frame. */
@Composable
fun ArtworkBackground(cover: Bitmap?, tone: Color, reveal: () -> Float) {
    val blurred by produceState<Bitmap?>(null, cover) {
        value = null
        if (cover != null) value = withContext(Dispatchers.Default) { blurredCover(cover) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val base = blurred ?: cover
        if (base != null) {
            Image(
                bitmap = base.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.55f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (cover != null) {
            Image(
                bitmap = cover.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal() },
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    0f to tone.copy(alpha = 0.08f),
                    0.55f to Color.Black.copy(alpha = 0.07f),
                    1f to Color.Black.copy(alpha = 0.30f),
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - reveal() }.background(
                Brush.radialGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Black.copy(alpha = 0.50f),
                    1f to Color.Black.copy(alpha = 0.86f),
                ),
            ),
        )
    }
}

private fun blurredCover(source: Bitmap): Bitmap {
    val size = 48
    val small = Bitmap.createScaledBitmap(source, size, size, true)
    var pixels = IntArray(size * size)
    small.getPixels(pixels, 0, size, 0, 0, size, size)
    var output = IntArray(pixels.size)
    // Three small box passes approximate a soft blur.
    repeat(3) {
        for (y in 0 until size) for (x in 0 until size) {
            var red = 0
            var green = 0
            var blue = 0
            var count = 0
            for (dy in -2..2) for (dx in -2..2) {
                val pixel = pixels[(y + dy).coerceIn(0, size - 1) * size + (x + dx).coerceIn(0, size - 1)]
                red += (pixel shr 16) and 255
                green += (pixel shr 8) and 255
                blue += pixel and 255
                count++
            }
            output[y * size + x] = android.graphics.Color.rgb(red / count, green / count, blue / count)
        }
        val swap = pixels
        pixels = output
        output = swap
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
