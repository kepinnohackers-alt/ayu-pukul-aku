package com.example.ui.cloud

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camera.ColorScience
import com.example.firebase.CameraPreset
import com.example.firebase.GoogleSignInButton
import com.example.firebase.authStateFlow
import com.example.firebase.signOutUser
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudPresetsAndSettingsSheet(
    isOnline: Boolean,
    currentColorScience: ColorScience,
    currentZoom: Float,
    currentEv: Float,
    gridEnabled: Boolean,
    watermarkEnabled: Boolean,
    faceClarityBoost: Boolean,
    video60Fps: Boolean,
    onToggleGrid: () -> Unit,
    onToggleWatermark: () -> Unit,
    onToggleFaceClarity: () -> Unit,
    onToggleVideo60Fps: () -> Unit,
    onApplyPreset: (ColorScience, Float, Float) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authError by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CarbonSurface,
        contentColor = IceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Online/Offline Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PENGATURAN & CLOUD PRESETS", style = MaterialTheme.typography.titleMedium, color = IceWhite)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isOnline) TelemetryGreen.copy(alpha = 0.15f) else SlateGlass)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = if (isOnline) TelemetryGreen else MutedTitanium,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isOnline) "ONLINE" else "OFFLINE LOKAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) TelemetryGreen else TitaniumSilver
                    )
                }
            }

            // Offline Camera Settings Switches
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack.copy(alpha = 0.55f))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                SettingToggleRow("Grid Rule of Thirds", gridEnabled, onToggleGrid)
                SettingToggleRow("Watermark Telemetry (OpticX)", watermarkEnabled, onToggleWatermark)
                SettingToggleRow("Face & Subject Clarity Boost", faceClarityBoost, onToggleFaceClarity)
                SettingToggleRow("Video Smooth 60 FPS", video60Fps, onToggleVideo60Fps)
            }

            // Auto-Save Gallery & Export Link Info
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack.copy(alpha = 0.55f))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("PENYIMPANAN OTOMATIS & EKSPOR", style = MaterialTheme.typography.labelSmall, color = HasselbladOrange)
                Text(
                    text = "Foto 200MP, RAW DNG, & Video otomatis masuk ke Galeri HP (Pictures/OpticXPro & Movies/OpticXPro). Gunakan tombol Download di Galeri untuk menyalin ke folder Download/OpticXPro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TitaniumSilver
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateGlass)
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("OpticX Folder", "Pictures/OpticXPro"))
                            copiedNotice = "Lokasi folder galeri disalin: Pictures/OpticXPro"
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copiedNotice ?: "Path Galeri: Pictures/OpticXPro · Download/OpticXPro",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceWhite
                    )
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Salin Path", tint = HasselbladOrange, modifier = Modifier.size(16.dp))
                }
            }

            // Firebase Auth + Firestore Synced Presets (strictly auth-gated)
            val user = currentUser
            if (user == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateGlass)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("FIREBASE CLOUD PRESETS", style = MaterialTheme.typography.labelSmall, color = HasselbladOrange)
                    Text(
                        text = "Kamera tetap bekerja 100% offline tanpa login. Masuk dengan Google jika ingin menyimpan & menyinkronkan preset warna ke Firebase Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                    authError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
                    }
                    GoogleSignInButton(
                        onAuthSuccess = {
                            authError = null
                            currentUser = Firebase.auth.currentUser
                        },
                        onAuthError = { msg -> authError = msg },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                key(user.uid) {
                    val cloudVm: CloudPresetsViewModel = viewModel(
                        key = user.uid,
                        factory = CloudPresetsViewModel.provideFactory(user.uid)
                    )
                    AuthenticatedCloudPresetsSection(
                        userEmail = user.email ?: user.uid,
                        viewModel = cloudVm,
                        currentColorScience = currentColorScience,
                        currentZoom = currentZoom,
                        currentEv = currentEv,
                        onApplyPreset = { preset ->
                            onApplyPreset(
                                preset.resolvedColorScience(),
                                preset.exposureBias.toFloat(),
                                preset.preferredZoom.toFloat()
                            )
                            onDismiss()
                        },
                        onSignOut = {
                            signOutUser(credentialManager, scope) {
                                currentUser = null
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = IceWhite)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = HasselbladOrange
            )
        )
    }
}

@Composable
private fun AuthenticatedCloudPresetsSection(
    userEmail: String,
    viewModel: CloudPresetsViewModel,
    currentColorScience: ColorScience,
    currentZoom: Float,
    currentEv: Float,
    onApplyPreset: (CameraPreset) -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.presetsState.collectAsStateWithLifecycle()
    val status by viewModel.actionStatus.collectAsStateWithLifecycle()
    var presetName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateGlass)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("CLOUD PRESETS (FIRESTORE)", style = MaterialTheme.typography.labelSmall, color = TelemetryGreen)
                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = TitaniumSilver)
            }
            IconButton(onClick = onSignOut, modifier = Modifier.testTag("cloud_sign_out_button")) {
                Icon(Icons.Filled.Logout, contentDescription = "Keluar Akun", tint = TitaniumSilver)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it.take(60) },
                placeholder = { Text("Nama preset (${currentColorScience.displayName} ${currentZoom.toInt()}x)", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HasselbladOrange,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = IceWhite,
                    unfocusedTextColor = IceWhite
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val clean = presetName.trim().ifBlank {
                        "${currentColorScience.displayName} ${String.format(Locale.US, "%.1fx", currentZoom)}"
                    }
                    viewModel.savePreset(
                        CameraPreset(
                            name = clean,
                            colorScience = currentColorScience.name,
                            exposureBias = currentEv.toDouble(),
                            preferredZoom = currentZoom.toDouble(),
                            notes = "Saved from OpticX Pro"
                        )
                    )
                    presetName = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                modifier = Modifier.testTag("save_cloud_preset_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = "Simpan Preset", tint = ObsidianBlack, modifier = Modifier.size(18.dp))
            }
        }

        status?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = TelemetryGreen)
        }

        when (val s = state) {
            is PresetsUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = HasselbladOrange)
            }
            is PresetsUiState.Error -> {
                Text("Error Firestore: ${s.message}", style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
            }
            is PresetsUiState.Success -> {
                if (s.presets.isEmpty()) {
                    Text("Belum ada preset tersimpan di cloud.", style = MaterialTheme.typography.bodySmall, color = MutedTitanium)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(160.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(s.presets, key = { it.id }) { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CarbonSurface)
                                    .clickable { onApplyPreset(preset) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(preset.resolvedColorScience().accentColor)
                                    )
                                    Column {
                                        Text(preset.name, style = MaterialTheme.typography.bodySmall, color = IceWhite, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${preset.resolvedColorScience().displayName} · ${String.format(Locale.US, "%.1fx", preset.preferredZoom)} · EV ${String.format(Locale.US, "%+.1f", preset.exposureBias)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedTitanium
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus Preset", tint = MutedTitanium, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
