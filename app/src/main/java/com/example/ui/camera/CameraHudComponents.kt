package com.example.ui.camera

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CameraMode
import com.example.camera.ColorScience
import com.example.camera.ManualCameraSettings
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedTitanium
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TitaniumSilver
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
fun ColorScienceSelectorRow(
    selected: ColorScience,
    accentColor: Color,
    onSelect: (ColorScience) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(ObsidianBlack.copy(alpha = 0.72f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorScience.entries.forEach { science ->
            val isSelected = science == selected
            val pillBg by animateColorAsState(
                targetValue = if (isSelected) science.accentColor.copy(alpha = 0.28f) else Color.Transparent,
                animationSpec = tween(260),
                label = "csBg"
            )
            val pillBorder by animateColorAsState(
                targetValue = if (isSelected) science.accentColor else Color.Transparent,
                animationSpec = tween(260),
                label = "csBorder"
            )
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.04f else 1f,
                animationSpec = spring(stiffness = 500f, dampingRatio = 0.75f),
                label = "csScale"
            )
            Row(
                modifier = Modifier
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(RoundedCornerShape(18.dp))
                    .background(pillBg)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = pillBorder,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { onSelect(science) }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
                    .testTag("color_science_${science.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(science.accentColor)
                )
                Text(
                    text = science.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) IceWhite else TitaniumSilver
                )
            }
        }
    }
}

@Composable
fun TactileZoomController(
    currentZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    isFrontCamera: Boolean,
    accentColor: Color,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val presets = remember(minZoom, isFrontCamera) {
        if (isFrontCamera) {
            listOf(1.0f, 1.5f, 2.0f, 5.0f)
        } else {
            buildList {
                if (minZoom <= 0.75f) add(0.6f)
                add(1.0f)
                add(2.0f)
                add(3.0f)
                add(6.0f)
                add(10.0f)
                add(50.0f)
                add(100.0f)
                add(500.0f)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val focalMm = (23f * currentZoom).roundToInt()
        val zoomFormatted = when {
            currentZoom >= 100f -> "${currentZoom.roundToInt()}x"
            currentZoom >= 10f -> String.format(Locale.US, "%.0fx", currentZoom)
            else -> String.format(Locale.US, "%.1fx", currentZoom)
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianBlack.copy(alpha = 0.72f))
                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = zoomFormatted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = "${focalMm}mm",
                style = MaterialTheme.typography.labelSmall,
                color = TitaniumSilver
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick-Tap Focal Pills
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(24.dp))
                .background(ObsidianBlack.copy(alpha = 0.68f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                val isActive = abs(currentZoom - preset) < (preset * 0.14f).coerceAtLeast(0.15f)
                val label = if (preset >= 10f) "${preset.toInt()}x"
                else if (preset == preset.toInt().toFloat()) "${preset.toInt()}x"
                else String.format(Locale.US, "%.1fx", preset)

                val pillColor by animateColorAsState(
                    targetValue = if (isActive) accentColor else SlateGlass.copy(alpha = 0.7f),
                    animationSpec = tween(220),
                    label = "zoomPillColor"
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (isActive) 1.08f else 1f,
                    animationSpec = spring(stiffness = 500f, dampingRatio = 0.7f),
                    label = "zoomPillScale"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer { scaleX = pillScale; scaleY = pillScale }
                        .size(width = 42.dp, height = 34.dp)
                        .clip(CircleShape)
                        .background(pillColor)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onZoomChange(preset)
                        }
                        .testTag("zoom_pill_$label"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isActive) ObsidianBlack else IceWhite
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SmoothLogarithmicZoomSlider(
            currentZoom = currentZoom,
            minZoom = minZoom.coerceAtMost(1f),
            maxZoom = maxZoom,
            accentColor = accentColor,
            onZoomChange = onZoomChange
        )
    }
}

@Composable
private fun SmoothLogarithmicZoomSlider(
    currentZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    accentColor: Color,
    onZoomChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val safeMin = minZoom.coerceAtLeast(0.5f)
    val safeMax = maxZoom.coerceAtLeast(safeMin + 0.5f)
    val logMin = ln(safeMin.toDouble())
    val logMax = ln(safeMax.toDouble())

    val rawNorm = ((ln(currentZoom.coerceIn(safeMin, safeMax).toDouble()) - logMin) / (logMax - logMin))
        .toFloat()
        .coerceIn(0f, 1f)

    val normalized by animateFloatAsState(
        targetValue = rawNorm,
        animationSpec = spring(stiffness = 750f, dampingRatio = 0.92f),
        label = "zoomSliderSmooth"
    )

    var lastHapticBucket by remember { mutableFloatStateOf(-1f) }

    Box(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(ObsidianBlack.copy(alpha = 0.75f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(21.dp))
            .pointerInput(safeMin, safeMax) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val xNorm = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val targetLog = logMin + xNorm * (logMax - logMin)
                    val newZoom = exp(targetLog).toFloat().coerceIn(safeMin, safeMax)
                    val bucket = (xNorm * 28f).roundToInt().toFloat()
                    if (bucket != lastHapticBucket) {
                        lastHapticBucket = bucket
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onZoomChange(newZoom)
                }
            }
            .testTag("smooth_zoom_slider"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 16.dp)
        ) {
            val tickCount = 36
            val trackW = size.width
            val midY = size.height / 2f

            for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val x = frac * trackW
                val isMajor = i % 6 == 0
                val tickH = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                val tickColor = if (frac <= normalized) accentColor.copy(alpha = 0.9f) else MutedTitanium.copy(alpha = 0.5f)
                drawLine(
                    color = tickColor,
                    start = Offset(x, midY - tickH / 2f),
                    end = Offset(x, midY + tickH / 2f),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx()
                )
            }

            val thumbX = normalized * trackW
            drawLine(
                color = IceWhite,
                start = Offset(thumbX, 2.dp.toPx()),
                end = Offset(thumbX, size.height - 2.dp.toPx()),
                strokeWidth = 3.dp.toPx()
            )
            drawCircle(
                color = accentColor,
                radius = 5.dp.toPx(),
                center = Offset(thumbX, midY)
            )
        }
    }
}

@Composable
fun ZoomRadarMinimap(
    zoomRatio: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = zoomRatio >= 15f,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.85f),
        exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBlack.copy(alpha = 0.78f))
                .border(1.dp, accentColor.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        color = TitaniumSilver.copy(alpha = 0.45f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawLine(
                        color = TitaniumSilver.copy(alpha = 0.25f),
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawLine(
                        color = TitaniumSilver.copy(alpha = 0.25f),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    val boxFrac = (1f / (zoomRatio / 6f)).coerceIn(0.10f, 0.75f)
                    val boxW = size.width * boxFrac
                    val boxH = size.height * boxFrac
                    drawRect(
                        color = accentColor,
                        topLeft = Offset((size.width - boxW) / 2f, (size.height - boxH) / 2f),
                        size = Size(boxW, boxH),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${zoomRatio.roundToInt()}x",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = accentColor
            )
        }
    }
}

@Composable
fun ArtificialHorizonBar(
    rollDegrees: Float,
    horizonLockEnabled: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isLevel = abs(rollDegrees) < 1.8f
    val indicatorColor by animateColorAsState(
        targetValue = if (isLevel) TelemetryGreen else accentColor,
        animationSpec = tween(200),
        label = "horizonColor"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBlack.copy(alpha = 0.65f))
            .border(1.dp, indicatorColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(indicatorColor)
        )
        Text(
            text = if (horizonLockEnabled) {
                "HL ${String.format(Locale.US, "%+.1f°", rollDegrees)}"
            } else {
                String.format(Locale.US, "%+.1f°", rollDegrees)
            },
            style = MaterialTheme.typography.labelSmall,
            color = IceWhite
        )
    }
}

