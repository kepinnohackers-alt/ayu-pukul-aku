package com.example.camera

import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.HasselbladOrange
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LeicaCrimson
import com.example.ui.theme.ZeissAzure

enum class CameraMode(val label: String) {
    NIGHT("NIGHT"),
    VIDEO("VIDEO"),
    PHOTO("PHOTO"),
    PORTRAIT("PORTRAIT"),
    PRO("PRO")
}

enum class ColorScience(
    val shortCode: String,
    val displayName: String,
    val tagline: String,
    val accentColor: Color
) {
    OFF("OFF", "Off", "True Sensor Neutral", IceWhite),
    HASSELBLAD("H", "Hasselblad", "HNCS Natural Color", HasselbladOrange),
    LEICA("L", "Leica", "Authentic Micro-Contrast", LeicaCrimson),
    ZEISS("Z", "Zeiss", "T* Sapphire Clarity", ZeissAzure)
}

enum class AspectRatioMode(val label: String, val ratioValue: Float?) {
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f),
    RATIO_FULL("FULL", null)
}

enum class VideoQualityOption(val label: String, val shortLabel: String) {
    UHD_4K("4K UHD", "4K"),
    FHD_1080("1080p FHD", "1080P"),
    HD_720("720p HD", "720P")
}

enum class FlashModeOption(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "OFF"),
    SEC_3(3, "3s"),
    SEC_10(10, "10s")
}

data class ManualCameraSettings(
    val iso: Int = 200,
    val shutterSpeedDenom: Int = 125,
    val manualExposureActive: Boolean = false,
    val exposureEv: Float = 0f,
    val focusDistanceNorm: Float = 0f,
    val manualFocusActive: Boolean = false,
    val rawDngEnabled: Boolean = false,
    val ultra200MpEnabled: Boolean = false,
    val faceClarityBoost: Boolean = true,
    val gridEnabled: Boolean = true,
    val watermarkEnabled: Boolean = true,
    val aiSceneOptimize: Boolean = true
)

data class PhotoEditParams(
    val colorScience: ColorScience = ColorScience.OFF,
    val exposure: Float = 0f,
    val contrast: Float = 1f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val sharpness: Float = 0.25f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val straightenDegrees: Float = 0f,
    val cropRatio: AspectRatioMode = AspectRatioMode.RATIO_FULL
)

data class LocalMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val isVideo: Boolean,
    val isRaw: Boolean,
    val durationMs: Long = 0L,
    val dateAddedSec: Long = 0L,
    val sizeBytes: Long = 0L,
    val relativePath: String = ""
)

data class AiShotAnalysis(
    val sceneSummary: String,
    val clarityNote: String,
    val recommendedColorScience: ColorScience,
    val recommendedExposure: Float,
    val recommendedContrast: Float,
    val recommendedSaturation: Float,
    val recommendedWarmth: Float,
    val recommendedSharpness: Float
)
