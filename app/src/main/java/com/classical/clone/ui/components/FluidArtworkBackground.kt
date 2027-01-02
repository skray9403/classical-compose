package com.classical.clone.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin

/**
 * Empirically-calibrated AGSL RuntimeShader (API 33+) reproducing Apple Music Lyrics &
 * Apple Music Classical fluid moving backgrounds:
 * - 4 layered rotating/orbiting copies of the pre-blurred album artwork (125%, 80%, 50%, 25%)
 * - Quadratic radial twist warp (derived from Apple Music Web LyricsScene)
 * - Dual measured angular speeds: slow base (~5.7 deg/s) + fast orbiting lobes (~21.5 deg/s Lyrics,
 *   ~30 deg/s = 12s anti-phase breathing cycle in Classical)
 * - Paused speed slowdown (~0.25x, matching 1000151293.mp4)
 * - Mode-specific luminance shaping:
 *   - Lyrics: luminous pastel L in [0.48, 0.64] with zero black veil
 *   - Classical: concert-hall upper L in [0.17, 0.275] + lower vignette L in [0.11, 0.17]
 *   - Standard Player: rich L in [0.22, 0.42]
 */
private const val FLUID_ARTWORK_AGSL = """
uniform shader uArt;
uniform float2 uResolution;
uniform float2 uArtSize;
uniform float uTime;
uniform float uLyricsWeight;
uniform float uClassicalWeight;

float2 rot2d(float2 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(p.x * c - p.y * s, p.x * s + p.y * c);
}

half3 sampleLayer(float2 uvCentered, float scale, float angle, float2 orbit) {
    float2 q = rot2d(uvCentered - orbit, angle) / scale + float2(0.5, 0.5);
    // Mirror-wrap UV cleanly inside [0.04, 0.96] to avoid border seam artifacts
    float2 wrapped = abs(mod(q, 2.0) - 1.0);
    float2 texCoord = clamp(wrapped, float2(0.03), float2(0.97)) * uArtSize;
    return uArt.eval(texCoord).rgb;
}

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;

    // Aspect-corrected centered coordinates
    float aspect = res.x / res.y;
    float2 p = (uv - float2(0.5, 0.5)) * float2(aspect, 1.0);

    // Quadratic radial twist distortion (Apple Music LyricsScene formula)
    float dist = length(p);
    float twistRadius = 0.85;
    if (dist < twistRadius) {
        float ratio = (twistRadius - dist) / twistRadius;
        float twistAngle = ratio * ratio * mix(-1.85, -2.85, uLyricsWeight);
        p = rot2d(p, twistAngle);
    }

    // Angular speeds (rad/s):
    // Lyrics: base 5.7 deg/s (0.10 rad/s), fast lobe 21.5 deg/s (0.375 rad/s)
    // Classical: base 15 deg/s (0.26 rad/s), anti-phase breathing lobe 30 deg/s (0.524 rad/s = 12s cycle)
    float baseSpeed = mix(0.24, 0.10, uLyricsWeight);
    float orbitSpeed = mix(0.524, 0.375, uLyricsWeight);
    float tBase = uTime * baseSpeed;
    float tOrbit = uTime * orbitSpeed;

    // 4 layered copies of the pre-blurred artwork (125%, 80%, 50%, 25% viewport)
    half3 l1 = sampleLayer(p, 1.25,  tBase,                float2(0.0, 0.0));
    half3 l2 = sampleLayer(p, 0.80, -tBase * 1.35 + 1.1,   float2(0.0, 0.0));
    float2 orb3 = float2(cos(tOrbit) * 0.24, sin(tOrbit) * 0.30);
    float2 orb4 = float2(cos(tOrbit + 3.14159) * 0.28, sin(tOrbit + 3.14159) * 0.24);
    half3 l3 = sampleLayer(p, 0.52,  tOrbit * 0.85,        orb3);
    half3 l4 = sampleLayer(p, 0.34, -tOrbit * 0.65 + 2.2,  orb4);

    // Blend layers softly (smooth liquid field)
    half3 col = l1 * 0.34 + l2 * 0.28 + l3 * 0.22 + l4 * 0.16;

    // Saturation boost (oversaturate so blurred pastel covers stay rich like Apple Music)
    float luma = dot(col, half3(0.2126, 0.7152, 0.0722));
    float satBoost = mix(mix(1.55, 1.48, uClassicalWeight), 2.15, uLyricsWeight);
    col = clamp(mix(half3(luma), col, half(satBoost)), half3(0.0), half3(1.0));

    // Mode-specific perceptual luminance shaping (calibrated to 1000151293.mp4 & 1000151294.mp4)
    float curL = dot(col, half3(0.2126, 0.7152, 0.0722));

    // Target 1: Lyrics mode -> luminous pastel L in [0.48, 0.63], slightly deeper at bottom
    float lyricsTargetL = clamp(curL * 0.52 + 0.34, 0.44, 0.63) * mix(1.04, 0.90, uv.y);
    half3 lyricsCol = col * half(lyricsTargetL / max(curL, 0.04));
    // Gentle pastel lift so very dark covers still glow softly in Lyrics
    lyricsCol = mix(lyricsCol, half3(lyricsTargetL), half(0.08));
    lyricsCol = clamp(lyricsCol, half3(0.0), half3(0.86));

    // Target 2: Classical mode -> concert-hall dark upper [0.16..0.28], anchored lower vignette [0.09..0.15]
    float lowerVignette = smoothstep(0.42, 0.95, uv.y);
    float classicalTargetL = clamp(curL * 0.30 + 0.09, 0.13, 0.27) * mix(1.06, 0.56, lowerVignette);
    half3 classicalCol = clamp(col * half(classicalTargetL / max(curL, 0.04)), half3(0.04), half3(0.55));

    // Target 3: Standard Apple Music / M3E square-art player -> rich mid-dark [0.20..0.38]
    float stdTargetL = clamp(curL * 0.40 + 0.14, 0.18, 0.40) * mix(1.04, 0.72, lowerVignette);
    half3 stdCol = clamp(col * half(stdTargetL / max(curL, 0.04)), half3(0.05), half3(0.68));

    half3 nonLyrics = mix(stdCol, classicalCol, half(uClassicalWeight));
    half3 finalCol = mix(nonLyrics, lyricsCol, half(uLyricsWeight));

    return half4(finalCol, 1.0);
}
"""