@Composable
fun ModeCarousel(
    selectedMode: CameraMode,
    isRecording: Boolean,
    accentColor: Color,
    onSelectMode: (CameraMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val textColor by animateColorAsState(
                targetValue = if (isSelected) accentColor else TitaniumSilver,
                animationSpec = tween(240),
                label = "modeTextColor"
            )
            val dotSize by animateDpAsState(
                targetValue = if (isSelected) 5.dp else 0.dp,
                animationSpec = spring(stiffness = 500f, dampingRatio = 0.7f),
                label = "modeDotSize"
            )
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isRecording) { onSelectMode(mode) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("mode_tab_${mode.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
fun ProManualControlsDrawer(
    settings: ManualCameraSettings,
    hardwareSupportsRaw: Boolean,
    accentColor: Color,
    onIsoChange: (Int) -> Unit,
    onShutterChange: (Int) -> Unit,
    onEvChange: (Float) -> Unit,
    onFocusChange: (Float, Boolean) -> Unit,
    onResetAuto: () -> Unit,
    onToggleRaw: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CarbonSurface.copy(alpha = 0.90f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PRO",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (settings.rawDngEnabled) "RAW ON" else if (hardwareSupportsRaw) "RAW OFF" else "RAW N/A",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (settings.rawDngEnabled) TelemetryGreen else TitaniumSilver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SlateGlass)
                        .clickable { onToggleRaw() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("pro_raw_toggle")
                )
                Text(
                    text = if (settings.manualExposureActive) "AUTO AE" else "AE",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceWhite,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SlateGlass)
                        .clickable { onResetAuto() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("pro_ae_reset")
                )
            }
        }

        ProSliderRow(
            label = "ISO ${settings.iso}",
            value = (settings.iso - 50f) / (3200f - 50f),
            accentColor = accentColor,
            onValueChange = { frac -> onIsoChange((50 + frac * 3150).roundToInt()) }
        )

        ProSliderRow(
            label = "S 1/${settings.shutterSpeedDenom}s",
            value = (ln(settings.shutterSpeedDenom.toDouble()) - ln(4.0)).toFloat() /
                (ln(4000.0) - ln(4.0)).toFloat(),
            accentColor = accentColor,
            onValueChange = { frac ->
                val denom = exp(ln(4.0) + frac * (ln(4000.0) - ln(4.0))).roundToInt()
                onShutterChange(denom)
            }
        )

        ProSliderRow(
            label = "EV ${String.format(Locale.US, "%+.1f", settings.exposureEv)}",
            value = (settings.exposureEv + 2f) / 4f,
            accentColor = accentColor,
            onValueChange = { frac -> onEvChange(frac * 4f - 2f) }
        )

        ProSliderRow(
            label = if (settings.manualFocusActive) "MF ${(settings.focusDistanceNorm * 100).roundToInt()}%" else "AF",
            value = settings.focusDistanceNorm,
            accentColor = accentColor,
            onValueChange = { frac -> onFocusChange(frac, frac > 0.02f) }
        )
    }
}

@Composable
private fun ProSliderRow(
    label: String,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = IceWhite,
            modifier = Modifier.width(76.dp)
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = HairlineBorder
            ),
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
    }
}
