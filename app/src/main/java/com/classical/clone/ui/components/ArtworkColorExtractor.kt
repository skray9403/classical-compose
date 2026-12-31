package com.classical.clone.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.classical.clone.data.ArtworkPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Apple Music-grade real bitmap color extractor for the Now Playing backdrop.
 * Samples the actual loaded album artwork into a 36x36 grid, clusters dominant + vibrant +
 * complementary hues in HSV space, and clamps luminance so white typography & controls always
 * maintain high contrast without washing out.
 */
@Immutable
data class ExtractedBackdropPalette(
    val dominantDeep: Color,
    val vibrantTop: Color,
    val secondaryGlow: Color,
    val scrimBottom: Color,
)

private object ArtworkPaletteCache {
    private val cache = ConcurrentHashMap<String, ExtractedBackdropPalette>()
    fun get(uri: String): ExtractedBackdropPalette? = cache[uri]
    fun put(uri: String, palette: ExtractedBackdropPalette) {
        if (cache.size > 128) cache.clear()
        cache[uri] = palette
    }
}

@Composable
fun rememberExtractedBackdropPalette(
    artwork: ArtworkPalette,
): ExtractedBackdropPalette {
    val context = LocalContext.current
    val fallback = remember(artwork.primary, artwork.secondary, artwork.accent) {
        ExtractedBackdropPalette(
            dominantDeep = artwork.primary,
            vibrantTop = artwork.secondary,
            secondaryGlow = artwork.accent,
            scrimBottom = darkenColor(artwork.primary, 0.55f),
        )
    }

    var extracted by remember(artwork.uri) {
        mutableStateOf(artwork.uri?.let { ArtworkPaletteCache.get(it) } ?: fallback)
    }

    LaunchedEffect(artwork.uri) {
        val uri = artwork.uri
        if (uri.isNullOrBlank()) {
            extracted = fallback
            return@LaunchedEffect
        }
        ArtworkPaletteCache.get(uri)?.let {
            extracted = it
            return@LaunchedEffect
        }
        val computed = extractFromUri(context, uri) ?: fallback
        ArtworkPaletteCache.put(uri, computed)
        extracted = computed
    }

    return extracted
}

private suspend fun extractFromUri(
    context: Context,
    uri: String,
): ExtractedBackdropPalette? = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(48, 48)
            .allowHardware(false)
            .build()
        val result = Coil.imageLoader(context).execute(request) as? SuccessResult ?: return@runCatching null
        val bmp = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
        withContext(Dispatchers.Default) {
            analyzeBitmap(bmp)
        }
    }.getOrNull()
}

