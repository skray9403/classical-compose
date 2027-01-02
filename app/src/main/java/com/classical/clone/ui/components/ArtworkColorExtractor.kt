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
 * Apple Music / Apple Music Classical empirically-calibrated bitmap color extractor.
 * - Samples the full artwork for vibrant + complementary lobes
 * - Samples the bottom 30% band for the Full-Bleed lower scrim, preserving luminous mid-tones
 *   (L in [0.44, 0.54]) on light/pastel covers instead of crushing them to dark brown
 * - Extracts Classical concert-hall upper accent (L ~0.24) & deep lower anchor (L ~0.13)
 */
@Immutable
data class ExtractedBackdropPalette(
    val dominantDeep: Color,
    val vibrantTop: Color,
    val secondaryGlow: Color,
    val scrimBottom: Color,
    val fullBleedScrim: Color = dominantDeep,
    val classicalTopLobe: Color = vibrantTop,
    val classicalBottomBase: Color = scrimBottom,
)

private object ArtworkPaletteCache {
    private val cache = ConcurrentHashMap<String, ExtractedBackdropPalette>()
    private val blurredBitmapCache = ConcurrentHashMap<String, Bitmap>()

    fun get(uri: String): ExtractedBackdropPalette? = cache[uri]
    fun put(uri: String, palette: ExtractedBackdropPalette) {
        if (cache.size > 128) cache.clear()
        cache[uri] = palette
    }

    fun getBlurredBitmap(uri: String): Bitmap? = blurredBitmapCache[uri]
    fun putBlurredBitmap(uri: String, bmp: Bitmap) {
        if (blurredBitmapCache.size > 24) blurredBitmapCache.clear()
        blurredBitmapCache[uri] = bmp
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
            fullBleedScrim = artwork.primary,
            classicalTopLobe = artwork.accent,
            classicalBottomBase = darkenColor(artwork.primary, 0.45f),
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

/**
 * Loads a tiny 64x64 software bitmap of the artwork and applies a fast 2-pass box blur
 * off the main thread for the AGSL RuntimeShader fluid background.
 */
@Composable
fun rememberPreBlurredArtworkBitmap(
    uri: String?,
): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) {
        mutableStateOf(uri?.let { ArtworkPaletteCache.getBlurredBitmap(it) })
    }

    LaunchedEffect(uri) {
        if (uri.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        ArtworkPaletteCache.getBlurredBitmap(uri)?.let {
            bitmap = it
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(uri)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request) as? SuccessResult
                    ?: return@runCatching null
                val raw = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                withContext(Dispatchers.Default) {
                    val scaled = Bitmap.createScaledBitmap(raw, 64, 64, true)
                    fastBoxBlur(scaled, radius = 6, passes = 2)
                }
            }.getOrNull()
        }
        if (loaded != null) {
            ArtworkPaletteCache.putBlurredBitmap(uri, loaded)
            bitmap = loaded
        }
    }

    return bitmap
}

