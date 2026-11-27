package com.example.ui.camera

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.AiShotAnalysis
import com.example.camera.AspectRatioMode
import com.example.camera.CameraMode
import com.example.camera.ColorScience
import com.example.camera.FlashModeOption
import com.example.camera.HorizonLockController
import com.example.camera.ImageProcessingEngine
import com.example.camera.ManualCameraSettings
import com.example.camera.NetworkMonitor
import com.example.camera.TimerOption
import com.example.camera.VideoQualityOption
import com.example.data.CameraPreferencesRepository
import com.example.data.LocalMediaRepository
import com.example.firebase.AiPhotoEnhancer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val colorScience: ColorScience = ColorScience.HASSELBLAD,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val flashMode: FlashModeOption = FlashModeOption.OFF,
    val timerOption: TimerOption = TimerOption.OFF,
    val countdownRemaining: Int = 0,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080,
    val horizonLockEnabled: Boolean = true,
    val videoStabilizerEnabled: Boolean = true,
    val micEnabled: Boolean = true,
    val video60Fps: Boolean = true,
    val targetZoom: Float = 1.0f,
    val minHardwareZoom: Float = 1.0f,
    val maxHardwareZoom: Float = 8.0f,
    val hardwareSupportsRaw: Boolean = false,
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val audioAmplitude: Double = 0.0,
    val isCapturing: Boolean = false,
    val isProcessing: Boolean = false,
    val manualSettings: ManualCameraSettings = ManualCameraSettings(),
    val latestMediaUri: Uri? = null,
    val latestMediaIsVideo: Boolean = false,
    val statusBanner: String? = null,
    val lastAiAnalysis: AiShotAnalysis? = null,
    val isAiAnalyzing: Boolean = false,
    val aiErrorMessage: String? = null
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = CameraPreferencesRepository(application)
    private val mediaRepo = LocalMediaRepository(application)
    private val horizonController = HorizonLockController(application)
    private val networkMonitor = NetworkMonitor(application)
    private val aiEnhancer by lazy { AiPhotoEnhancer() }

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val horizonRollDegrees: StateFlow<Float> = horizonController.observeRollDegrees()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0f)

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { stored ->
                _uiState.update { cur ->
                    cur.copy(
                        colorScience = stored.colorScience,
                        aspectRatio = stored.aspectRatio,
                        videoQuality = stored.videoQuality,
                        horizonLockEnabled = stored.horizonLockEnabled,
                        videoStabilizerEnabled = stored.videoStabilizerEnabled,
                        micEnabled = stored.micEnabled,
                        video60Fps = stored.video60Fps,
                        manualSettings = cur.manualSettings.copy(
                            gridEnabled = stored.gridEnabled,
                            watermarkEnabled = stored.watermarkEnabled,
                            faceClarityBoost = stored.faceClarityBoost,
                            rawDngEnabled = stored.rawDngEnabled && cur.hardwareSupportsRaw,
                            ultra200MpEnabled = stored.ultra200MpEnabled
                        )
                    )
                }
            }
        }
        refreshLatestMedia()
    }

    fun refreshLatestMedia() {
        viewModelScope.launch {
            val latest = mediaRepo.loadOpticXGallery().firstOrNull()
            if (latest != null) {
                _uiState.update {
                    it.copy(latestMediaUri = latest.uri, latestMediaIsVideo = latest.isVideo)
                }
            }
        }
    }

    fun updateHardwareCapabilities(
        minZoom: Float,
        maxZoom: Float,
        supportsRaw: Boolean
    ) {
        _uiState.update { cur ->
            val maxAllowed = if (cur.isFrontCamera) 10f else 500f
            val clampedZoom = cur.targetZoom.coerceIn(minZoom.coerceAtMost(1.0f), maxAllowed)
            cur.copy(
                minHardwareZoom = minZoom,
                maxHardwareZoom = maxZoom.coerceAtLeast(1f),
                hardwareSupportsRaw = supportsRaw,
                targetZoom = clampedZoom,
                manualSettings = cur.manualSettings.copy(
                    rawDngEnabled = cur.manualSettings.rawDngEnabled && supportsRaw
                )
            )
        }
    }

    fun setMode(mode: CameraMode) {
        if (_uiState.value.isRecording || _uiState.value.countdownRemaining > 0) return
        _uiState.update { cur ->
            val defaultZoom = if (cur.isFrontCamera) 1.0f else cur.targetZoom.coerceIn(cur.minHardwareZoom, 500f)
            cur.copy(
                mode = mode,
                targetZoom = defaultZoom
            )
        }
    }

    fun toggleLensFacing() {
        if (_uiState.value.isRecording || _uiState.value.countdownRemaining > 0) return
        _uiState.update { cur ->
            cur.copy(
                isFrontCamera = !cur.isFrontCamera,
                targetZoom = 1.0f
            )
        }
    }

    fun setZoom(zoom: Float) {
        val minZ = if (_uiState.value.isFrontCamera) 1.0f else _uiState.value.minHardwareZoom.coerceAtMost(1.0f)
        val maxZ = if (_uiState.value.isFrontCamera) 10.0f else 500.0f
        _uiState.update { it.copy(targetZoom = zoom.coerceIn(minZ, maxZ)) }
    }

    fun setColorScience(science: ColorScience) {
        _uiState.update { it.copy(colorScience = science) }
        viewModelScope.launch { prefsRepo.setColorScience(science) }
    }

    fun toggle200Mp() {
        val next = !_uiState.value.manualSettings.ultra200MpEnabled
        _uiState.update {
            it.copy(manualSettings = it.manualSettings.copy(ultra200MpEnabled = next))
        }
        viewModelScope.launch { prefsRepo.setUltra200Mp(next) }
    }

    fun cycleAspectRatio() {
        val entries = AspectRatioMode.entries
        val next = entries[(entries.indexOf(_uiState.value.aspectRatio) + 1) % entries.size]
        _uiState.update { it.copy(aspectRatio = next) }
        viewModelScope.launch { prefsRepo.setAspectRatio(next) }
    }

    fun cycleFlashMode() {
        val entries = FlashModeOption.entries
        val next = entries[(entries.indexOf(_uiState.value.flashMode) + 1) % entries.size]
        _uiState.update { it.copy(flashMode = next) }
    }

    fun cycleTimerOption() {
        if (_uiState.value.countdownRemaining > 0) return
        val entries = TimerOption.entries
        val next = entries[(entries.indexOf(_uiState.value.timerOption) + 1) % entries.size]
        _uiState.update { it.copy(timerOption = next) }
    }

    fun startTimerOrImmediateCapture(onExecuteCapture: () -> Unit) {
        val seconds = _uiState.value.timerOption.seconds
        if (seconds <= 0) {
            onExecuteCapture()
            return
        }
        if (_uiState.value.countdownRemaining > 0) {
            timerJob?.cancel()
            _uiState.update { it.copy(countdownRemaining = 0) }
            return
        }
        timerJob = viewModelScope.launch {
            for (sec in seconds downTo 1) {
                _uiState.update { it.copy(countdownRemaining = sec) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownRemaining = 0) }
            onExecuteCapture()
        }
    }

    fun cycleVideoQuality() {
        if (_uiState.value.isRecording) return
        val entries = VideoQualityOption.entries
        val next = entries[(entries.indexOf(_uiState.value.videoQuality) + 1) % entries.size]
        _uiState.update { it.copy(videoQuality = next) }
        viewModelScope.launch { prefsRepo.setVideoQuality(next) }
    }

    fun toggleHorizonLock() {
        val next = !_uiState.value.horizonLockEnabled
        _uiState.update { it.copy(horizonLockEnabled = next) }
        viewModelScope.launch { prefsRepo.setHorizonLock(next) }
    }

    fun toggleVideoStabilizer() {
        if (_uiState.value.isRecording) return
        val next = !_uiState.value.videoStabilizerEnabled
        _uiState.update { it.copy(videoStabilizerEnabled = next) }
        viewModelScope.launch { prefsRepo.setVideoStabilizer(next) }
    }

    fun toggleMicEnabled() {
        if (_uiState.value.isRecording) return
        val next = !_uiState.value.micEnabled
        _uiState.update { it.copy(micEnabled = next) }
        viewModelScope.launch { prefsRepo.setMicEnabled(next) }
    }

    fun toggleVideo60Fps() {
        if (_uiState.value.isRecording) return
        val next = !_uiState.value.video60Fps
        _uiState.update { it.copy(video60Fps = next) }
        viewModelScope.launch { prefsRepo.setVideo60Fps(next) }
    }

    fun toggleGrid() {
        val next = !_uiState.value.manualSettings.gridEnabled
        _uiState.update { it.copy(manualSettings = it.manualSettings.copy(gridEnabled = next)) }
        viewModelScope.launch { prefsRepo.setGridEnabled(next) }
    }

    fun toggleWatermark() {
        val next = !_uiState.value.manualSettings.watermarkEnabled
        _uiState.update { it.copy(manualSettings = it.manualSettings.copy(watermarkEnabled = next)) }
        viewModelScope.launch { prefsRepo.setWatermarkEnabled(next) }
    }

    fun toggleFaceClarityBoost() {
        val next = !_uiState.value.manualSettings.faceClarityBoost
        _uiState.update { it.copy(manualSettings = it.manualSettings.copy(faceClarityBoost = next)) }
        viewModelScope.launch { prefsRepo.setFaceClarityBoost(next) }
    }

    fun toggleRawDng() {
        val cur = _uiState.value
        if (!cur.hardwareSupportsRaw) {
            setStatusBanner("Sensor HP ini tidak mendukung RAW DNG hardware.")
            return
        }
        val next = !cur.manualSettings.rawDngEnabled
        _uiState.update { it.copy(manualSettings = it.manualSettings.copy(rawDngEnabled = next)) }
        viewModelScope.launch { prefsRepo.setRawDngEnabled(next) }
    }

    fun updateManualIso(iso: Int) {
        _uiState.update {
            it.copy(
                manualSettings = it.manualSettings.copy(
                    iso = iso.coerceIn(50, 6400),
                    manualExposureActive = true
                )
            )
        }
    }

    fun updateManualShutter(denom: Int) {
        _uiState.update {
            it.copy(
                manualSettings = it.manualSettings.copy(
                    shutterSpeedDenom = denom.coerceIn(4, 4000),
                    manualExposureActive = true
                )
            )
        }
    }

    fun resetAutoExposure() {
        _uiState.update {
            it.copy(manualSettings = it.manualSettings.copy(manualExposureActive = false, exposureEv = 0f))
        }
    }

    fun updateExposureEv(ev: Float) {
        _uiState.update {
            it.copy(manualSettings = it.manualSettings.copy(exposureEv = ev.coerceIn(-2f, 2f)))
        }
    }

    fun updateManualFocus(norm: Float, active: Boolean) {
        _uiState.update {
            it.copy(manualSettings = it.manualSettings.copy(focusDistanceNorm = norm.coerceIn(0f, 1f), manualFocusActive = active))
        }
    }

    fun applyPresetFromCloud(
        colorScience: ColorScience,
        exposureBias: Float,
        preferredZoom: Float
    ) {
        _uiState.update {
            it.copy(
                colorScience = colorScience,
                manualSettings = it.manualSettings.copy(exposureEv = exposureBias.coerceIn(-2f, 2f)),
                targetZoom = preferredZoom.coerceIn(it.minHardwareZoom, 500f)
            )
        }
        viewModelScope.launch { prefsRepo.setColorScience(colorScience) }
    }

    fun setCapturing(capturing: Boolean) {
        _uiState.update { it.copy(isCapturing = capturing) }
    }

    fun onPhotoFileCaptured(tempFile: File, hardwareZoomUsed: Float, isRawSaved: Boolean = false) {
        val snapshot = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturing = false, isProcessing = true) }
            val result = ImageProcessingEngine.processAndSaveCapturedPhoto(
                context = getApplication(),
                sourceFile = tempFile,
                isFrontCamera = snapshot.isFrontCamera,
                targetZoom = snapshot.targetZoom,
                hardwareZoom = hardwareZoomUsed,
                colorScience = snapshot.colorScience,
                is200MpMode = snapshot.manualSettings.ultra200MpEnabled,
                faceClarityBoost = snapshot.manualSettings.faceClarityBoost,
                watermarkEnabled = snapshot.manualSettings.watermarkEnabled,
                isoTelemetry = snapshot.manualSettings.iso,
                shutterDenomTelemetry = snapshot.manualSettings.shutterSpeedDenom
            )
            result.onSuccess { uri ->
                val rawNote = if (isRawSaved) " + RAW" else ""
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        latestMediaUri = uri,
                        latestMediaIsVideo = false,
                        statusBanner = "Tersimpan ke Galeri$rawNote"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        statusBanner = "Gagal: ${err.localizedMessage ?: "Error"}"
                    )
                }
            }
        }
    }

    fun createRawDngMediaStoreValues(): ContentValues {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "OPTICX_RAW_$stamp.dng")
            put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OpticXPro")
            }
        }
    }

    fun createVideoMediaStoreValues(): ContentValues {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "OPTICX_VID_$stamp.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/OpticXPro")
            }
        }
    }

    fun updateRecordingState(
        recording: Boolean,
        paused: Boolean = false,
        durationMs: Long = 0L,
        amplitude: Double = 0.0
    ) {
        _uiState.update {
            it.copy(
                isRecording = recording,
                isRecordingPaused = paused,
                recordingDurationMs = durationMs,
                audioAmplitude = amplitude
            )
        }
    }

    fun onVideoSaved(uri: Uri) {
        _uiState.update {
            it.copy(
                isRecording = false,
                isRecordingPaused = false,
                recordingDurationMs = 0L,
                audioAmplitude = 0.0,
                latestMediaUri = uri,
                latestMediaIsVideo = true,
                statusBanner = "Video tersimpan ke Galeri"
            )
        }
    }

    fun analyzeFrameWithAi(bitmap: Bitmap) {
        if (!isOnline.value) {
            _uiState.update {
                it.copy(aiErrorMessage = "Offline — AI perlu internet.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAiAnalyzing = true, aiErrorMessage = null) }
            val result = aiEnhancer.analyzeShot(
                bitmap = bitmap,
                currentZoom = _uiState.value.targetZoom,
                currentColorScience = _uiState.value.colorScience
            )
            result.onSuccess { analysis ->
                setColorScience(analysis.recommendedColorScience)
                updateExposureEv(analysis.recommendedExposure)
                _uiState.update {
                    it.copy(
                        isAiAnalyzing = false,
                        lastAiAnalysis = analysis,
                        statusBanner = "AI: ${analysis.recommendedColorScience.displayName}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAiAnalyzing = false,
                        aiErrorMessage = err.localizedMessage ?: "AI gagal."
                    )
                }
            }
        }
    }

    fun setStatusBanner(message: String?) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearAiError() {
        _uiState.update { it.copy(aiErrorMessage = null) }
    }
}
