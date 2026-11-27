package com.example.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.camera.AspectRatioMode
import com.example.camera.CameraMode
import com.example.camera.ColorScience
import com.example.camera.FlashModeOption
import com.example.camera.ImageProcessingEngine
import com.example.camera.TimerOption
import com.example.camera.VideoQualityOption
import com.example.ui.cloud.CloudPresetsAndSettingsSheet
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HasselbladOrange
import com.example.ui.theme.IceWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TitaniumSilver
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val horizonRoll by viewModel.horizonRollDegrees.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionGate(
            onGrantClick = {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            }
        )
        return
    }

    CameraViewfinderContent(
        uiState = uiState,
        isOnline = isOnline,
        horizonRollDegrees = horizonRoll,
        hasAudioPermission = hasAudioPermission,
        onRequestAudioPermission = {
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        },
        viewModel = viewModel,
        onOpenGallery = onOpenGallery
    )
}

@Composable
private fun CameraPermissionGate(
    onGrantClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(CarbonSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(HasselbladOrange.copy(alpha = 0.16f))
                    .border(1.5.dp, HasselbladOrange, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = HasselbladOrange,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = "Akses Kamera Diperlukan",
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite
            )
            Text(
                text = "Izinkan Kamera & Mikrofon untuk foto 200MP, 500x Zoom, RAW DNG, serta Video Stabilizer.",
                style = MaterialTheme.typography.bodySmall,
                color = TitaniumSilver
            )
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grant_camera_permission_button")
            ) {
                Text("Izinkan Kamera & Media", color = ObsidianBlack, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraViewfinderContent(
    uiState: CameraUiState,
    isOnline: Boolean,
    horizonRollDegrees: Float,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var showCloudAndSettings by remember { mutableStateOf(false) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }
    var shutterFlashVisible by remember { mutableStateOf(false) }
    var lensFlipDegrees by remember { mutableFloatStateOf(0f) }

    // Smooth animated global theme color: Leica -> Red, Zeiss -> Blue, Hasselblad -> Orange, Off -> White
    val accentColor by animateColorAsState(
        targetValue = uiState.colorScience.accentColor,
        animationSpec = tween(360),
        label = "cameraThemeAccent"
    )
    val themeTintBg by animateColorAsState(
        targetValue = when (uiState.colorScience) {
            ColorScience.LEICA -> Color(0xFF28080A)
            ColorScience.ZEISS -> Color(0xFF07172E)
            ColorScience.HASSELBLAD -> Color(0xFF1A0E07)
            ColorScience.OFF -> ObsidianBlack
        },
        animationSpec = tween(420),
        label = "cameraThemeBg"
    )

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(2400L)
            focusTapOffset = null
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        if (uiState.statusBanner != null) {
            delay(2200L)
            viewModel.setStatusBanner(null)
        }
    }

    val isVideoMode = uiState.mode == CameraMode.VIDEO
    val manualTrigger = if (uiState.mode == CameraMode.PRO) {
        Triple(
            uiState.manualSettings.manualExposureActive,
            uiState.manualSettings.iso,
            uiState.manualSettings.shutterSpeedDenom
        )
    } else {
        Triple(false, 200, 125)
    }

    LaunchedEffect(
        uiState.isFrontCamera,
        isVideoMode,
        uiState.aspectRatio,
        uiState.videoQuality,
        uiState.video60Fps,
        uiState.videoStabilizerEnabled,
        uiState.manualSettings.ultra200MpEnabled,
        uiState.manualSettings.rawDngEnabled,
        manualTrigger
    ) {
        val provider = try {
            ProcessCameraProvider.getInstance(context).get()
        } catch (_: Exception) {
            return@LaunchedEffect
        }

        val selector = if (uiState.isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val camAspect = when (uiState.aspectRatio) {
            AspectRatioMode.RATIO_16_9 -> AspectRatio.RATIO_16_9
            else -> AspectRatio.RATIO_4_3
        }
        val resSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                AspectRatioStrategy(camAspect, AspectRatioStrategy.FALLBACK_RULE_AUTO)
            )
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()

        val previewBuilder = Preview.Builder()
            .setResolutionSelector(resSelector)

        if (isVideoMode && uiState.videoStabilizerEnabled) {
            try {
                previewBuilder.setPreviewStabilizationEnabled(true)
            } catch (_: Exception) {
            }
        }

        if (uiState.mode == CameraMode.PRO &&
            (uiState.manualSettings.manualExposureActive || uiState.manualSettings.manualFocusActive)
        ) {
            val ext = Camera2Interop.Extender(previewBuilder)
            if (uiState.manualSettings.manualExposureActive) {
                ext.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AE_MODE,
                    android.hardware.camera2.CameraMetadata.CONTROL_AE_MODE_OFF
                )
                ext.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.SENSOR_SENSITIVITY,
                    uiState.manualSettings.iso
                )
                val ns = 1_000_000_000L / uiState.manualSettings.shutterSpeedDenom.coerceAtLeast(1)
                ext.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.SENSOR_EXPOSURE_TIME,
                    ns
                )
            }
            if (uiState.manualSettings.manualFocusActive) {
                ext.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE,
                    android.hardware.camera2.CameraMetadata.CONTROL_AF_MODE_OFF
                )
                ext.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.LENS_FOCUS_DISTANCE,
                    uiState.manualSettings.focusDistanceNorm * 10f
                )
            }
        }

        val preview = previewBuilder.build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }

        val captureMode = if (uiState.manualSettings.ultra200MpEnabled || uiState.mode == CameraMode.PRO) {
            ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
        } else {
            ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }

        val newImageCapture = ImageCapture.Builder()
            .setCaptureMode(captureMode)
            .setResolutionSelector(resSelector)
            .build()

        val newVideoCapture = if (isVideoMode) {
            val preferredQuality = when (uiState.videoQuality) {
                VideoQualityOption.UHD_4K -> Quality.UHD
                VideoQualityOption.FHD_1080 -> Quality.FHD
                VideoQualityOption.HD_720 -> Quality.HD
            }
            val qualitySelector = QualitySelector.fromOrderedList(
                listOf(preferredQuality, Quality.FHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            val vcBuilder = VideoCapture.Builder(recorder)
            if (uiState.video60Fps) {
                vcBuilder.setTargetFrameRate(Range(30, 60))
            }
            if (uiState.videoStabilizerEnabled) {
                try {
                    vcBuilder.setVideoStabilizationEnabled(true)
                } catch (_: Exception) {
                }
            }
            vcBuilder.build()
        } else null

        try {
            provider.unbindAll()
            val camera = if (newVideoCapture != null) {
                provider.bindToLifecycle(lifecycleOwner, selector, preview, newVideoCapture)
            } else {
                provider.bindToLifecycle(lifecycleOwner, selector, preview, newImageCapture)
            }
            boundCamera = camera
            imageCapture = newImageCapture
            videoCapture = newVideoCapture

            val zoomState = camera.cameraInfo.zoomState.value
            val minZ = zoomState?.minZoomRatio ?: 1.0f
            val maxZ = zoomState?.maxZoomRatio ?: 8.0f
            val rawSupported = try {
                ImageCapture.getImageCaptureCapabilities(camera.cameraInfo)
                    .supportedOutputFormats
                    .contains(ImageCapture.OUTPUT_FORMAT_RAW_JPEG)
            } catch (_: Exception) {
                false
            }
            viewModel.updateHardwareCapabilities(minZ, maxZ, rawSupported)

            val centerPt = previewView.meteringPointFactory.createPoint(
                previewView.width / 2f.coerceAtLeast(1f),
                previewView.height / 2f.coerceAtLeast(1f)
            )
            camera.cameraControl.startFocusAndMetering(
                FocusMeteringAction.Builder(centerPt, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                    .build()
            )
        } catch (e: Exception) {
            viewModel.setStatusBanner("Kamera error: ${e.localizedMessage ?: "Fallback"}")
        }
    }

    val hwTargetZoom = uiState.targetZoom.coerceIn(
        uiState.minHardwareZoom.coerceAtLeast(0.5f),
        uiState.maxHardwareZoom.coerceAtLeast(1f)
    )
    val digitalMultiplier = (uiState.targetZoom / hwTargetZoom.coerceAtLeast(1f)).coerceAtLeast(1f)

    LaunchedEffect(boundCamera, hwTargetZoom) {
        boundCamera?.cameraControl?.setZoomRatio(hwTargetZoom)
    }

    // Flash / Torch support for BOTH Back & Front Cameras
    LaunchedEffect(boundCamera, imageCapture, uiState.flashMode, uiState.isFrontCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        val ic = imageCapture
        when (uiState.flashMode) {
            FlashModeOption.OFF -> {
                cam.cameraControl.enableTorch(false)
                ic?.flashMode = ImageCapture.FLASH_MODE_OFF
            }
            FlashModeOption.AUTO -> {
                cam.cameraControl.enableTorch(false)
                ic?.flashMode = ImageCapture.FLASH_MODE_AUTO
            }
            FlashModeOption.ON -> {
                cam.cameraControl.enableTorch(false)
                ic?.flashMode = ImageCapture.FLASH_MODE_ON
            }
            FlashModeOption.TORCH -> {
                if (!uiState.isFrontCamera) {
                    cam.cameraControl.enableTorch(true)
                } else {
                    cam.cameraControl.enableTorch(false)
                }
                ic?.flashMode = ImageCapture.FLASH_MODE_OFF
            }
        }
    }

    LaunchedEffect(boundCamera, uiState.manualSettings.exposureEv) {
        val cam = boundCamera ?: return@LaunchedEffect
        val range = cam.cameraInfo.exposureState.exposureCompensationRange
        val step = cam.cameraInfo.exposureState.exposureCompensationStep.toFloat()
        if (step > 0f && range.upper > range.lower) {
            val idx = (uiState.manualSettings.exposureEv / step).roundToInt()
                .coerceIn(range.lower, range.upper)
            cam.cameraControl.setExposureCompensationIndex(idx)
        }
    }

    LaunchedEffect(uiState.colorScience) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (uiState.colorScience == ColorScience.OFF) {
                previewView.setRenderEffect(null)
            } else {
                val cm = ImageProcessingEngine.buildColorScienceMatrix(uiState.colorScience)
                val effect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                previewView.setRenderEffect(effect)
            }
        }
    }

    val animatedDigitalScale by animateFloatAsState(
        targetValue = digitalMultiplier,
        animationSpec = spring(stiffness = 650f, dampingRatio = 0.88f),
        label = "digitalZoomScale"
    )
    val stabilizerCrop = if (isVideoMode && (uiState.horizonLockEnabled || uiState.videoStabilizerEnabled)) 1.16f else 1f
    val animatedStabilizerCrop by animateFloatAsState(
        targetValue = stabilizerCrop,
        animationSpec = spring(stiffness = 400f, dampingRatio = 0.85f),
        label = "stabilizerCrop"
    )
    val animatedHorizonAngle by animateFloatAsState(
        targetValue = if (isVideoMode && uiState.horizonLockEnabled) -horizonRollDegrees else 0f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.85f),
        label = "horizonLockAngle"
    )
    val animatedFlipY by animateFloatAsState(
        targetValue = lensFlipDegrees,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f),
        label = "cameraFlip"
    )
    val shutterScale by animateFloatAsState(
        targetValue = if (uiState.isCapturing) 0.86f else 1f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.65f),
        label = "shutterScale"
    )

    val triggerPhotoCapture: () -> Unit = {
        val ic = imageCapture
        if (ic != null) {
            previewView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            viewModel.setCapturing(true)
            shutterFlashVisible = true

            val tempJpg = File(context.cacheDir, "opticx_cap_${System.currentTimeMillis()}.jpg")
            val jpgOptions = ImageCapture.OutputFileOptions.Builder(tempJpg).build()
            val rawEnabled = uiState.manualSettings.rawDngEnabled && uiState.hardwareSupportsRaw

            if (rawEnabled) {
                val dngOptions = ImageCapture.OutputFileOptions.Builder(
                    context.contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    viewModel.createRawDngMediaStoreValues()
                ).build()
                ic.takePicture(
                    dngOptions,
                    cameraExecutor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            ic.takePicture(
                                jpgOptions,
                                cameraExecutor,
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                        shutterFlashVisible = false
                                        viewModel.onPhotoFileCaptured(tempJpg, hwTargetZoom, isRawSaved = true)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        shutterFlashVisible = false
                                        viewModel.setCapturing(false)
                                    }
                                }
                            )
                        }

                        override fun onError(exception: ImageCaptureException) {
                            shutterFlashVisible = false
                            viewModel.setCapturing(false)
                        }
                    }
                )
            } else {
                ic.takePicture(
                    jpgOptions,
                    cameraExecutor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            shutterFlashVisible = false
                            viewModel.onPhotoFileCaptured(tempJpg, hwTargetZoom, isRawSaved = false)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            shutterFlashVisible = false
                            viewModel.setCapturing(false)
                        }
                    }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(themeTintBg, ObsidianBlack, themeTintBg)
                )
            )
    ) {
        // 1. Live Viewfinder Canvas
        val frameModifier = when (uiState.aspectRatio) {
            AspectRatioMode.RATIO_1_1 -> Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .align(Alignment.Center)
            AspectRatioMode.RATIO_4_3 -> Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .align(Alignment.Center)
            AspectRatioMode.RATIO_16_9 -> Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .align(Alignment.Center)
            AspectRatioMode.RATIO_FULL -> Modifier.fillMaxSize()
        }

        Box(
            modifier = frameModifier
                .clipToBounds()
                .border(
                    width = if (uiState.colorScience == ColorScience.LEICA || uiState.colorScience == ColorScience.ZEISS) 1.5.dp else 0.dp,
                    color = accentColor.copy(alpha = 0.55f)
                )
                .pointerInput(boundCamera, uiState.isFrontCamera, uiState.targetZoom) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        if (kotlin.math.abs(zoomChange - 1f) > 0.005f) {
                            viewModel.setZoom(uiState.targetZoom * zoomChange)
                        }
                    }
                }
                .pointerInput(boundCamera) {
                    detectTapGestures { offset ->
                        focusTapOffset = offset
                        val cam = boundCamera ?: return@detectTapGestures
                        val pt = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                        cam.cameraControl.startFocusAndMetering(
                            FocusMeteringAction.Builder(pt, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                        )
                    }
                }
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val totalScale = animatedDigitalScale * animatedStabilizerCrop
                        scaleX = totalScale
                        scaleY = totalScale
                        rotationZ = animatedHorizonAngle
                        rotationY = animatedFlipY
                        cameraDistance = 16f * density
                    }
            )

            // Front Camera Continuous Selfie Softbox Ring-Light when Flash == TORCH
            AnimatedVisibility(
                visible = uiState.isFrontCamera && uiState.flashMode == FlashModeOption.TORCH,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(240)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(18.dp, Color.White.copy(alpha = 0.92f))
                )
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && uiState.colorScience != ColorScience.OFF) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accentColor.copy(alpha = 0.08f))
                )
            }

            if (uiState.manualSettings.gridEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Color.White.copy(alpha = 0.22f)
                    val sw = 0.8.dp.toPx()
                    drawLine(c, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), sw)
                    drawLine(c, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), sw)
                    drawLine(c, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), sw)
                    drawLine(c, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), sw)
                }
            }

            // Tap-to-Focus Reticle + Mini Floating EV Brightness Slider
            AnimatedVisibility(
                visible = focusTapOffset != null,
                enter = fadeIn(tween(150)) + scaleIn(initialScale = 1.25f),
                exit = fadeOut(tween(220))
            ) {
                focusTapOffset?.let { pt ->
                    Row(
                        modifier = Modifier
                            .offset { IntOffset((pt.x - 36).roundToInt(), (pt.y - 36).roundToInt()) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .border(1.8.dp, accentColor, RoundedCornerShape(10.dp))
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBlack.copy(alpha = 0.72f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WbSunny,
                                contentDescription = "EV",
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Slider(
                                value = uiState.manualSettings.exposureEv,
                                onValueChange = { viewModel.updateExposureEv(it) },
                                valueRange = -2f..2f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accentColor,
                                    activeTrackColor = accentColor
                                ),
                                modifier = Modifier.width(86.dp).height(24.dp)
                            )
                        }
                    }
                }
            }

            // Front Camera Full-Screen Flash Fill-Light / Back Capture Blink
            AnimatedVisibility(
                visible = shutterFlashVisible,
                enter = fadeIn(tween(70)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                val frontFlashActive = uiState.isFrontCamera &&
                    (uiState.flashMode == FlashModeOption.ON || uiState.flashMode == FlashModeOption.AUTO)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (frontFlashActive) Color.White.copy(alpha = 0.92f)
                            else ObsidianBlack.copy(alpha = 0.45f)
                        )
                )
            }
        }

        // Countdown Overlay (3s / 10s Timer)
        AnimatedVisibility(
            visible = uiState.countdownRemaining > 0,
            enter = fadeIn() + scaleIn(initialScale = 0.7f),
            exit = fadeOut() + scaleOut(targetScale = 1.2f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = uiState.countdownRemaining.toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 84.sp),
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }

        // 2. Top Translucent HUD Controls (with 200MP moved here + Video Stabilizer & Horizon Lock)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianBlack.copy(alpha = 0.75f))
                    .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Flash (Works on BOTH Front & Back cameras!)
                IconButton(
                    onClick = { viewModel.cycleFlashMode() },
                    modifier = Modifier.testTag("flash_cycle_button")
                ) {
                    val flashIcon = when (uiState.flashMode) {
                        FlashModeOption.OFF -> Icons.Filled.FlashOff
                        FlashModeOption.AUTO -> Icons.Filled.FlashAuto
                        FlashModeOption.ON -> Icons.Filled.FlashOn
                        FlashModeOption.TORCH -> Icons.Filled.FlashlightOn
                    }
                    Icon(
                        imageVector = flashIcon,
                        contentDescription = "Flash ${uiState.flashMode.label}",
                        tint = if (uiState.flashMode == FlashModeOption.OFF) TitaniumSilver else accentColor
                    )
                }

                if (isVideoMode) {
                    // Video Quality
                    Text(
                        text = "${uiState.videoQuality.shortLabel} ${if (uiState.video60Fps) "60" else "30"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(SlateGlass)
                            .clickable { viewModel.cycleVideoQuality() }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("video_quality_pill")
                    )

                    // Video Stabilizer Toggle (EIS/OIS)
                    Text(
                        text = if (uiState.videoStabilizerEnabled) "STAB" else "NO STAB",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.videoStabilizerEnabled) ObsidianBlack else TitaniumSilver,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (uiState.videoStabilizerEnabled) accentColor else SlateGlass)
                            .clickable { viewModel.toggleVideoStabilizer() }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("video_stabilizer_toggle")
                    )

                    // Horizon Lock Toggle
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (uiState.horizonLockEnabled) TelemetryGreen.copy(alpha = 0.22f) else SlateGlass)
                            .border(
                                1.dp,
                                if (uiState.horizonLockEnabled) TelemetryGreen else HairlineBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.toggleHorizonLock() }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                            .testTag("horizon_lock_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = "Horizon Lock",
                            tint = if (uiState.horizonLockEnabled) TelemetryGreen else TitaniumSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "HL",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.horizonLockEnabled) TelemetryGreen else TitaniumSilver
                        )
                    }

                    // Audio Mic ON/OFF
                    IconButton(
                        onClick = {
                            if (!uiState.micEnabled && !hasAudioPermission) {
                                onRequestAudioPermission()
                            }
                            viewModel.toggleMicEnabled()
                        },
                        modifier = Modifier.testTag("video_mic_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.micEnabled) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = "Mic",
                            tint = if (uiState.micEnabled) TelemetryGreen else ErrorCrimson
                        )
                    }
                } else {
                    // 200MP Sensor Toggle at TOP BAR (works on Front + Back!)
                    val is200Mp = uiState.manualSettings.ultra200MpEnabled
                    val mpBg by animateColorAsState(
                        targetValue = if (is200Mp) accentColor else SlateGlass,
                        animationSpec = tween(220),
                        label = "mp200Bg"
                    )
                    Text(
                        text = "200MP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (is200Mp) ObsidianBlack else IceWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(mpBg)
                            .clickable { viewModel.toggle200Mp() }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("top_200mp_toggle")
                    )

                    // Aspect Ratio
                    Text(
                        text = uiState.aspectRatio.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = IceWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(SlateGlass)
                            .clickable { viewModel.cycleAspectRatio() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("aspect_ratio_pill")
                    )

                    // Timer (OFF / 3s / 10s)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (uiState.timerOption != TimerOption.OFF) accentColor.copy(alpha = 0.2f) else SlateGlass)
                            .clickable { viewModel.cycleTimerOption() }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                            .testTag("timer_cycle_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Timer",
                            tint = if (uiState.timerOption != TimerOption.OFF) accentColor else TitaniumSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        if (uiState.timerOption != TimerOption.OFF) {
                            Text(
                                text = uiState.timerOption.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                    }

                    // AI Auto Scene
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isOnline) accentColor.copy(alpha = 0.22f) else SlateGlass)
                            .clickable {
                                val bmp = previewView.bitmap
                                if (bmp != null) viewModel.analyzeFrameWithAi(bmp)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("ai_live_optimize_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.isAiAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = accentColor, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI", tint = accentColor, modifier = Modifier.size(16.dp))
                        }
                    }

                    IconButton(onClick = { viewModel.toggleGrid() }) {
                        Icon(
                            imageVector = Icons.Filled.GridOn,
                            contentDescription = "Grid",
                            tint = if (uiState.manualSettings.gridEnabled) accentColor else TitaniumSilver
                        )
                    }
                }

                IconButton(
                    onClick = { showCloudAndSettings = true },
                    modifier = Modifier.testTag("open_settings_cloud_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Pengaturan",
                        tint = IceWhite
                    )
                }
            }

            // Hasselblad / Leica / Zeiss / Off Selector
            ColorScienceSelectorRow(
                selected = uiState.colorScience,
                accentColor = accentColor,
                onSelect = { viewModel.setColorScience(it) }
            )

            // Recording Timer OR Horizon Level (zero clutter text)
            if (uiState.isRecording) {
                val sec = uiState.recordingDurationMs / 1000L
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(ErrorCrimson.copy(alpha = 0.88f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(IceWhite))
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60),
                        style = MaterialTheme.typography.labelMedium,
                        color = IceWhite
                    )
                    if (uiState.micEnabled) {
                        val level = (uiState.audioAmplitude.toFloat() * 10f).coerceIn(0.15f, 1f)
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(ObsidianBlack.copy(alpha = 0.4f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(level)
                                    .height(6.dp)
                                    .background(TelemetryGreen)
                            )
                        }
                    }
                }
            } else if (isVideoMode) {
                ArtificialHorizonBar(
                    rollDegrees = horizonRollDegrees,
                    horizonLockEnabled = uiState.horizonLockEnabled,
                    accentColor = accentColor
                )
            }

            AnimatedVisibility(
                visible = uiState.statusBanner != null,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(180)) + shrinkVertically()
            ) {
                uiState.statusBanner?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = IceWhite,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack.copy(alpha = 0.85f))
                            .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            uiState.aiErrorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = ErrorCrimson,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBlack.copy(alpha = 0.9f))
                        .clickable { viewModel.clearAiError() }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // Radar Minimap for >= 15x Zoom
        ZoomRadarMinimap(
            zoomRatio = uiState.targetZoom,
            accentColor = accentColor,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp)
        )

        // 3. Bottom Control Deck
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.78f))
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = uiState.mode == CameraMode.PRO,
                enter = fadeIn(tween(200)) + expandVertically(),
                exit = fadeOut(tween(180)) + shrinkVertically()
            ) {
                ProManualControlsDrawer(
                    settings = uiState.manualSettings,
                    hardwareSupportsRaw = uiState.hardwareSupportsRaw,
                    accentColor = accentColor,
                    onIsoChange = { viewModel.updateManualIso(it) },
                    onShutterChange = { viewModel.updateManualShutter(it) },
                    onEvChange = { viewModel.updateExposureEv(it) },
                    onFocusChange = { norm, active -> viewModel.updateManualFocus(norm, active) },
                    onResetAuto = { viewModel.resetAutoExposure() },
                    onToggleRaw = { viewModel.toggleRawDng() }
                )
            }

            TactileZoomController(
                currentZoom = uiState.targetZoom,
                minZoom = uiState.minHardwareZoom,
                maxZoom = if (uiState.isFrontCamera) 10f else 500f,
                isFrontCamera = uiState.isFrontCamera,
                accentColor = accentColor,
                onZoomChange = { viewModel.setZoom(it) }
            )

            ModeCarousel(
                selectedMode = uiState.mode,
                isRecording = uiState.isRecording,
                accentColor = accentColor,
                onSelectMode = { viewModel.setMode(it) }
            )

            // Primary Shutter / Gallery / Flip Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateGlass)
                        .border(1.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clickable { onOpenGallery() }
                        .testTag("gallery_thumbnail_button"),
                    contentAlignment = Alignment.Center
                ) {
                    val uri = uiState.latestMediaUri
                    if (uri != null) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Buka Galeri",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Buka Galeri",
                            tint = IceWhite
                        )
                    }
                }

                if (isVideoMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (uiState.isRecording) {
                            IconButton(
                                onClick = {
                                    if (uiState.isRecordingPaused) {
                                        activeRecording?.resume()
                                        viewModel.updateRecordingState(true, paused = false, uiState.recordingDurationMs, uiState.audioAmplitude)
                                    } else {
                                        activeRecording?.pause()
                                        viewModel.updateRecordingState(true, paused = true, uiState.recordingDurationMs, uiState.audioAmplitude)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SlateGlass)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isRecordingPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = "Jeda/Lanjut Rekam",
                                    tint = IceWhite
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .border(3.5.dp, accentColor, CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack)
                                .clickable {
                                    previewView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    if (uiState.isRecording) {
                                        activeRecording?.stop()
                                        activeRecording = null
                                    } else {
                                        val vc = videoCapture ?: return@clickable
                                        val outputOptions = MediaStoreOutputOptions.Builder(
                                            context.contentResolver,
                                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                                        )
                                            .setContentValues(viewModel.createVideoMediaStoreValues())
                                            .build()

                                        var pending = vc.output.prepareRecording(context, outputOptions)
                                        if (uiState.micEnabled && hasAudioPermission) {
                                            pending = pending.withAudioEnabled()
                                        }
                                        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                                            when (event) {
                                                is VideoRecordEvent.Start -> {
                                                    viewModel.updateRecordingState(recording = true, paused = false)
                                                }
                                                is VideoRecordEvent.Status -> {
                                                    val durMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                                                    val amp = event.recordingStats.audioStats.audioAmplitude
                                                    viewModel.updateRecordingState(
                                                        recording = true,
                                                        paused = uiState.isRecordingPaused,
                                                        durationMs = durMs,
                                                        amplitude = amp
                                                    )
                                                }
                                                is VideoRecordEvent.Finalize -> {
                                                    if (!event.hasError()) {
                                                        viewModel.onVideoSaved(event.outputResults.outputUri)
                                                    } else {
                                                        viewModel.updateRecordingState(false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                .testTag("video_record_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (uiState.isRecording) 26.dp else 54.dp)
                                    .clip(RoundedCornerShape(if (uiState.isRecording) 6.dp else 27.dp))
                                    .background(ErrorCrimson)
                            )
                        }
                    }
                } else {
                    // Animated Shutter Ring matching Leica Red / Zeiss Blue / Hasselblad Orange / Off White
                    Box(
                        modifier = Modifier
                            .graphicsLayer { scaleX = shutterScale; scaleY = shutterScale }
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(3.5.dp, accentColor, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(IceWhite)
                            .clickable(enabled = !uiState.isCapturing && !uiState.isProcessing) {
                                viewModel.startTimerOrImmediateCapture(triggerPhotoCapture)
                            }
                            .testTag("photo_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.isCapturing || uiState.isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = accentColor,
                                strokeWidth = 3.dp
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        lensFlipDegrees += 180f
                        viewModel.toggleLensFacing()
                    },
                    enabled = !uiState.isRecording,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SlateGlass)
                        .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                        .testTag("switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = "Tukar Kamera",
                        tint = IceWhite
                    )
                }
            }
        }
    }

    if (showCloudAndSettings) {
        CloudPresetsAndSettingsSheet(
            isOnline = isOnline,
            currentColorScience = uiState.colorScience,
            currentZoom = uiState.targetZoom,
            currentEv = uiState.manualSettings.exposureEv,
            gridEnabled = uiState.manualSettings.gridEnabled,
            watermarkEnabled = uiState.manualSettings.watermarkEnabled,
            faceClarityBoost = uiState.manualSettings.faceClarityBoost,
            video60Fps = uiState.video60Fps,
            onToggleGrid = { viewModel.toggleGrid() },
            onToggleWatermark = { viewModel.toggleWatermark() },
            onToggleFaceClarity = { viewModel.toggleFaceClarityBoost() },
            onToggleVideo60Fps = { viewModel.toggleVideo60Fps() },
            onApplyPreset = { cs, ev, zoom -> viewModel.applyPresetFromCloud(cs, ev, zoom) },
            onDismiss = { showCloudAndSettings = false }
        )
    }
}
