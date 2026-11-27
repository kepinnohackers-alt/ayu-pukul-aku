package com.example.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.AiShotAnalysis
import com.example.camera.AspectRatioMode
import com.example.camera.ColorScience
import com.example.camera.ImageProcessingEngine
import com.example.camera.NetworkMonitor
import com.example.camera.PhotoEditParams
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

sealed interface AiEnhanceState {
    data object Idle : AiEnhanceState
    data object Loading : AiEnhanceState
    data class Success(val message: String) : AiEnhanceState
    data class Error(val message: String) : AiEnhanceState
}

data class PhotoEditorUiState(
    val sourceUri: Uri? = null,
    val originalBitmap: Bitmap? = null,
    val aiBaseBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val histogramBins: List<Float> = emptyList(),
    val editParams: PhotoEditParams = PhotoEditParams(),
    val showOriginal: Boolean = false,
    val isLoadingImage: Boolean = false,
    val isSaving: Boolean = false,
    val aiState: AiEnhanceState = AiEnhanceState.Idle,
    val aiAnalysis: AiShotAnalysis? = null,
    val lastSavedUri: Uri? = null,
    val lastDownloadUri: Uri? = null,
    val statusMessage: String? = null
)

class PhotoEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val aiEnhancer by lazy { AiPhotoEnhancer() }
    private val networkMonitor = NetworkMonitor(application)

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _uiState = MutableStateFlow(PhotoEditorUiState())
    val uiState: StateFlow<PhotoEditorUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null

    fun loadImage(uri: Uri) {
        if (_uiState.value.sourceUri == uri && _uiState.value.originalBitmap != null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    sourceUri = uri,
                    isLoadingImage = true,
                    aiBaseBitmap = null,
                    aiState = AiEnhanceState.Idle,
                    aiAnalysis = null,
                    editParams = PhotoEditParams(),
                    statusMessage = null
                )
            }
            val bmp = ImageProcessingEngine.loadBitmapSafely(getApplication(), uri, maxEdge = 1600)
            if (bmp == null) {
                _uiState.update {
                    it.copy(
                        isLoadingImage = false,
                        statusMessage = "Tidak dapat membuka foto ini (format RAW DNG hanya bisa dilihat pratinjaunya atau gunakan JPEG)."
                    )
                }
                return@launch
            }
            val hist = ImageProcessingEngine.computeLumaHistogram(bmp)
            _uiState.update {
                it.copy(
                    originalBitmap = bmp,
                    previewBitmap = bmp,
                    histogramBins = hist,
                    isLoadingImage = false
                )
            }
            renderEdits(immediate = true)
        }
    }

    fun updateParams(transform: (PhotoEditParams) -> PhotoEditParams) {
        _uiState.update { it.copy(editParams = transform(it.editParams)) }
        renderEdits(immediate = false)
    }

    fun applyColorScience(science: ColorScience) {
        updateParams { it.copy(colorScience = science) }
    }

    fun resetEdits() {
        _uiState.update {
            it.copy(
                editParams = PhotoEditParams(),
                aiBaseBitmap = null,
                aiState = AiEnhanceState.Idle
            )
        }
        renderEdits(immediate = true)
    }

    fun setShowOriginal(show: Boolean) {
        _uiState.update { it.copy(showOriginal = show) }
    }

    fun setCropRatio(ratio: AspectRatioMode) {
        updateParams { it.copy(cropRatio = ratio) }
    }

    private fun renderEdits(immediate: Boolean) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (!immediate) delay(45L)
            val state = _uiState.value
            val base = state.aiBaseBitmap ?: state.originalBitmap ?: return@launch
            val rendered = ImageProcessingEngine.applyProEdits(base, state.editParams)
            val hist = ImageProcessingEngine.computeLumaHistogram(rendered)
            _uiState.update {
                it.copy(previewBitmap = rendered, histogramBins = hist)
            }
        }
    }

    fun runAiSmartAnalyze() {
        val base = _uiState.value.aiBaseBitmap ?: _uiState.value.originalBitmap ?: return
        if (!isOnline.value) {
            _uiState.update {
                it.copy(aiState = AiEnhanceState.Error("Koneksi offline. Fitur AI membutuhkan internet, sedangkan Pro Tune bekerja 100% offline."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(aiState = AiEnhanceState.Loading) }
            val result = aiEnhancer.analyzeShot(
                bitmap = base,
                currentZoom = 1f,
                currentColorScience = _uiState.value.editParams.colorScience
            )
            result.onSuccess { analysis ->
                _uiState.update { cur ->
                    cur.copy(
                        aiAnalysis = analysis,
                        aiState = AiEnhanceState.Success("AI Auto-Grade: ${analysis.sceneSummary}"),
                        editParams = cur.editParams.copy(
                            colorScience = analysis.recommendedColorScience,
                            exposure = analysis.recommendedExposure,
                            contrast = analysis.recommendedContrast,
                            saturation = analysis.recommendedSaturation,
                            warmth = analysis.recommendedWarmth,
                            sharpness = analysis.recommendedSharpness
                        )
                    )
                }
                renderEdits(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiState = AiEnhanceState.Error(err.localizedMessage ?: "Analisis AI gagal."))
                }
            }
        }
    }

    fun runAiSuperResEnhance(zoomHint: Float = 20f, customPrompt: String? = null) {
        val base = _uiState.value.originalBitmap ?: return
        if (!isOnline.value) {
            _uiState.update {
                it.copy(aiState = AiEnhanceState.Error("Sedang offline. Hubungkan internet untuk menggunakan Firebase AI Super-Resolution."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(aiState = AiEnhanceState.Loading) }
            val result = aiEnhancer.enhancePhotoWithAi(
                bitmap = base,
                zoomRatio = zoomHint,
                colorScience = _uiState.value.editParams.colorScience,
                customInstruction = customPrompt
            )
            result.onSuccess { enhanced ->
                _uiState.update {
                    it.copy(
                        aiBaseBitmap = enhanced,
                        aiState = AiEnhanceState.Success("AI Super-Res & Remaster selesai! Bandingkan dengan tombol Tahan Asli.")
                    )
                }
                renderEdits(immediate = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiState = AiEnhanceState.Error(err.localizedMessage ?: "AI Remaster gagal."))
                }
            }
        }
    }

    fun saveToGallery(alsoExportToDownloads: Boolean = false) {
        val state = _uiState.value
        val sourceUri = state.sourceUri
        val baseForExport = state.aiBaseBitmap
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, statusMessage = null) }
            try {
                // Reload full-res original if not using AI base so export is max quality
                val fullSource = if (baseForExport != null) {
                    baseForExport
                } else if (sourceUri != null) {
                    ImageProcessingEngine.loadBitmapSafely(getApplication(), sourceUri, maxEdge = 4096)
                        ?: state.originalBitmap
                } else {
                    state.originalBitmap
                } ?: throw IllegalStateException("Tidak ada gambar untuk disimpan.")

                val finalBitmap = ImageProcessingEngine.applyProEdits(fullSource, state.editParams)
                val savedUri = ImageProcessingEngine.saveBitmapToGallery(
                    context = getApplication(),
                    bitmap = finalBitmap,
                    prefix = if (baseForExport != null) "OPTICX_AI" else "OPTICX_EDIT",
                    quality = 97
                )

                var downloadUri: Uri? = null
                if (alsoExportToDownloads) {
                    downloadUri = ImageProcessingEngine.exportMediaToDownloads(
                        context = getApplication(),
                        sourceUri = savedUri,
                        displayName = "OPTICX_EXPORT_${System.currentTimeMillis()}.jpg",
                        isVideo = false
                    ).getOrNull()
                }

                _uiState.update {
                    it.copy(
                        isSaving = false,
                        lastSavedUri = savedUri,
                        lastDownloadUri = downloadUri ?: it.lastDownloadUri,
                        statusMessage = if (downloadUri != null) {
                            "Tersimpan ke Galeri & folder Downloads/OpticXPro"
                        } else {
                            "Tersimpan otomatis ke Galeri!"
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        statusMessage = "Gagal menyimpan: ${e.localizedMessage ?: "Error"}"
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
