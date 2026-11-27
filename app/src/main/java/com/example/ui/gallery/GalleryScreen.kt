package com.example.ui.gallery

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.camera.ImageProcessingEngine
import com.example.camera.LocalMediaItem
import com.example.data.LocalMediaRepository
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HasselbladOrange
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedTitanium
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TitaniumSilver
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun GalleryScreen(
    onBack: () -> Unit,
    onEditPhoto: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { LocalMediaRepository(context) }
    var items by remember { mutableStateOf<List<LocalMediaItem>>(emptyList()) }
    var selectedVideo by remember { mutableStateOf<LocalMediaItem?>(null) }
    var selectedPhoto by remember { mutableStateOf<LocalMediaItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onEditPhoto(uri)
        }
    }

    LaunchedEffect(Unit) {
        items = repo.loadOpticXGallery()
    }

    Scaffold(
        containerColor = ObsidianBlack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gallery_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Kamera",
                            tint = IceWhite
                        )
                    }
                    Column {
                        Text(
                            text = "GALERI OPTICX",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite
                        )
                        Text(
                            text = "Tersimpan otomatis di Pictures/OpticXPro",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedTitanium
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HasselbladOrange),
                    modifier = Modifier.testTag("import_phone_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impor HP", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    ) { padding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = HasselbladOrange,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Belum Ada Foto atau Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite
                    )
                    Text(
                        text = "Semua foto 200MP, RAW DNG, dan video yang Anda ambil otomatis tersimpan ke Galeri HP. Anda juga bisa mengimpor foto dari galeri HP untuk diedit & ditingkatkan AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange)
                    ) {
                        Text("Pilih Foto dari Galeri HP", color = ObsidianBlack)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { "${it.isVideo}_${it.id}" }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CarbonSurface)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                if (item.isVideo) selectedVideo = item else selectedPhoto = item
                            }
                            .testTag("gallery_item_${item.id}")
                    ) {
                        AsyncImage(
                            model = item.uri,
                            contentDescription = item.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (item.isVideo) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianBlack.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Putar Video",
                                    tint = IceWhite
                                )
                            }
                            val secs = (item.durationMs / 1000L).coerceAtLeast(0L)
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBlack.copy(alpha = 0.75f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = null,
                                    tint = HasselbladOrange,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%d:%02d", secs / 60, secs % 60),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IceWhite
                                )
                            }
                        } else if (item.isRaw) {
                            Text(
                                text = "RAW DNG",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryGreen,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBlack.copy(alpha = 0.8f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Photo Detail & Download / Edit Dialog
    selectedPhoto?.let { photo ->
        Dialog(
            onDismissRequest = { selectedPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedPhoto = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutup", tint = IceWhite)
                    }
                    Text(
                        text = photo.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = TitaniumSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = if (photo.isRaw) "image/x-adobe-dng" else "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, photo.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan / Export Foto"))
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "Bagikan", tint = IceWhite)
                    }
                }

                AsyncImage(
                    model = photo.uri,
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = ImageProcessingEngine.exportMediaToDownloads(
                                    context = context,
                                    sourceUri = photo.uri,
                                    displayName = photo.displayName,
                                    isVideo = false
                                )
                                snackbarHostState.showSnackbar(
                                    res.fold(
                                        onSuccess = { "Tersimpan ke Download/OpticXPro (${it})" },
                                        onFailure = { "Gagal export: ${it.localizedMessage}" }
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("export_photo_download")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download")
                    }

                    Button(
                        onClick = {
                            val uri = photo.uri
                            selectedPhoto = null
                            onEditPhoto(uri)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                        modifier = Modifier.weight(1f).testTag("open_pro_editor_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Pro + AI", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Video Player & Download Dialog
    selectedVideo?.let { video ->
        Dialog(
            onDismissRequest = { selectedVideo = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedVideo = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutup", tint = IceWhite)
                    }
                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = IceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, video.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Video"))
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "Bagikan Video", tint = IceWhite)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val mc = MediaController(ctx)
                                mc.setAnchorView(this)
                                setMediaController(mc)
                                setVideoURI(video.uri)
                                setOnPreparedListener { it.isLooping = true; start() }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val res = ImageProcessingEngine.exportMediaToDownloads(
                                context = context,
                                sourceUri = video.uri,
                                displayName = video.displayName,
                                isVideo = true
                            )
                            snackbarHostState.showSnackbar(
                                res.fold(
                                    onSuccess = { "Video diekspor ke Download/OpticXPro" },
                                    onFailure = { "Gagal export video: ${it.localizedMessage}" }
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HasselbladOrange),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = ObsidianBlack)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Video ke Downloads", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