private fun analyzeBitmap(bitmap: Bitmap): ExtractedBackdropPalette {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = max(1, w / 24)
    val stepY = max(1, h / 24)

    // 12 hue buckets (30 deg each) + neutral bucket
    val bucketCount = FloatArray(12)
    val bucketHueSin = FloatArray(12)
    val bucketHueCos = FloatArray(12)
    val bucketSat = FloatArray(12)
    val bucketVal = FloatArray(12)
    val hsv = FloatArray(3)

    var rSum = 0.0
    var gSum = 0.0
    var bSum = 0.0
    var totalPixels = 0

    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val px = bitmap.getPixel(x, y)
            val a = AndroidColor.alpha(px)
            if (a >= 128) {
                val r = AndroidColor.red(px)
                val g = AndroidColor.green(px)
                val b = AndroidColor.blue(px)
                rSum += r
                gSum += g
                bSum += b
                totalPixels++

                AndroidColor.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                // Weight chroma pixels higher for vibrant lobes, ignore near-black/near-white noise
                if (sat > 0.14f && v > 0.12f && v < 0.96f) {
                    val idx = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                    val weight = 0.5f + sat * 1.8f + (if (v in 0.25f..0.82f) 0.6f else 0.1f)
                    val rad = Math.toRadians(hsv[0].toDouble())
                    bucketCount[idx] += weight
                    bucketHueSin[idx] += (kotlin.math.sin(rad) * weight).toFloat()
                    bucketHueCos[idx] += (kotlin.math.cos(rad) * weight).toFloat()
                    bucketSat[idx] += sat * weight
                    bucketVal[idx] += v * weight
                }
            }
            x += stepX
        }
        y += stepY
    }

    if (totalPixels == 0) {
        return ExtractedBackdropPalette(
            dominantDeep = Color(0xFF14161D),
            vibrantTop = Color(0xFF222634),
            secondaryGlow = Color(0xFF2D3346),
            scrimBottom = Color(0xFF0A0B0F),
        )
    }

    // Average color fallback for monochrome / desaturated covers
    val avgHsv = FloatArray(3)
    AndroidColor.RGBToHSV(
        (rSum / totalPixels).toInt().coerceIn(0, 255),
        (gSum / totalPixels).toInt().coerceIn(0, 255),
        (bSum / totalPixels).toInt().coerceIn(0, 255),
        avgHsv,
    )

    // Pick top primary hue bucket
    var bestIdx = -1
    var bestWeight = 0f
    for (i in 0 until 12) {
        if (bucketCount[i] > bestWeight) {
            bestWeight = bucketCount[i]
            bestIdx = i
        }
    }

    // Pick secondary hue bucket at least 2 buckets (~60 deg) away for rich Apple Music 2-tone depth
    var secondIdx = -1
    var secondWeight = 0f
    if (bestIdx >= 0) {
        for (i in 0 until 12) {
            val dist = min(abs(i - bestIdx), 12 - abs(i - bestIdx))
            if (dist >= 2 && bucketCount[i] > secondWeight) {
                secondWeight = bucketCount[i]
                secondIdx = i
            }
        }
    }

    fun bucketColor(idx: Int, targetSatMin: Float, targetSatMax: Float, targetVal: Float): Color {
        if (idx < 0 || bucketCount[idx] <= 0.01f) {
            return hsvToCompose(
                h = avgHsv[0],
                s = avgHsv[1].coerceIn(0.06f, 0.35f),
                v = targetVal,
            )
        }
        val wSum = bucketCount[idx]
        var hue = Math.toDegrees(kotlin.math.atan2(bucketHueSin[idx].toDouble(), bucketHueCos[idx].toDouble())).toFloat()
        if (hue < 0f) hue += 360f
        val sat = (bucketSat[idx] / wSum).coerceIn(targetSatMin, targetSatMax)
        return hsvToCompose(h = hue, s = sat, v = targetVal)
    }

    val dominantDeep = bucketColor(bestIdx, targetSatMin = 0.28f, targetSatMax = 0.68f, targetVal = 0.22f)
    val vibrantTop = bucketColor(bestIdx, targetSatMin = 0.35f, targetSatMax = 0.78f, targetVal = 0.34f)
    val secondaryGlow = if (secondIdx >= 0 && secondWeight > bestWeight * 0.22f) {
        bucketColor(secondIdx, targetSatMin = 0.32f, targetSatMax = 0.76f, targetVal = 0.30f)
    } else {
        bucketColor(bestIdx, targetSatMin = 0.24f, targetSatMax = 0.62f, targetVal = 0.28f)
    }
    val scrimBottom = bucketColor(bestIdx, targetSatMin = 0.25f, targetSatMax = 0.60f, targetVal = 0.11f)

    return ExtractedBackdropPalette(
        dominantDeep = dominantDeep,
        vibrantTop = vibrantTop,
        secondaryGlow = secondaryGlow,
        scrimBottom = scrimBottom,
    )
}

private fun hsvToCompose(h: Float, s: Float, v: Float): Color {
    val argb = AndroidColor.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    return Color(argb)
}

private fun darkenColor(color: Color, factor: Float): Color {
    return Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