@Composable
fun FluidArtworkBackground(
    artworkUri: String?,
    palette: ExtractedBackdropPalette,
    isLyricsOrQueue: Boolean,
    isClassicalStyle: Boolean,
    isPlaying: Boolean,
    isExpanded: Boolean,
    animatedArtEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val blurredBitmap = rememberPreBlurredArtworkBitmap(artworkUri)

    val lyricsWeight by animateFloatAsState(
        targetValue = if (isLyricsOrQueue) 1f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "fluidLyricsWeight",
    )
    val classicalWeight by animateFloatAsState(
        targetValue = if (isClassicalStyle) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "fluidClassicalWeight",
    )

    // Accumulated continuous shader clock: 1.0x playing, 0.25x paused (measured from 1000151293.mp4),
    // paused completely when collapsed or animatedArtEnabled is OFF. Throttled to ~30fps for thermal efficiency.
    var shaderTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isExpanded, isPlaying, animatedArtEnabled) {
        if (!isExpanded || !animatedArtEnabled) return@LaunchedEffect
        var lastNanos = -1L
        var accumStepNanos = 0L
        val speedMultiplier = if (isPlaying) 1.0f else 0.25f
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos < 0L) {
                    lastNanos = frameNanos
                } else {
                    val dtNanos = (frameNanos - lastNanos).coerceIn(0L, 100_000_000L)
                    lastNanos = frameNanos
                    accumStepNanos += dtNanos
                    // ~30fps uniform update (33ms) — buttery smooth for slow fluid motion
                    if (accumStepNanos >= 33_000_000L) {
                        shaderTimeSec += (accumStepNanos / 1_000_000_000f) * speedMultiplier
                        if (shaderTimeSec > 3600f) shaderTimeSec -= 3600f
                        accumStepNanos = 0L
                    }
                }
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && blurredBitmap != null) {
        AgslFluidBackground(
            bitmap = blurredBitmap,
            shaderTimeSec = shaderTimeSec,
            lyricsWeight = lyricsWeight,
            classicalWeight = classicalWeight,
            modifier = modifier,
        )
    } else {
        FallbackMeshBackground(
            palette = palette,
            shaderTimeSec = shaderTimeSec,
            lyricsWeight = lyricsWeight,
            classicalWeight = classicalWeight,
            animatedArtEnabled = animatedArtEnabled,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslFluidBackground(
    bitmap: Bitmap,
    shaderTimeSec: Float,
    lyricsWeight: Float,
    classicalWeight: Float,
    modifier: Modifier = Modifier,
) {
    val runtimeShader = remember { RuntimeShader(FLUID_ARTWORK_AGSL) }
    val bitmapShader = remember(bitmap) {
        BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
    }
    val shaderBrush = remember(runtimeShader) { ShaderBrush(runtimeShader) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                runtimeShader.setInputShader("uArt", bitmapShader)
                runtimeShader.setFloatUniform("uArtSize", bitmap.width.toFloat(), bitmap.height.toFloat())
                onDrawBehind {
                    runtimeShader.setFloatUniform("uResolution", size.width, size.height)
                    runtimeShader.setFloatUniform("uTime", shaderTimeSec)
                    runtimeShader.setFloatUniform("uLyricsWeight", lyricsWeight)
                    runtimeShader.setFloatUniform("uClassicalWeight", classicalWeight)
                    drawRect(brush = shaderBrush)
                }
            },
    )
}

@Composable
private fun FallbackMeshBackground(
    palette: ExtractedBackdropPalette,
    shaderTimeSec: Float,
    lyricsWeight: Float,
    classicalWeight: Float,
    animatedArtEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseTop = if (classicalWeight > 0.5f && lyricsWeight < 0.5f) palette.classicalTopLobe else palette.vibrantTop
    val baseMid = if (classicalWeight > 0.5f && lyricsWeight < 0.5f) palette.dominantDeep else palette.dominantDeep
    val baseBot = if (classicalWeight > 0.5f && lyricsWeight < 0.5f) palette.classicalBottomBase else palette.scrimBottom

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to baseTop,
                    0.48f to baseMid,
                    1.0f to baseBot,
                ),
            )
            .drawWithCache {
                val w = size.width
                val h = size.height
                val r1 = maxOf(w, h) * 0.72f
                val r2 = maxOf(w, h) * 0.68f
                val b1 = Brush.radialGradient(
                    colors = listOf(palette.vibrantTop, Color.Transparent),
                    center = Offset.Zero,
                    radius = r1,
                )
                val b2 = Brush.radialGradient(
                    colors = listOf(palette.secondaryGlow, Color.Transparent),
                    center = Offset.Zero,
                    radius = r2,
                )
                onDrawBehind {
                    if (animatedArtEnabled) {
                        val phase = shaderTimeSec * 0.524f
                        val intensity = 0.38f + 0.24f * lyricsWeight
                        translate(
                            left = w * (0.28f + 0.24f * cos(phase)),
                            top = h * (0.22f + 0.16f * sin(phase)),
                        ) {
                            drawCircle(brush = b1, radius = r1, center = Offset.Zero, alpha = intensity)
                        }
                        translate(
                            left = w * (0.74f + 0.22f * cos(phase + 3.14159f)),
                            top = h * (0.58f + 0.20f * sin(phase + 3.14159f)),
                        ) {
                            drawCircle(brush = b2, radius = r2, center = Offset.Zero, alpha = intensity * 0.92f)
                        }
                    }
                }
            },
    )
}
