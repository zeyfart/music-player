package com.example.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

@Immutable
data class DynamicCoverPalette(
    val sourceKey: String,
    val primary: Color,
    val secondary: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val accent: Color,
    val swatches: List<Color>
)

/**
 * Lightweight, coroutine-offloaded Material You color analyzer for album covers,
 * video thumbnails, and live station/channel artwork.
 */
object AlbumColorExtractor {

    suspend fun extractPalette(
        sourceKey: String,
        thumbnailFile: File?,
        fallbackAccentHex: String? = null
    ): DynamicCoverPalette? = withContext(Dispatchers.Default) {
        if (thumbnailFile != null && thumbnailFile.exists() && thumbnailFile.length() > 0L) {
            val bitmap = decodeSampledBitmap(thumbnailFile)
            if (bitmap != null) {
                try {
                    val extracted = analyzeBitmap(sourceKey, bitmap)
                    if (extracted != null) return@withContext extracted
                } finally {
                    bitmap.recycle()
                }
            }
        }

        val fallbackHex = fallbackAccentHex?.takeIf { it.isNotBlank() } ?: return@withContext null
        buildFromSeedColor(sourceKey, parseHexColorSafe(fallbackHex))
    }

    private fun decodeSampledBitmap(file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 96) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            if (raw.width > 48 || raw.height > 48) {
                val scaled = Bitmap.createScaledBitmap(raw, 48, 48, true)
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun analyzeBitmap(sourceKey: String, bitmap: Bitmap): DynamicCoverPalette? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Quantize into 5-bit per channel buckets (15-bit RGB)
        val bucketCounts = HashMap<Int, Int>(256)
        val bucketRedSum = HashMap<Int, Long>(256)
        val bucketGreenSum = HashMap<Int, Long>(256)
        val bucketBlueSum = HashMap<Int, Long>(256)

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 180) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            bucketCounts[key] = (bucketCounts[key] ?: 0) + 1
            bucketRedSum[key] = (bucketRedSum[key] ?: 0L) + r
            bucketGreenSum[key] = (bucketGreenSum[key] ?: 0L) + g
            bucketBlueSum[key] = (bucketBlueSum[key] ?: 0L) + b
        }

        if (bucketCounts.isEmpty()) return null

        data class Swatch(
            val argb: Int,
            val count: Int,
            val hue: Float,
            val sat: Float,
            val light: Float
        )

        val hsl = FloatArray(3)
        val swatches = bucketCounts.entries.map { (key, count) ->
            val r = (bucketRedSum[key]!! / count).toInt().coerceIn(0, 255)
            val g = (bucketGreenSum[key]!! / count).toInt().coerceIn(0, 255)
            val b = (bucketBlueSum[key]!! / count).toInt().coerceIn(0, 255)
            val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            ColorUtils.colorToHSL(argb, hsl)
            Swatch(
                argb = argb,
                count = count,
                hue = hsl[0],
                sat = hsl[1],
                light = hsl[2]
            )
        }

        val totalPixels = pixels.size.toFloat().coerceAtLeast(1f)
        val vibrantBest = swatches
            .filter { it.light in 0.14f..0.88f }
            .maxByOrNull { s ->
                val popWeight = (s.count / totalPixels) * 1.4f
                val chromaWeight = s.sat * 2.2f
                val midLightWeight = 1f - kotlin.math.abs(s.light - 0.52f)
                popWeight + chromaWeight + midLightWeight * 0.6f
            } ?: swatches.maxByOrNull { it.count } ?: return null

        val dominantBest = swatches
            .filter { it.light in 0.10f..0.90f }
            .maxByOrNull { s ->
                (s.count / totalPixels) * 2.6f + s.sat * 0.9f
            } ?: vibrantBest

        val secondaryBest = swatches
            .filter { s ->
                val hueDiff = kotlin.math.abs(s.hue - vibrantBest.hue).let { d ->
                    if (d > 180f) 360f - d else d
                }
                hueDiff >= 28f && s.light in 0.16f..0.86f
            }
            .maxByOrNull { s ->
                (s.count / totalPixels) * 1.2f + s.sat * 1.8f
            }

        val primaryColor = normalizeChromaColor(vibrantBest.argb, minSat = 0.45f, targetLight = 0.50f)
        val dominantColor = normalizeChromaColor(dominantBest.argb, minSat = 0.35f, targetLight = 0.46f)
        val secondaryColor = if (secondaryBest != null) {
            normalizeChromaColor(secondaryBest.argb, minSat = 0.42f, targetLight = 0.56f)
        } else {
            shiftHue(primaryColor, 34f)
        }

        val heroStart = adjustLightness(primaryColor, 0.56f, minSat = 0.48f)
        val heroEnd = adjustLightness(secondaryColor, 0.44f, minSat = 0.52f)
        val accent = adjustLightness(primaryColor, 0.54f, minSat = 0.62f)

        val previewSwatches = listOf(
            heroStart,
            primaryColor,
            secondaryColor,
            dominantColor,
            heroEnd
        ).distinctBy { it.toArgb() }

        return DynamicCoverPalette(
            sourceKey = sourceKey,
            primary = primaryColor,
            secondary = secondaryColor,
            heroStart = heroStart,
            heroEnd = heroEnd,
            accent = accent,
            swatches = previewSwatches
        )
    }

    fun buildFromSeedColor(sourceKey: String, seed: Color): DynamicCoverPalette {
        val base = normalizeChromaColor(seed.toArgb(), minSat = 0.52f, targetLight = 0.50f)
        val sec = shiftHue(base, 28f)
        val heroStart = adjustLightness(base, 0.58f, minSat = 0.55f)
        val heroEnd = adjustLightness(sec, 0.44f, minSat = 0.58f)
        return DynamicCoverPalette(
            sourceKey = sourceKey,
            primary = base,
            secondary = sec,
            heroStart = heroStart,
            heroEnd = heroEnd,
            accent = base,
            swatches = listOf(heroStart, base, sec, heroEnd)
        )
    }

    private fun normalizeChromaColor(argb: Int, minSat: Float, targetLight: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceIn(minSat, 0.92f)
        hsl[2] = ((hsl[2] * 0.55f) + (targetLight * 0.45f)).coerceIn(0.28f, 0.72f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun adjustLightness(color: Color, targetLight: Float, minSat: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = hsl[1].coerceAtLeast(minSat).coerceAtMost(0.94f)
        hsl[2] = targetLight.coerceIn(0.18f, 0.84f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun shiftHue(color: Color, degrees: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[0] = (hsl[0] + degrees + 360f) % 360f
        hsl[1] = hsl[1].coerceIn(0.45f, 0.90f)
        return Color(ColorUtils.HSLToColor(hsl))
    }
}
