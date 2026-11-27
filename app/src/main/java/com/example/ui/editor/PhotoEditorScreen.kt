package com.example.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camera.AspectRatioMode
import com.example.camera.ColorScience
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HasselbladOrange
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedTitanium
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.ZeissAzure
import java.util.Locale

@Composable
fun PhotoEditorScreen(
    imageUri: Uri,
    onBack: () -> Unit,
    viewModel: PhotoEditorViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableIntStateOf(0) } // 0=LOOKS, 1=PRO TUNE, 2=AI LAB
    var customAiPrompt by remember { mutableStateOf("") }

    LaunchedEffect(imageUri) {
        viewModel.loadImage(imageUri)
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatus()
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = IceWhite)
                    }
                    Column {
                        Text("PRO STUDIO", style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Text(
                            text = if (isOnline) "Online · Firebase AI Aktif" else "Offline · Pro Tune Lokal",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) TelemetryGreen else MutedTitanium
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.resetEdits() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset Edit", tint = TitaniumSilver)
                    }
                    state.lastSavedUri?.let { saved ->
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, saved)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Bagikan Hasil Edit"))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Bagikan", tint = IceWhite)
                        }
                    }
                    Button(
                        onClick = { viewModel.saveToGallery(alsoExportToDownloads = true) },
                        enabled = !state.isSaving && state.originalBitmap != null,
                        colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                        modifier = Modifier.testTag("editor_save_gallery_button")
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Save, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            // Image Preview Viewport + Live Histogram + Hold-to-Compare
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CarbonSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                val displayBmp = if (state.showOriginal) state.originalBitmap else state.previewBitmap
                if (state.isLoadingImage) {
                    CircularProgressIndicator(color = HasselbladOrange)
                } else if (displayBmp != null) {
                    Image(
                        bitmap = displayBmp.asImageBitmap(),
                        contentDescription = "Preview Foto",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("Memuat foto...", color = MutedTitanium)
                }

                // Live Luma Histogram HUD
                if (state.histogramBins.isNotEmpty()) {
                    LumaHistogramOverlay(
                        bins = state.histogramBins,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }

                // Hold-to-Compare Before/After button
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ObsidianBlack.copy(alpha = 0.78f))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    viewModel.setShowOriginal(true)
                                    tryAwaitRelease()
                                    viewModel.setShowOriginal(false)
                                }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("editor_compare_hold"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.Compare, contentDescription = "Bandingkan Asli", tint = IceWhite, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (state.showOriginal) "ASLI" else "TAHAN ASLI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.showOriginal) HasselbladOrange else IceWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Studio Tab Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CarbonSurface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("LOOKS & CROP", "PRO TUNE", "AI LAB").forEachIndexed { idx, title ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) HasselbladOrange else Color.Transparent)
                            .clickable { activeTab = idx }
                            .padding(vertical = 8.dp)
                            .testTag("editor_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) ObsidianBlack else TitaniumSilver
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tab Contents
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .padding(horizontal = 14.dp)
            ) {
                when (activeTab) {
                    0 -> LooksAndCropPanel(
                        selectedScience = state.editParams.colorScience,
                        selectedCrop = state.editParams.cropRatio,
                        straightenDeg = state.editParams.straightenDegrees,
                        onSelectScience = { viewModel.applyColorScience(it) },
                        onSelectCrop = { viewModel.setCropRatio(it) },
                        onStraightenChange = { deg -> viewModel.updateParams { it.copy(straightenDegrees = deg) } }
                    )
                    1 -> ProTuneSlidersPanel(
                        state = state,
                        onUpdate = { transform -> viewModel.updateParams(transform) }
                    )
                    2 -> AiLabPanel(
                        aiState = state.aiState,
                        analysis = state.aiAnalysis,
                        customPrompt = customAiPrompt,
                        onCustomPromptChange = { customAiPrompt = it },
                        onRunSmartAnalyze = { viewModel.runAiSmartAnalyze() },
                        onRunSuperRes = { viewModel.runAiSuperResEnhance(zoomHint = 30f, customPrompt = customAiPrompt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LumaHistogramOverlay(
    bins: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(width = 104.dp, height = 42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBlack.copy(alpha = 0.7f))
            .border(1.dp, HairlineBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(4.dp)
    ) {
        if (bins.isEmpty()) return@Canvas
        val path = Path()
        val w = size.width
        val h = size.height
        path.moveTo(0f, h)
        bins.forEachIndexed { idx, value ->
            val x = (idx.toFloat() / (bins.size - 1).coerceAtLeast(1)) * w
            val y = h - (value.coerceIn(0f, 1f) * h)
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, color = IceWhite.copy(alpha = 0.55f))
    }
}

@Composable
private fun LooksAndCropPanel(
    selectedScience: ColorScience,
    selectedCrop: AspectRatioMode,
    straightenDeg: Float,
    onSelectScience: (ColorScience) -> Unit,
    onSelectCrop: (AspectRatioMode) -> Unit,
    onStraightenChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("COLOR SCIENCE LUT", style = MaterialTheme.typography.labelSmall, color = MutedTitanium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColorScience.entries.forEach { cs ->
                val isSelected = cs == selectedScience
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) cs.accentColor.copy(alpha = 0.18f) else CarbonSurface)
                        .border(1.dp, if (isSelected) cs.accentColor else HairlineBorder, RoundedCornerShape(12.dp))
                        .clickable { onSelectScience(cs) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(cs.accentColor))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(cs.displayName, style = MaterialTheme.typography.labelMedium, color = IceWhite)
                    Text(cs.shortCode, style = MaterialTheme.typography.labelSmall, color = MutedTitanium)
                }
            }
        }

        Text("ASPECT RATIO CROP", style = MaterialTheme.typography.labelSmall, color = MutedTitanium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AspectRatioMode.entries.forEach { ratio ->
                val isSelected = ratio == selectedCrop
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) HasselbladOrange else CarbonSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectCrop(ratio) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = ratio.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) ObsidianBlack else IceWhite
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "LURUSKAN ${String.format(Locale.US, "%+.1f°", straightenDeg)}",
                style = MaterialTheme.typography.labelSmall,
                color = IceWhite,
                modifier = Modifier.width(108.dp)
            )
            Slider(
                value = straightenDeg,
                onValueChange = onStraightenChange,
                valueRange = -30f..30f,
                colors = SliderDefaults.colors(thumbColor = HasselbladOrange, activeTrackColor = HasselbladOrange),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProTuneSlidersPanel(
    state: PhotoEditorUiState,
    onUpdate: ((com.example.camera.PhotoEditParams) -> com.example.camera.PhotoEditParams) -> Unit
) {
    val p = state.editParams
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        TuneSlider("Exposure", p.exposure, -1.5f..1.5f) { v -> onUpdate { it.copy(exposure = v) } }
        TuneSlider("Contrast", p.contrast, 0.5f..1.8f) { v -> onUpdate { it.copy(contrast = v) } }
        TuneSlider("Highlights", p.highlights, -1f..1f) { v -> onUpdate { it.copy(highlights = v) } }
        TuneSlider("Shadows", p.shadows, -1f..1f) { v -> onUpdate { it.copy(shadows = v) } }
        TuneSlider("Saturation", p.saturation, 0f..2f) { v -> onUpdate { it.copy(saturation = v) } }
        TuneSlider("Warmth", p.warmth, -1f..1f) { v -> onUpdate { it.copy(warmth = v) } }
        TuneSlider("Tint", p.tint, -1f..1f) { v -> onUpdate { it.copy(tint = v) } }
        TuneSlider("Sharpness", p.sharpness, 0f..2f) { v -> onUpdate { it.copy(sharpness = v) } }
        TuneSlider("Vignette", p.vignette, 0f..1f) { v -> onUpdate { it.copy(vignette = v) } }
        TuneSlider("Film Grain", p.grain, 0f..0.6f) { v -> onUpdate { it.copy(grain = v) } }
    }
}

@Composable
private fun TuneSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TitaniumSilver,
            modifier = Modifier.width(84.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = HasselbladOrange,
                activeTrackColor = HasselbladOrange,
                inactiveTrackColor = HairlineBorder
            ),
            modifier = Modifier.weight(1f).height(30.dp)
        )
        Text(
            text = String.format(Locale.US, "%.2f", value),
            style = MaterialTheme.typography.labelSmall,
            color = IceWhite,
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun AiLabPanel(
    aiState: AiEnhanceState,
    analysis: com.example.camera.AiShotAnalysis?,
    customPrompt: String,
    onCustomPromptChange: (String) -> Unit,
    onRunSmartAnalyze: () -> Unit,
    onRunSuperRes: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRunSmartAnalyze,
                enabled = aiState !is AiEnhanceState.Loading,
                modifier = Modifier.weight(1f).testTag("ai_smart_grade_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ZeissAzure, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI Auto-Grade", style = MaterialTheme.typography.labelSmall, color = IceWhite)
            }
            Button(
                onClick = onRunSuperRes,
                enabled = aiState !is AiEnhanceState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                modifier = Modifier.weight(1f).testTag("ai_super_res_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI Super-Res", style = MaterialTheme.typography.labelSmall, color = ObsidianBlack, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = customPrompt,
            onValueChange = onCustomPromptChange,
            placeholder = { Text("Instruksi AI opsional (mis. pertajam wajah, langit dramatis)...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HasselbladOrange,
                unfocusedBorderColor = HairlineBorder,
                focusedTextColor = IceWhite,
                unfocusedTextColor = IceWhite
            ),
            modifier = Modifier.fillMaxWidth()
        )

        when (aiState) {
            is AiEnhanceState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlateGlass)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = HasselbladOrange, strokeWidth = 2.dp)
                    Text(
                        text = "Firebase AI Logic sedang memproses gambar (estimasi 15-45 detik)...",
                        style = MaterialTheme.typography.bodySmall,
                        color = IceWhite
                    )
                }
            }
            is AiEnhanceState.Success -> {
                Text(
                    text = aiState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TelemetryGreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TelemetryGreen.copy(alpha = 0.12f))
                        .padding(10.dp)
                )
            }
            is AiEnhanceState.Error -> {
                Text(
                    text = "Error AI: ${aiState.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorCrimson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ErrorCrimson.copy(alpha = 0.12f))
                        .padding(10.dp)
                )
            }
            AiEnhanceState.Idle -> {
                if (analysis != null) {
                    Text(
                        text = "${analysis.sceneSummary} — ${analysis.clarityNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                } else {
                    Text(
                        text = "Gunakan AI Super-Res untuk memperjelas hasil zoom 50x–500x & potret wajah, atau AI Auto-Grade untuk kalibrasi warna instan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedTitanium
                    )
                }
            }
        }
    }
}
