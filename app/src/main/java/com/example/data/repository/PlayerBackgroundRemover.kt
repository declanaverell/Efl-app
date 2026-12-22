package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import coil.size.Size
import coil.transform.Transformation
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

enum class VariantCropMode(val keySuffix: String) {
    BASE_PORTRAIT("base"),
    TOTW_ACTION("totw"),
    ICON_HERO("icon"),
    ONE_OF_ONE_MYTHIC("1of1")
}

/**
 * Isolates ONLY the footballer and their kit on a transparent background:
 * 1) If the bitmap is already a transparent studio cutout PNG, skips ML Kit and tight-trims.
 * 2) Otherwise runs on-device ML Kit Selfie Segmentation (offline, no API key) to strip away
 *    stadium, pitch grass, crowds, and ground backgrounds with smooth feathered edges,
 *    then tight-crops around the player silhouette so only the player & kit show.
 * 3) Applies variant-specific framing so special/1-of-1 cards feel distinct even on close-ups.
 */
class PlayerBackgroundRemover(
    private val alreadyCutout: Boolean = false,
    private val cropMode: VariantCropMode = VariantCropMode.BASE_PORTRAIT
) : Transformation {

    override val cacheKey: String =
        if (alreadyCutout) "champ_trim_v3_${cropMode.keySuffix}" else "champ_cutout_v3_${cropMode.keySuffix}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val working = if (input.config == Bitmap.Config.ARGB_8888 && !isHardware(input)) {
            input
        } else {
            input.copy(Bitmap.Config.ARGB_8888, false)
        }

        // Studio cutouts (strCutout / strRender) already have alpha transparency
        val isolated = if (alreadyCutout || hasMeaningfulTransparency(working)) {
            trimTransparentBounds(working)
        } else {
            val scaled = scaleDownIfNeeded(working, maxDim = 640)
            val segmented = runSelfieSegmentation(scaled)
            if (segmented != null) {
                trimTransparentBounds(segmented)
            } else {
                // Soft-feathered portrait fallback keeps real player photos visible even on emulators without ML Kit Play Services
                softOvalPortraitMask(scaled)
            }
        }

        return applyVariantFraming(isolated, cropMode)
    }

    private fun isHardware(bmp: Bitmap): Boolean {
        return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE
    }

    private fun hasMeaningfulTransparency(bmp: Bitmap): Boolean {
        if (!bmp.hasAlpha()) return false
        val w = bmp.width
        val h = bmp.height
        if (w < 8 || h < 8) return false

        var transparentCount = 0
        var sampleCount = 0
        val stepX = max(1, w / 16)
        val stepY = max(1, h / 16)

        for (x in 0 until w step stepX) {
            if (Color.alpha(bmp.getPixel(x, 0)) < 200) transparentCount++
            if (Color.alpha(bmp.getPixel(x, min(h - 1, 2))) < 200) transparentCount++
            sampleCount += 2
        }
        for (y in 0 until h step stepY) {
            if (Color.alpha(bmp.getPixel(0, y)) < 200) transparentCount++
            if (Color.alpha(bmp.getPixel(w - 1, y)) < 200) transparentCount++
            sampleCount += 2
        }
        return sampleCount > 0 && (transparentCount.toFloat() / sampleCount.toFloat()) >= 0.28f
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val largest = max(w, h)
        if (largest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(bmp, max(1, (w * ratio).toInt()), max(1, (h * ratio).toInt()), true)
    }

    private fun runSelfieSegmentation(src: Bitmap): Bitmap? {
        return try {
            val mask = synchronized(segmenterLock) {
                val inputImage = InputImage.fromBitmap(src, 0)
                Tasks.await(segmenter.process(inputImage), 7L, TimeUnit.SECONDS)
            }
            val maskWidth = mask.width
            val maskHeight = mask.height
            val buffer: ByteBuffer = mask.buffer
            buffer.order(ByteOrder.nativeOrder())
            buffer.rewind()

            val srcW = src.width
            val srcH = src.height
            val pixels = IntArray(srcW * srcH)
            src.getPixels(pixels, 0, srcW, 0, 0, srcW, srcH)

            val conf = FloatArray(maskWidth * maskHeight)
            for (i in conf.indices) {
                conf[i] = if (buffer.remaining() >= 4) buffer.float else 0f
            }

            var foregroundPixels = 0
            val totalPixels = srcW * srcH

            for (y in 0 until srcH) {
                val my = min(maskHeight - 1, (y * maskHeight) / srcH)
                val maskRow = my * maskWidth
                val pixRow = y * srcW
                for (x in 0 until srcW) {
                    val mx = min(maskWidth - 1, (x * maskWidth) / srcW)
                    val raw = conf[maskRow + mx]
                    // Crisp smoothstep feathering strips stadium/grass/crowd cleanly around kit edges
                    val t = ((raw - 0.30f) / 0.36f).coerceIn(0f, 1f)
                    val smoothAlpha = t * t * (3f - 2f * t)
                    val idx = pixRow + x
                    val orig = pixels[idx]
                    val newAlpha = (Color.alpha(orig) * smoothAlpha).toInt().coerceIn(0, 255)
                    if (newAlpha > 64) foregroundPixels++
                    pixels[idx] = (orig and 0x00FFFFFF) or (newAlpha shl 24)
                }
            }

            val coverage = foregroundPixels.toFloat() / totalPixels.toFloat()
            if (coverage < 0.04f) return null

            val out = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, srcW, 0, 0, srcW, srcH)
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun trimTransparentBounds(bmp: Bitmap): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val a = (pixels[row + x] ushr 24) and 0xFF
                if (a > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX <= minX || maxY <= minY) return bmp

        val padX = ((maxX - minX) * 0.03f).toInt()
        val padTop = ((maxY - minY) * 0.03f).toInt()
        val rect = Rect(
            max(0, minX - padX),
            max(0, minY - padTop),
            min(w, maxX + padX + 1),
            min(h, maxY + 1)
        )
        val cw = rect.width()
        val ch = rect.height()
        if (cw <= 0 || ch <= 0) return bmp
        return if (rect.left == 0 && rect.top == 0 && cw == w && ch == h) bmp
        else Bitmap.createBitmap(bmp, rect.left, rect.top, cw, ch)
    }

    private fun applyVariantFraming(bmp: Bitmap, mode: VariantCropMode): Bitmap {
        val w = bmp.width
        val h = bmp.height
        if (w < 40 || h < 40) return bmp
        return when (mode) {
            VariantCropMode.BASE_PORTRAIT -> bmp
            VariantCropMode.TOTW_ACTION -> {
                // Slightly tighter dynamic waist-up zoom so action kits pop
                val cropH = (h * 0.90f).toInt().coerceAtLeast(1)
                val cropW = (w * 0.94f).toInt().coerceAtLeast(1)
                val left = ((w - cropW) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(bmp, left, 0, cropW, cropH)
            }
            VariantCropMode.ICON_HERO -> {
                // Dramatic upper-torso hero framing
                val cropH = (h * 0.84f).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(bmp, 0, 0, w, cropH)
            }
            VariantCropMode.ONE_OF_ONE_MYTHIC -> {
                // Iconic close-up framing centered on player face, crest, and kit
                val cropH = (h * 0.78f).toInt().coerceAtLeast(1)
                val cropW = (w * 0.90f).toInt().coerceAtLeast(1)
                val left = ((w - cropW) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(bmp, left, 0, cropW, cropH)
            }
        }
    }

    /**
     * Soft elliptical fade-out mask used only when on-device ML Kit segmentation is unavailable
     * (e.g., an emulator without Play Services). Eliminates hard rectangular box edges while
     * keeping the real footballer photo clearly visible.
     */
    private fun softOvalPortraitMask(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val cx = w * 0.5f
        val cy = h * 0.48f
        val rx = w * 0.47f
        val ry = h * 0.52f
        for (y in 0 until h) {
            val dy = (y - cy) / ry
            val dy2 = dy * dy
            val row = y * w
            for (x in 0 until w) {
                val dx = (x - cx) / rx
                val dist = kotlin.math.sqrt(dx * dx + dy2)
                val alphaFactor = when {
                    y > h * 0.88f -> (1f - ((y - h * 0.88f) / (h * 0.12f))).coerceIn(0f, 1f)
                    dist <= 0.74f -> 1f
                    dist >= 1.0f -> 0f
                    else -> {
                        val t = (1f - (dist - 0.74f) / 0.26f).coerceIn(0f, 1f)
                        t * t * (3f - 2f * t)
                    }
                }
                val idx = row + x
                val orig = pixels[idx]
                val a = (Color.alpha(orig) * alphaFactor).toInt().coerceIn(0, 255)
                pixels[idx] = (orig and 0x00FFFFFF) or (a shl 24)
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private companion object {
        val segmenterLock = Any()
        val segmenter by lazy {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .enableRawSizeMask()
                .build()
            Segmentation.getClient(options)
        }
    }
}