private fun fastBoxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)

    repeat(passes) {
        // Horizontal pass
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                for (kx in x0..x1) {
                    val c = pixels[rowOff + kx]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                    count++
                }
                temp[rowOff + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
            }
        }
        // Vertical pass
        for (x in 0 until w) {
            for (y in 0 until h) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                val y0 = max(0, y - radius)
                val y1 = min(h - 1, y + radius)
                for (ky in y0..y1) {
                    val c = temp[ky * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                    count++
                }
                pixels[y * w + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
            }
        }
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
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

    // Bottom 30% band accumulator for Full-Bleed lower scrim (matches Apple Music Lover #878391)
    val bottomStartY = (h * 0.70f).toInt().coerceIn(0, h - 1)
    var botR = 0.0
    var botG = 0.0
    var botB = 0.0
    var botCount = 0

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

                if (y >= bottomStartY) {
                    botR += r
                    botG += g
                    botB += b
                    botCount++
                }

                AndroidColor.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                if (sat > 0.14f && v > 0.12f && v < 0.96f) {
                    val idx = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                    val weight = 0.5f + sat * 1.8f + (if (v in 0.25f..0.85f) 0.6f else 0.1f)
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
            dominantDeep = Color(0xFF1E222E),
            vibrantTop = Color(0xFF2D3346),
            secondaryGlow = Color(0xFF3A4259),
            scrimBottom = Color(0xFF12141B),
            fullBleedScrim = Color(0xFF2A2E3A),
            classicalTopLobe = Color(0xFF3C3626),
            classicalBottomBase = Color(0xFF1B1716),
        )
    }

    val avgR = (rSum / totalPixels).toInt().coerceIn(0, 255)
    val avgG = (gSum / totalPixels).toInt().coerceIn(0, 255)
    val avgB = (bSum / totalPixels).toInt().coerceIn(0, 255)
    val avgHsv = FloatArray(3)
    AndroidColor.RGBToHSV(avgR, avgG, avgB, avgHsv)

    var bestIdx = -1
    var bestWeight = 0f
    for (i in 0 until 12) {
        if (bucketCount[i] > bestWeight) {
            bestWeight = bucketCount[i]
            bestIdx = i
        }
    }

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

    // Bottom-band HSL calculation for Apple Music Full-Bleed lower scrim:
    // Light/pastel covers clamp to L in [0.44, 0.53] (matching Lover #878391, L=53.5%)
    // Dark/moody covers clamp to L in [0.16, 0.34]
    val fullBleedScrim = if (botCount > 0) {
        val br = (botR / botCount).toFloat() / 255f
        val bg = (botG / botCount).toFloat() / 255f
        val bb = (botB / botCount).toFloat() / 255f
        val hsl = rgbToHsl(br, bg, bb)
        val clampedL = if (hsl[2] > 0.45f) {
            hsl[2].coerceIn(0.45f, 0.535f)
        } else {
            hsl[2].coerceIn(0.16f, 0.36f)
        }
        val clampedS = if (hsl[2] > 0.45f) {
            hsl[1].coerceIn(0.05f, 0.24f)
        } else {
            hsl[1].coerceIn(0.08f, 0.42f)
        }
        hslToCompose(hsl[0], clampedS, clampedL)
    } else {
        bucketColor(bestIdx, targetSatMin = 0.14f, targetSatMax = 0.38f, targetVal = 0.34f)
    }

    val dominantDeep = bucketColor(bestIdx, targetSatMin = 0.26f, targetSatMax = 0.65f, targetVal = 0.32f)
    val vibrantTop = bucketColor(bestIdx, targetSatMin = 0.35f, targetSatMax = 0.78f, targetVal = 0.46f)
    val secondaryGlow = if (secondIdx >= 0 && secondWeight > bestWeight * 0.20f) {
        bucketColor(secondIdx, targetSatMin = 0.32f, targetSatMax = 0.76f, targetVal = 0.42f)
    } else {
        bucketColor(bestIdx, targetSatMin = 0.24f, targetSatMax = 0.62f, targetVal = 0.36f)
    }
    val scrimBottom = bucketColor(bestIdx, targetSatMin = 0.20f, targetSatMax = 0.50f, targetVal = 0.18f)

    // Classical concert-hall targets (measured from 1000151293.mp4: TL/TR #66631c L~25%, Bot #2b211f L~14%)
    val classicalTopLobe = bucketColor(bestIdx, targetSatMin = 0.35f, targetSatMax = 0.68f, targetVal = 0.34f)
    val classicalBottomBase = bucketColor(
        if (secondIdx >= 0) secondIdx else bestIdx,
        targetSatMin = 0.16f,
        targetSatMax = 0.34f,
        targetVal = 0.18f,
    )

    return ExtractedBackdropPalette(
        dominantDeep = dominantDeep,
        vibrantTop = vibrantTop,
        secondaryGlow = secondaryGlow,
        scrimBottom = scrimBottom,
        fullBleedScrim = fullBleedScrim,
        classicalTopLobe = classicalTopLobe,
        classicalBottomBase = classicalBottomBase,
    )
}

private fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) * 0.5f
    if (maxC == minC) return floatArrayOf(0f, 0f, l)
    val d = maxC - minC
    val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
    val h = when (maxC) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return floatArrayOf(h, s, l)
}

private fun hslToCompose(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = l - c * 0.5f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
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
