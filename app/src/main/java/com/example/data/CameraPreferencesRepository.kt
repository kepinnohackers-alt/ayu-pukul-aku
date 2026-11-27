package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.camera.AspectRatioMode
import com.example.camera.ColorScience
import com.example.camera.VideoQualityOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cameraPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "opticx_camera_prefs")

data class StoredCameraPrefs(
    val colorScience: ColorScience = ColorScience.HASSELBLAD,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080,
    val horizonLockEnabled: Boolean = true,
    val videoStabilizerEnabled: Boolean = true,
    val micEnabled: Boolean = true,
    val video60Fps: Boolean = true,
    val gridEnabled: Boolean = true,
    val watermarkEnabled: Boolean = true,
    val faceClarityBoost: Boolean = true,
    val rawDngEnabled: Boolean = false,
    val ultra200MpEnabled: Boolean = false
)

class CameraPreferencesRepository(private val context: Context) {

    private object Keys {
        val COLOR_SCIENCE = stringPreferencesKey("color_science")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val HORIZON_LOCK = booleanPreferencesKey("horizon_lock")
        val VIDEO_STABILIZER = booleanPreferencesKey("video_stabilizer")
        val MIC_ENABLED = booleanPreferencesKey("mic_enabled")
        val VIDEO_60FPS = booleanPreferencesKey("video_60fps")
        val GRID_ENABLED = booleanPreferencesKey("grid_enabled")
        val WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        val FACE_CLARITY = booleanPreferencesKey("face_clarity")
        val RAW_DNG = booleanPreferencesKey("raw_dng")
        val ULTRA_200MP = booleanPreferencesKey("ultra_200mp")
    }

    val preferencesFlow: Flow<StoredCameraPrefs> = context.cameraPrefsDataStore.data.map { prefs ->
        StoredCameraPrefs(
            colorScience = prefs[Keys.COLOR_SCIENCE]?.let { name ->
                ColorScience.entries.firstOrNull { it.name == name }
            } ?: ColorScience.HASSELBLAD,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { name ->
                AspectRatioMode.entries.firstOrNull { it.name == name }
            } ?: AspectRatioMode.RATIO_4_3,
            videoQuality = prefs[Keys.VIDEO_QUALITY]?.let { name ->
                VideoQualityOption.entries.firstOrNull { it.name == name }
            } ?: VideoQualityOption.FHD_1080,
            horizonLockEnabled = prefs[Keys.HORIZON_LOCK] ?: true,
            videoStabilizerEnabled = prefs[Keys.VIDEO_STABILIZER] ?: true,
            micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
            video60Fps = prefs[Keys.VIDEO_60FPS] ?: true,
            gridEnabled = prefs[Keys.GRID_ENABLED] ?: true,
            watermarkEnabled = prefs[Keys.WATERMARK_ENABLED] ?: true,
            faceClarityBoost = prefs[Keys.FACE_CLARITY] ?: true,
            rawDngEnabled = prefs[Keys.RAW_DNG] ?: false,
            ultra200MpEnabled = prefs[Keys.ULTRA_200MP] ?: false
        )
    }

    suspend fun setColorScience(value: ColorScience) {
        context.cameraPrefsDataStore.edit { it[Keys.COLOR_SCIENCE] = value.name }
    }

    suspend fun setAspectRatio(value: AspectRatioMode) {
        context.cameraPrefsDataStore.edit { it[Keys.ASPECT_RATIO] = value.name }
    }

    suspend fun setVideoQuality(value: VideoQualityOption) {
        context.cameraPrefsDataStore.edit { it[Keys.VIDEO_QUALITY] = value.name }
    }

    suspend fun setHorizonLock(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.HORIZON_LOCK] = enabled }
    }

    suspend fun setVideoStabilizer(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.VIDEO_STABILIZER] = enabled }
    }

    suspend fun setMicEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.MIC_ENABLED] = enabled }
    }

    suspend fun setVideo60Fps(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.VIDEO_60FPS] = enabled }
    }

    suspend fun setGridEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.GRID_ENABLED] = enabled }
    }

    suspend fun setWatermarkEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.WATERMARK_ENABLED] = enabled }
    }

    suspend fun setFaceClarityBoost(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.FACE_CLARITY] = enabled }
    }

    suspend fun setRawDngEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.RAW_DNG] = enabled }
    }

    suspend fun setUltra200Mp(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { it[Keys.ULTRA_200MP] = enabled }
    }
}
