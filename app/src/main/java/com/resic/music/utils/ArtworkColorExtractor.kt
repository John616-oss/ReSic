package com.resic.music.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ArtworkPalette(
    val primary: Color,
    val secondary: Color
)

object ArtworkColorExtractor {
    private val fallbackPalettes = listOf(
        ArtworkPalette(Color(0xFF3E1C2A), Color(0xFF1B1120)),
        ArtworkPalette(Color(0xFF2F1D32), Color(0xFF131122)),
        ArtworkPalette(Color(0xFF442029), Color(0xFF1D1418)),
        ArtworkPalette(Color(0xFF2A2139), Color(0xFF11131E)),
        ArtworkPalette(Color(0xFF3A1E24), Color(0xFF1A1116))
    )

    fun fallbackFor(seed: String): ArtworkPalette {
        val idx = abs(seed.hashCode()) % fallbackPalettes.size
        return fallbackPalettes[idx]
    }

    suspend fun extract(
        context: Context,
        artworkUri: String?,
        seed: String
    ): ArtworkPalette = withContext(Dispatchers.IO) {
        val fallback = fallbackFor(seed)
        if (artworkUri.isNullOrBlank()) return@withContext fallback

        val bitmap = runCatching {
            val request = ImageRequest.Builder(context)
                .data(artworkUri)
                .size(32)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull() ?: return@withContext fallback

        extractFromBitmap(bitmap) ?: fallback
    }

    private fun extractFromBitmap(bitmap: Bitmap): ArtworkPalette? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        var bestScore = -1f
        var domR = 62f
        var domG = 28f
        var domB = 42f
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var count = 0

        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha >= 128) {
                    val r = ((pixel ushr 16) and 0xFF).toFloat()
                    val g = ((pixel ushr 8) and 0xFF).toFloat()
                    val b = (pixel and 0xFF).toFloat()
                    sumR += r
                    sumG += g
                    sumB += b
                    count++

                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val chroma = maxC - minC
                    val lum = 0.299f * r + 0.587f * g + 0.114f * b
                    val lumWeight = if (lum in 28f..225f) 1.0f else 0.25f
                    val score = (chroma + 24f) * lumWeight
                    if (score > bestScore) {
                        bestScore = score
                        domR = r
                        domG = g
                        domB = b
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0) return null
        val avgR = sumR / count
        val avgG = sumG / count
        val avgB = sumB / count

        return ArtworkPalette(
            primary = darkenForAmoled(domR, domG, domB, 0.44f),
            secondary = darkenForAmoled(avgR, avgG, avgB, 0.22f)
        )
    }

    private fun darkenForAmoled(r: Float, g: Float, b: Float, factor: Float): Color {
        val mr = ((r * factor + 28f * (1f - factor)) / 255f).coerceIn(0f, 1f)
        val mg = ((g * factor + 14f * (1f - factor)) / 255f).coerceIn(0f, 1f)
        val mb = ((b * factor + 22f * (1f - factor)) / 255f).coerceIn(0f, 1f)
        return Color(red = mr, green = mg, blue = mb, alpha = 1f)
    }
}
