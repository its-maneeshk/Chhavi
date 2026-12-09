package com.chhavi.feature.viewfinder

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.chhavi.core.camera.AspectRatioMode
import com.chhavi.core.camera.CameraController
import com.chhavi.core.camera.CaptureTimer
import com.chhavi.core.camera.FlashMode
import com.chhavi.core.camera.LensFacing
import com.chhavi.core.gl.LutGpuProcessor
import com.chhavi.core.gl.LutPresets
import com.chhavi.core.gl.LutRepository
import com.chhavi.core.pose.PoseFrame
import com.chhavi.core.pose.PosePoint
import com.chhavi.core.camera.ManualCameraState
import com.chhavi.core.camera.CameraCapabilities
import com.chhavi.core.pose.PoseTemplates
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewfinderScreen(
    controller: CameraController,
    onOpenGallery: (Uri?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var proMode by remember { mutableStateOf(false) }
    var poseEnabled by remember { mutableStateOf(true) }
    var gridEnabled by remember { mutableStateOf(false) }
    var selectedPose by remember { mutableIntStateOf(0) }
    var selectedLut by remember { mutableIntStateOf(0) }
    var lutIntensity by remember { mutableFloatStateOf(1f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(0f) }
    var recentUri by remember { mutableStateOf<Uri?>(null) }
    var poseFrame by remember { mutableStateOf<PoseFrame?>(null) }

    val lens by controller.lensFacing.collectAsState()
    val flash by controller.flashMode.collectAsState()
    val aspect by controller.aspectRatio.collectAsState()
    val timer by controller.timer.collectAsState()
    val capabilities by controller.capabilities.collectAsState()
    val manual by controller.manualState.collectAsState()
    val cameraError by controller.error.collectAsState()

    LaunchedEffect(previewView) {
        previewView?.let { view -> controller.start(lifecycleOwner, view) }
    }
    LaunchedEffect(cameraError) {
        cameraError?.let {
            snackbar.showSnackbar(it)
            controller.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Color(0xFF090A0C),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = flash == FlashMode.OFF,
                        onClick = { controller.setFlash(FlashMode.OFF) },
                        label = { Text("Flash off") },
                    )
                    FilterChip(
                        selected = flash == FlashMode.ON,
                        onClick = { controller.setFlash(FlashMode.ON) },
                        label = { Text("On") },
                    )
                    FilterChip(
                        selected = flash == FlashMode.AUTO,
                        onClick = { controller.setFlash(FlashMode.AUTO) },
                        label = { Text("Auto") },
                    )
                }
                AssistChip(
                    onClick = {
                        gridEnabled = !gridEnabled
                    },
                    label = { Text(if (gridEnabled) "Grid on" else "Grid") },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PreviewView(viewContext).also {
                            it.scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewView = it
                        }
                    },
                )
                if (gridEnabled) RuleOfThirdsGrid()
                if (poseEnabled) PoseGuideOverlay(poseFrame, selectedPose)

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(
                        onClick = {
                            controller.switchLens()
                        },
                        label = { Text(if (lens == LensFacing.BACK) "Rear" else "Front") },
                    )
                    AssistChip(
                        onClick = {
                            controller.setAspectRatio(
                                when (aspect) {
                                    AspectRatioMode.RATIO_4_3 -> AspectRatioMode.RATIO_16_9
                                    AspectRatioMode.RATIO_16_9 -> AspectRatioMode.RATIO_1_1
                                    AspectRatioMode.RATIO_1_1 -> AspectRatioMode.RATIO_4_3
                                },
                            )
                        },
                        label = { Text("${aspect.width}:${aspect.height}") },
                    )
                }
            }

            if (!proMode) {
                CasualControls(
                    poseEnabled = poseEnabled,
                    onPoseEnabled = { poseEnabled = it },
                    selectedPose = selectedPose,
                    onPoseSelected = { selectedPose = it },
                    selectedLut = selectedLut,
                    onLutSelected = { selected ->
                        selectedLut = selected
                        val lut = LutRepository(context).loadBundled(LutPresets.bundled[selected])
                        controller.setColorGrading(lut, lutIntensity, contrast, saturation)
                    },
                    lutIntensity = lutIntensity,
                    onLutIntensity = {
                        lutIntensity = it
                        val lut = LutRepository(context).loadBundled(LutPresets.bundled[selectedLut])
                        controller.setColorGrading(lut, lutIntensity, contrast, saturation)
                    },
                )
            } else {
                ProControls(
                    controller = controller,
                    capabilities = capabilities,
                    manual = manual,
                    lutIntensity = lutIntensity,
                    contrast = contrast,
                    saturation = saturation,
                    onLutIntensity = { lutIntensity = it },
                    onContrast = { contrast = it },
                    onSaturation = { saturation = it },
                    context = context,
                    selectedLut = selectedLut,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onOpenGallery(recentUri) },
                    shape = CircleShape,
                ) {
                    Text(if (recentUri == null) "Gallery" else "Recent")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !proMode,
                            onClick = { proMode = false },
                            label = { Text("Casual") },
                        )
                        FilterChip(
                            selected = proMode,
                            onClick = { proMode = true },
                            label = { Text("Pro") },
                        )
                    }
                    Button(
                        onClick = {
                            controller.capture { result ->
                                if (result.isSuccess) {
                                    recentUri = result.getOrNull()
                                    scope.launch { snackbar.showSnackbar("Photo saved to Pictures/Chhavi") }
                                } else {
                                    scope.launch {
                                        snackbar.showSnackbar(
                                            result.exceptionOrNull()?.message ?: "Capture failed",
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.size(76.dp),
                        shape = CircleShape,
                    ) {
                        Text("Capture")
                    }
                }
                AssistChip(
                    onClick = {
                        controller.setCaptureTimer(
                            when (timer) {
                                CaptureTimer.OFF -> CaptureTimer.THREE_SECONDS
                                CaptureTimer.THREE_SECONDS -> CaptureTimer.TEN_SECONDS
                                CaptureTimer.TEN_SECONDS -> CaptureTimer.OFF
                            },
                        )
                    },
                    label = {
                        Text(
                            when (timer) {
                                CaptureTimer.OFF -> "Timer"
                                CaptureTimer.THREE_SECONDS -> "3 sec"
                                CaptureTimer.TEN_SECONDS -> "10 sec"
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun RuleOfThirdsGrid() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = Stroke(width = 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.55f), Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeWidth = 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.55f), Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeWidth = 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), strokeWidth = 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun PoseGuideOverlay(frame: PoseFrame?, selectedPose: Int) {
    val template = PoseTemplates.all[selectedPose]
    Canvas(modifier = Modifier.fillMaxSize()) {
        template.points.forEach { (index, point) ->
            val detected = frame?.points?.getOrNull(index)
            val target = Offset(point.x * size.width, point.y * size.height)
            drawCircle(Color(0x99FFA65C), radius = 10.dp.toPx(), center = target)
            if (detected != null && detected.visibility >= 0.5f) {
                val current = Offset(detected.x * size.width, detected.y * size.height)
                drawCircle(Color(0xBFFFFFFF), radius = 7.dp.toPx(), center = current)
                drawLine(Color.White.copy(alpha = 0.72f), current, target, strokeWidth = 3.dp.toPx())
            }
        }
    }
}

@Composable
private fun CasualControls(
            poseEnabled: Boolean,
            onPoseEnabled: (Boolean) -> Unit,
            selectedPose: Int,
            onPoseSelected: (Int) -> Unit,
            selectedLut: Int,
            onLutSelected: (Int) -> Unit,
            lutIntensity: Float,
            onLutIntensity: (Float) -> Unit,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC17191D), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pose guide", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = poseEnabled, onCheckedChange = onPoseEnabled)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PoseTemplates.all.indices.toList()) { index ->
                        FilterChip(
                            selected = selectedPose == index,
                            onClick = { onPoseSelected(index) },
                            label = { Text(PoseTemplates.all[index].name) },
                        )
                    }
                }
                Text("Look", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LutPresets.bundled.indices.toList()) { index ->
                        FilterChip(
                            selected = selectedLut == index,
                            onClick = { onLutSelected(index) },
                            label = { Text(LutPresets.bundled[index].name) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Intensity", modifier = Modifier.width(72.dp))
                    Slider(
                        value = lutIntensity,
                        onValueChange = onLutIntensity,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${(lutIntensity * 100).toInt()}%")
                }
            }
        }

@Composable
private fun ProControls(
            controller: CameraController,
            capabilities: CameraCapabilities,
            manual: ManualCameraState,
            lutIntensity: Float,
            contrast: Float,
            saturation: Float,
            onLutIntensity: (Float) -> Unit,
            onContrast: (Float) -> Unit,
            onSaturation: (Float) -> Unit,
            context: android.content.Context,
            selectedLut: Int,
        ) {
            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                uri?.let {
                    context.contentResolver.takePersistableUriPermission(
                        it,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                    context.contentResolver.openInputStream(it)?.use { stream ->
                        val lut = LutRepository(context).importCustom(stream, uri.lastPathSegment ?: "Custom LUT")
                        val repo = LutRepository(context)
                        controller.setColorGrading(lut, lutIntensity, contrast, saturation)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC17191D), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ManualSlider(
                    label = "ISO",
                    enabled = capabilities.isoRange != null,
                    valueText = manual.iso?.toString() ?: "Auto",
                    value = manual.iso?.toFloat()
                        ?: capabilities.isoRange?.start?.toFloat()
                        ?: 100f,
                    range = (capabilities.isoRange?.start?.toFloat() ?: 100f)..(
                        capabilities.isoRange?.endInclusive?.toFloat() ?: 100f
                    ),
                    onValue = { controller.setIso(it.toInt()) },
                )
                ManualSlider(
                    label = "Shutter",
                    enabled = capabilities.exposureTimeRange != null,
                    valueText = manual.exposureTimeNanos?.let { "${it / 1_000_000f} ms" } ?: "Auto",
                    value = manual.exposureTimeNanos?.toFloat()
                        ?: capabilities.exposureTimeRange?.start?.toFloat()
                        ?: 1_000_000f,
                    range = (capabilities.exposureTimeRange?.start?.toFloat() ?: 1_000_000f)..(
                        capabilities.exposureTimeRange?.endInclusive?.toFloat() ?: 1_000_000f
                    ),
                    onValue = { controller.setExposureTimeNanos(it.toLong()) },
                )
                ManualSlider(
                    label = "Focus",
                    enabled = capabilities.focusDistanceSupported,
                    valueText = manual.focusDistance?.let { "%.2f m".format(it) } ?: "Auto",
                    value = manual.focusDistance ?: capabilities.minimumFocusDistance,
                    range = 0f..capabilities.minimumFocusDistance.coerceAtLeast(1f),
                    onValue = { controller.setFocusDistance(it) },
                )
                ManualSlider(
                    label = "EV",
                    enabled = capabilities.exposureCompensationRange != null,
                    valueText = manual.exposureCompensation.toString(),
                    value = manual.exposureCompensation.toFloat(),
                    range = (capabilities.exposureCompensationRange?.start?.toFloat() ?: 0f)..(
                        capabilities.exposureCompensationRange?.endInclusive?.toFloat() ?: 0f
                    ),
                    onValue = { controller.setExposureCompensation(it.toInt()) },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("LUT ${((lutIntensity) * 100).toInt()}%", modifier = Modifier.width(92.dp))
                    Slider(lutIntensity, onLutIntensity, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Contrast", modifier = Modifier.width(92.dp))
                    Slider(contrast, onContrast, valueRange = -1f..1f, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Saturation", modifier = Modifier.width(92.dp))
                    Slider(saturation, onSaturation, valueRange = -1f..1f, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Import .cube LUT")
                }
            }
        }

@Composable
private fun ManualSlider(
            label: String,
            enabled: Boolean,
            valueText: String,
            value: Float,
            range: ClosedFloatingPointRange<Float>,
            onValue: (Float) -> Unit,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$label: $valueText",
                    modifier = Modifier.width(118.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                if (range.start < range.endInclusive) {
                    Slider(
                        value = value.coerceIn(range),
                        onValueChange = onValue,
                        valueRange = range,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Text(if (enabled) "Unavailable" else "Unavailable", style = MaterialTheme.typography.labelSmall)
                }
            }
}
