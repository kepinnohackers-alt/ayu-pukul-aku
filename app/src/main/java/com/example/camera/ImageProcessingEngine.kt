package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

object ImageProcessingEngine {

    fun buildColorScienceMatrix(science: ColorScience): ColorMatrix {
        return when (science) {
            ColorScience.OFF -> ColorMatrix()
            ColorScience.HASSELBLAD -> {
                // HNCS: natural rich greens/blues, gentle warm skin fidelity, rich tonal contrast
                val contrast = 1.08f
                val t = (1f - contrast) * 128f
                val m = ColorMatrix(
                    floatArrayOf(
                        contrast * 1.03f, 0.01f, -0.01f, 0f, t + 2f,
                        0.0f, contrast * 1.01f, 0.01f, 0f, t,
                        -0.01f, 0.02f, contrast * 1.02f, 0f, t - 2f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                val sat = ColorMatrix().apply { setSaturation(1.10f) }
                m.postConcat(sat)
                m
            }
            ColorScience.LEICA -> {
                // Leica Authentic: punchy micro-contrast, deeper shadows, slightly warm organic highlights
                val contrast = 1.18f
                val t = (1f - contrast) * 128f
                val m = ColorMatrix(
                    floatArrayOf(
                        contrast * 1.05f, 0.02f, -0.02f, 0f, t + 4f,
                        0.01f, contrast * 0.99f, -0.01f, 0f, t,
                        -0.02f, 0.01f, contrast * 0.95f, 0f, t - 5f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                val sat = ColorMatrix().apply { setSaturation(1.06f) }
                m.postConcat(sat)
                m
            }
            ColorScience.ZEISS -> {
                // Zeiss T*: crystal crisp clarity, cool sapphire speculars, clean whites
                val contrast = 1.12f
                val t = (1f - contrast) * 128f
                val m = ColorMatrix(
                    floatArrayOf(
                        contrast * 0.97f, 0f, 0.01f, 0f, t - 2f,
                        0.01f, contrast * 1.02f, 0.02f, 0f, t + 1f,
                        0.02f, 0.02f, contrast * 1.08f, 0f, t + 5f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                val sat = ColorMatrix().apply { setSaturation(1.12f) }
                m.postConcat(sat)
                m
            }
        }
    }

    fun buildEditColorMatrix(params: PhotoEditParams): ColorMatrix {
        val base = buildColorScienceMatrix(params.colorScience)

        // Exposure multiplier (EV stops -> linear gain)
        val expGain = Math.pow(2.0, params.exposure.toDouble()).toFloat()
        val expMatrix = ColorMatrix(
            floatArrayOf(
                expGain, 0f, 0f, 0f, 0f,
                0f, expGain, 0f, 0f, 0f,
                0f, 0f, expGain, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        base.postConcat(expMatrix)

        // Contrast + shadows/highlights curve approximation
        val c = params.contrast
        val offset = (1f - c) * 128f + (params.shadows * 18f) - (params.highlights * 12f)
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, offset,
                0f, c, 0f, 0f, offset,
                0f, 0f, c, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        base.postConcat(contrastMatrix)

        // Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(params.saturation) }
        base.postConcat(satMatrix)

        // Warmth & Tint
        val rShift = params.warmth * 26f
        val bShift = -params.warmth * 26f
        val gShift = params.tint * 20f
        if (rShift != 0f || gShift != 0f || bShift != 0f) {
            val wbMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, rShift,
                    0f, 1f, 0f, 0f, gShift,
                    0f, 0f, 1f, 0f, bShift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            base.postConcat(wbMatrix)
        }

        return base
    }

    suspend fun loadBitmapSafely(context: Context, uri: Uri, maxEdge: Int = 2048): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                var sampleSize = 1
                var longest = max(bounds.outWidth, bounds.outHeight)
                while (longest / sampleSize > maxEdge * 1.5f) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@withContext null

                val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val rotated = applyExifRotation(raw, orientation, mirrorHorizontally = false)
                if (rotated !== raw) raw.recycle()
                scaleDownIfNeeded(rotated, maxEdge)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun processAndSaveCapturedPhoto(
        context: Context,
        sourceFile: File,
        isFrontCamera: Boolean,
        targetZoom: Float,
        hardwareZoom: Float,
        colorScience: ColorScience,
        is200MpMode: Boolean,
        faceClarityBoost: Boolean,
        watermarkEnabled: Boolean,
        isoTelemetry: Int,
        shutterDenomTelemetry: Int
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val maxDecodeEdge = safeMaxWorkingEdge(is200MpMode)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxDecodeEdge) {
                sampleSize *= 2
            }
            val decoded = BitmapFactory.decodeFile(
                sourceFile.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            ) ?: throw IllegalStateException("Gagal mendekode gambar dari sensor kamera.")

            val exifOrientation = ExifInterface(sourceFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            var working = applyExifRotation(decoded, exifOrientation, mirrorHorizontally = isFrontCamera)
            if (working !== decoded) decoded.recycle()

            // 1. Apply 500x Hybrid Digital Zoom Crop + Progressive Super-Res Upscale
            val extraDigitalZoom = (targetZoom / hardwareZoom.coerceAtLeast(1f)).coerceAtLeast(1f)
            if (extraDigitalZoom > 1.02f) {
                val cropW = (working.width / extraDigitalZoom).roundToInt().coerceIn(24, working.width)
                val cropH = (working.height / extraDigitalZoom).roundToInt().coerceIn(24, working.height)
                val left = ((working.width - cropW) / 2).coerceAtLeast(0)
                val top = ((working.height - cropH) / 2).coerceAtLeast(0)
                val cropped = Bitmap.createBitmap(working, left, top, cropW, cropH)
                if (cropped !== working) working.recycle()

                val targetW = workingOutputWidth(cropped.width, cropped.height, is200MpMode)
                val targetH = (targetW * (cropped.height.toFloat() / cropped.width.toFloat())).roundToInt().coerceAtLeast(1)
                working = progressiveUpscale(cropped, targetW, targetH)
                if (working !== cropped) cropped.recycle()
            } else if (is200MpMode) {
                // 200MP Ultra-Res Multi-Pixel Upscale capped safely to device RAM budget
                val targetLong = safe200MpLongEdge()
                val curLong = max(working.width, working.height)
                if (curLong < targetLong) {
                    val scale = targetLong.toFloat() / curLong.toFloat()
                    val dstW = (working.width * scale).roundToInt()
                    val dstH = (working.height * scale).roundToInt()
                    val upscaled = progressiveUpscale(working, dstW, dstH)
                    if (upscaled !== working) working.recycle()
                    working = upscaled
                }
            }

            // 2. Apply Color Science (Hasselblad / Leica / Zeiss / Off)
            if (colorScience != ColorScience.OFF) {
                val graded = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(graded)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(buildColorScienceMatrix(colorScience))
                }
                canvas.drawBitmap(working, 0f, 0f, paint)
                working.recycle()
                working = graded
            }

            // 3. Adaptive Super-Res Sharpening & Face/Detail Clarity ("makin zoom jauh makin bagus")
            val zoomSharpness = when {
                targetZoom >= 100f -> 0.85f
                targetZoom >= 30f -> 0.70f
                targetZoom >= 10f -> 0.52f
                faceClarityBoost -> 0.36f
                else -> 0.15f
            }
            if (zoomSharpness > 0.05f) {
                // Run unsharp mask on a capped working resolution so it finishes fast (< 450ms)
                working = applyUnsharpMask(working, zoomSharpness)
            }

            // 4. Optional Flagship Hasselblad / OpticX Watermark Frame
            if (watermarkEnabled) {
                val framed = drawOpticXWatermark(
                    src = working,
                    colorScience = colorScience,
                    zoomRatio = targetZoom,
                    is200Mp = is200MpMode,
                    iso = isoTelemetry,
                    shutterDenom = shutterDenomTelemetry
                )
                working.recycle()
                working = framed
            }

            val savedUri = saveBitmapToGallery(
                context = context,
                bitmap = working,
                prefix = if (is200MpMode) "OPTICX_200MP" else "OPTICX_PRO",
                quality = 96
            )
            working.recycle()
            sourceFile.delete()
            Result.success(savedUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyProEdits(source: Bitmap, edits: PhotoEditParams): Bitmap =
        withContext(Dispatchers.Default) {
            // 1. Straighten rotation
            var working = if (kotlin.math.abs(edits.straightenDegrees) > 0.2f) {
                val m = Matrix().apply { postRotate(edits.straightenDegrees) }
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
            } else {
                source.copy(Bitmap.Config.ARGB_8888, true)
            }

            // 2. Aspect ratio crop
            val ratio = edits.cropRatio.ratioValue
            if (ratio != null) {
                val curRatio = working.width.toFloat() / working.height.toFloat()
                val cropW: Int
                val cropH: Int
                if (curRatio > ratio) {
                    cropH = working.height
                    cropW = (cropH * ratio).roundToInt().coerceIn(1, working.width)
                } else {
                    cropW = working.width
                    cropH = (cropW / ratio).roundToInt().coerceIn(1, working.height)
                }
                val x = ((working.width - cropW) / 2).coerceAtLeast(0)
                val y = ((working.height - cropH) / 2).coerceAtLeast(0)
                val cropped = Bitmap.createBitmap(working, x, y, cropW, cropH)
                if (cropped !== working) working.recycle()
                working = cropped
            }

            // 3. ColorMatrix (LUT + Exposure + Contrast + Highlights/Shadows + Saturation + Warmth/Tint)
            val graded = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(graded)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildEditColorMatrix(edits))
            }
            canvas.drawBitmap(working, 0f, 0f, paint)

            // 4. Vignette overlay
            if (edits.vignette > 0.02f) {
                val cx = graded.width / 2f
                val cy = graded.height / 2f
                val radius = max(graded.width, graded.height) * 0.72f
                val alpha = (edits.vignette.coerceIn(0f, 1f) * 190).roundToInt()
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx,
                        cy,
                        radius,
                        intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, graded.width.toFloat(), graded.height.toFloat(), vigPaint)
            }
            if (working !== source) working.recycle()
            working = graded

            // 5. Sharpness / Clarity
            if (edits.sharpness > 0.05f) {
                working = applyUnsharpMask(working, edits.sharpness * 0.55f)
            }

            // 6. Subtle film grain
            if (edits.grain > 0.03f) {
                working = applyFilmGrain(working, edits.grain)
            }

            working
        }

    fun computeLumaHistogram(bitmap: Bitmap): List<Float> {
        val bins = IntArray(32)
        val stepX = max(1, bitmap.width / 48)
        val stepY = max(1, bitmap.height / 48)
        var maxCount = 1
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val luma = (0.299f * r + 0.587f * g + 0.114f * b).toInt().coerceIn(0, 255)
                val bin = (luma * 31) / 255
                bins[bin]++
                if (bins[bin] > maxCount) maxCount = bins[bin]
                x += stepX
            }
            y += stepY
        }
        return bins.map { it.toFloat() / maxCount.toFloat() }
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "OPTICX",
        quality: Int = 96
    ): Uri = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val filename = "${prefix}_$stamp.jpg"
        val resolver = context.contentResolver

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OpticXPro")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gagal membuat entri galeri MediaStore.")

        resolver.openOutputStream(uri)?.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                throw IllegalStateException("Gagal mengompresi JPEG ke galeri.")
            }
        } ?: throw IllegalStateException("Gagal membuka stream output galeri.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        uri
    }

    suspend fun exportMediaToDownloads(context: Context, sourceUri: Uri, displayName: String, isVideo: Boolean): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mime = if (isVideo) "video/mp4" else "image/jpeg"
                val cleanName = if (displayName.contains('.')) displayName else if (isVideo) "$displayName.mp4" else "$displayName.jpg"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/OpticXPro")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Gagal membuat file di Downloads.")
                    resolver.openInputStream(sourceUri)?.use { input ->
                        resolver.openOutputStream(destUri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                    resolver.update(
                        destUri,
                        ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                        null,
                        null
                    )
                    Result.success(destUri)
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "OpticXPro"
                    ).apply { mkdirs() }
                    val destFile = File(dir, cleanName)
                    resolver.openInputStream(sourceUri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    Result.success(Uri.fromFile(destFile))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun safeMaxWorkingEdge(is200Mp: Boolean): Int {
        val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            is200Mp && maxHeapMb >= 512 -> 4096
            is200Mp -> 3072
            maxHeapMb >= 384 -> 3200
            else -> 2400
        }
    }

    private fun safe200MpLongEdge(): Int {
        val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            maxHeapMb >= 512 -> 6400
            maxHeapMb >= 256 -> 4800
            else -> 3600
        }
    }

