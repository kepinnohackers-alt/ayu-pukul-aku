package com.example.firebase

import android.graphics.Bitmap
import android.util.Log
import com.example.camera.AiShotAnalysis
import com.example.camera.ColorScience
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiPhotoEnhancer"

class AiPhotoEnhancer {

    private val analysisSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "sceneSummary" to Schema.string(description = "Brief 1-sentence description of the photo scene and lighting in Indonesian"),
                "clarityNote" to Schema.string(description = "Actionable tip for sharpness/zoom/lighting in Indonesian"),
                "recommendedColorScience" to Schema.enumeration(
                    values = listOf("OFF", "HASSELBLAD", "LEICA", "ZEISS"),
                    description = "Best matching flagship color profile"
                ),
                "exposure" to Schema.double(description = "Recommended exposure adjustment from -1.0 to 1.0"),
                "contrast" to Schema.double(description = "Recommended contrast from 0.8 to 1.5"),
                "saturation" to Schema.double(description = "Recommended saturation from 0.7 to 1.4"),
                "warmth" to Schema.double(description = "Recommended warmth from -0.5 to 0.5"),
                "sharpness" to Schema.double(description = "Recommended sharpness from 0.2 to 1.8")
            )
        )
    }

    private val analysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
            }
        )
    }

    private val imageEnhanceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun analyzeShot(
        bitmap: Bitmap,
        currentZoom: Float,
        currentColorScience: ColorScience
    ): Result<AiShotAnalysis> {
        return try {
            val scaled = scaleForAi(bitmap, 1024)
            val response = withTimeout(45_000L) {
                analysisModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Analyze this camera photo taken at ${String.format("%.1f", currentZoom)}x zoom " +
                                "with ${currentColorScience.displayName} profile. Recommend optimal flagship color grading " +
                                "and sharpness parameters to maximize clarity and natural dynamic range."
                        )
                    }
                )
            }
            val jsonText = response.text ?: throw IllegalStateException("AI returned an empty response.")
            val json = JSONObject(jsonText)
            val csName = json.optString("recommendedColorScience", currentColorScience.name)
            val cs = ColorScience.entries.firstOrNull { it.name == csName } ?: ColorScience.HASSELBLAD
            Result.success(
                AiShotAnalysis(
                    sceneSummary = json.optString("sceneSummary", "Pencahayaan seimbang terdeteksi."),
                    clarityNote = json.optString("clarityNote", "Gunakan penajaman mikro untuk detail optik maksimal."),
                    recommendedColorScience = cs,
                    recommendedExposure = json.optDouble("exposure", 0.05).toFloat().coerceIn(-1f, 1f),
                    recommendedContrast = json.optDouble("contrast", 1.12).toFloat().coerceIn(0.8f, 1.5f),
                    recommendedSaturation = json.optDouble("saturation", 1.08).toFloat().coerceIn(0.7f, 1.4f),
                    recommendedWarmth = json.optDouble("warmth", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                    recommendedSharpness = json.optDouble("sharpness", 0.9).toFloat().coerceIn(0.2f, 1.8f)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analysis timed out", e)
            Result.failure(IllegalStateException("Analisis AI timeout setelah 45 detik. Periksa koneksi internet."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun enhancePhotoWithAi(
        bitmap: Bitmap,
        zoomRatio: Float,
        colorScience: ColorScience,
        customInstruction: String? = null
    ): Result<Bitmap> {
        return try {
            val scaled = scaleForAi(bitmap, 1280)
            val stylePrompt = when (colorScience) {
                ColorScience.HASSELBLAD -> "Hasselblad Natural Color Solution (HNCS) with rich micro-contrast and true-to-life skin tones"
                ColorScience.LEICA -> "Leica Authentic look with cinematic shadow depth, crisp highlights, and organic film contrast"
                ColorScience.ZEISS -> "Zeiss T* optical coating look with razor-sharp clarity, clean whites, and cool specular highlights"
                ColorScience.OFF -> "natural flagship smartphone sensor look with balanced HDR dynamic range"
            }
            val zoomNote = if (zoomRatio >= 15f) {
                "This photo was captured at ${zoomRatio.toInt()}x telephoto zoom; perform super-resolution detail restoration, remove digital zoom blur, de-noise, and reconstruct crisp natural textures without altering the subject's identity."
            } else {
                "Enhance optical sharpness, facial/subject clarity, natural dynamic range, and noise reduction while keeping the scene authentic."
            }
            val extra = customInstruction?.takeIf { it.isNotBlank() }?.let { " Additional instruction: $it." } ?: ""

            val response = withTimeout(60_000L) {
                imageEnhanceModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Professionally remaster and enhance this photograph in the style of $stylePrompt. " +
                                "$zoomNote$extra Output a crisp, high-clarity photograph."
                        )
                    }
                )
            }

            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<com.google.firebase.ai.type.ImagePart>()
                ?.firstOrNull()
                ?: throw IllegalStateException("Model AI tidak mengembalikan gambar hasil peningkatan.")

            Result.success(imagePart.image)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image enhancement timed out", e)
            Result.failure(IllegalStateException("Peningkatan foto AI timeout setelah 60 detik. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image enhancement failed", e)
            Result.failure(e)
        }
    }

    private fun scaleForAi(src: Bitmap, maxEdge: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }
}