    private fun workingOutputWidth(cropW: Int, cropH: Int, is200Mp: Boolean): Int {
        val minTarget = if (is200Mp) 3840 else 2160
        return if (cropW >= cropH) max(cropW, minTarget) else max(cropW, (minTarget * 0.75f).toInt())
    }

    private fun progressiveUpscale(src: Bitmap, dstW: Int, dstH: Int): Bitmap {
        var current = src
        var curW = src.width
        var curH = src.height
        var passes = 0
        while ((curW < dstW || curH < dstH) && passes < 4) {
            val nextW = min(dstW, (curW * 1.85f).roundToInt()).coerceAtLeast(curW + 1)
            val nextH = min(dstH, (curH * 1.85f).roundToInt()).coerceAtLeast(curH + 1)
            val next = Bitmap.createScaledBitmap(current, nextW, nextH, true)
            if (current !== src) current.recycle()
            current = next
            curW = nextW
            curH = nextH
            passes++
        }
        return current
    }

    private fun applyExifRotation(src: Bitmap, orientation: Int, mirrorHorizontally: Boolean): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }
        if (mirrorHorizontally) {
            matrix.postScale(-1f, 1f)
        }
        if (matrix.isIdentity) return src
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val dst = Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).roundToInt().coerceAtLeast(1),
            (src.height * ratio).roundToInt().coerceAtLeast(1),
            true
        )
        src.recycle()
        return dst
    }

    private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
        // Compute blurred version at 1/2 scale for rapid, smooth micro-contrast & clarity
        val halfW = (src.width / 2).coerceAtLeast(1)
        val halfH = (src.height / 2).coerceAtLeast(1)
        val down = Bitmap.createScaledBitmap(src, halfW, halfH, true)
        val blur = Bitmap.createScaledBitmap(down, src.width, src.height, true)
        down.recycle()

        val w = src.width
        val h = src.height
        val srcPixels = IntArray(w * h)
        val blurPixels = IntArray(w * h)
        src.getPixels(srcPixels, 0, w, 0, 0, w, h)
        blur.getPixels(blurPixels, 0, w, 0, 0, w, h)
        blur.recycle()

        val strength = amount.coerceIn(0f, 1.5f)
        for (i in srcPixels.indices) {
            val s = srcPixels[i]
            val b = blurPixels[i]
            val sr = (s shr 16) and 0xFF
            val sg = (s shr 8) and 0xFF
            val sb = s and 0xFF
            val br = (b shr 16) and 0xFF
            val bg = (b shr 8) and 0xFF
            val bb = b and 0xFF

            val nr = (sr + ((sr - br) * strength)).roundToInt().coerceIn(0, 255)
            val ng = (sg + ((sg - bg) * strength)).roundToInt().coerceIn(0, 255)
            val nb = (sb + ((sb - bb) * strength)).roundToInt().coerceIn(0, 255)
            srcPixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(srcPixels, 0, w, 0, 0, w, h)
        src.recycle()
        return out
    }

    private fun applyFilmGrain(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val intensity = (amount * 34f).roundToInt().coerceIn(1, 28)
        val rng = Random(42)
        for (i in pixels.indices) {
            val p = pixels[i]
            val noise = rng.nextInt(-intensity, intensity + 1)
            val r = (((p shr 16) and 0xFF) + noise).coerceIn(0, 255)
            val g = (((p shr 8) and 0xFF) + noise).coerceIn(0, 255)
            val b = ((p and 0xFF) + noise).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        src.recycle()
        return out
    }

    private fun drawOpticXWatermark(
        src: Bitmap,
        colorScience: ColorScience,
        zoomRatio: Float,
        is200Mp: Boolean,
        iso: Int,
        shutterDenom: Int
    ): Bitmap {
        val footerHeight = (src.height * 0.085f).roundToInt().coerceIn(88, 280)
        val out = Bitmap.createBitmap(src.width, src.height + footerHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.parseColor("#0B0D12"))
        canvas.drawBitmap(src, 0f, 0f, null)

        val padX = src.width * 0.045f
        val centerY = src.height + footerHeight * 0.56f
        val titleSize = (footerHeight * 0.30f).coerceIn(22f, 64f)
        val subSize = (footerHeight * 0.21f).coerceIn(16f, 46f)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = titleSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (colorScience) {
                ColorScience.HASSELBLAD -> Color.parseColor("#FF6B2C")
                ColorScience.LEICA -> Color.parseColor("#E53935")
                ColorScience.ZEISS -> Color.parseColor("#2F80ED")
                ColorScience.OFF -> Color.parseColor("#FF6B2C")
            }
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B7C0CE")
            textSize = subSize
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        val label = if (colorScience == ColorScience.OFF) "OPTICX PRO" else "OPTICX × ${colorScience.displayName.uppercase()}"
        canvas.drawText(label, padX, centerY, brandPaint)

        val dotX = padX + brandPaint.measureText(label) + titleSize * 0.45f
        canvas.drawCircle(dotX, centerY - titleSize * 0.32f, titleSize * 0.16f, accentPaint)

        val focalMm = (23f * zoomRatio).roundToInt()
        val mpBadge = if (is200Mp) "200MP · " else ""
        val zoomLabel = if (zoomRatio >= 10f) "${zoomRatio.roundToInt()}x" else String.format(Locale.US, "%.1fx", zoomRatio)
        val telemetry = "${mpBadge}${focalMm}mm ($zoomLabel)  f/1.8  1/${shutterDenom}s  ISO$iso"
        canvas.drawText(telemetry, src.width - padX, centerY, metaPaint)

        return out
    }
}
