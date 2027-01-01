package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.DisplayMember
import com.example.util.FaceMatchResult
import com.example.util.FaceRecognitionHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@Composable
fun FaceSearchDialog(
    members: List<DisplayMember>,
    onMemberSelected: (DisplayMember) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val membersWithPhotos = remember(members) {
        members.filter { FaceRecognitionHelper.hasValidPhotoPath(it.photoPath) }
    }

    val displayRotation = rememberDisplayRotation()
    var useFrontCamera by remember { mutableStateOf(false) }
    var manualQuarterTurns by remember { mutableIntStateOf(0) }
    val currentManualTurns by rememberUpdatedState(manualQuarterTurns)
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var faceDetected by remember { mutableStateOf(false) }
    var isMatching by remember { mutableStateOf(false) }
    var indexDone by remember { mutableIntStateOf(0) }
    var indexTotal by remember(membersWithPhotos.size) { mutableIntStateOf(membersWithPhotos.size) }
    var isPrewarming by remember { mutableStateOf(false) }
    var statusMessage by remember(membersWithPhotos.size) {
        mutableStateOf(
            if (membersWithPhotos.isEmpty()) "હજી કોઈ સભ્યનો ફોટો સેવ નથી — પહેલા સભ્યનો ફોટો ઉમેરો."
            else "ચહેરો કેમેરાની ફ્રેમમાં રાખી 'મેચ કરો' દબાવો."
        )
    }
    var matches by remember { mutableStateOf<List<FaceMatchResult>>(emptyList()) }

    val latestFrameRef = remember { AtomicReference<Bitmap?>(null) }
    val frameLock = remember { ReentrantLock() }

    LaunchedEffect(membersWithPhotos) {
        if (membersWithPhotos.isNotEmpty()) {
            FaceRecognitionHelper.ensureDiskCacheLoaded(context)
            indexDone = FaceRecognitionHelper.getCachedCount(membersWithPhotos)
            indexTotal = membersWithPhotos.size
            if (indexDone < indexTotal) {
                isPrewarming = true
                FaceRecognitionHelper.prewarmSignatures(context, membersWithPhotos) { done, total ->
                    indexDone = done
                    indexTotal = total
                }
                isPrewarming = false
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isMatching = true
                matches = emptyList()
                statusMessage = "ફોટામાં ચહેરો શોધી રહ્યા છીએ..."
                val bmp = FaceRecognitionHelper.loadMemberBitmap(context, uri.toString(), maxDim = 640)
                if (bmp == null) {
                    statusMessage = "ફોટો વાંચી શકાયો નથી."
                    isMatching = false
                    return@launch
                }
                val sig = try {
                    FaceRecognitionHelper.extractSignature(context, bmp, useMirrorAugment = true)
                } finally {
                    bmp.recycle()
                }
                if (sig == null) {
                    faceDetected = false
                    statusMessage = "આ ફોટામાં સ્પષ્ટ ચહેરો મળ્યો નથી."
                    isMatching = false
                    return@launch
                }
                faceDetected = true
                if (membersWithPhotos.isEmpty()) {
                    statusMessage = "ચહેરો ડિટેક્ટ થયો ✓ પણ કોઈ સભ્યના ફોટા સેવ કરેલા નથી."
                    isMatching = false
                    return@launch
                }
                statusMessage = "${membersWithPhotos.size} સભ્ય ફોટા સાથે મેચ કરી રહ્યા છીએ..."
                val found = FaceRecognitionHelper.matchAgainstMembers(
                    context = context,
                    querySignature = sig,
                    members = membersWithPhotos,
                    onProgress = { done, total ->
                        indexDone = done
                        indexTotal = total
                    }
                )
                matches = found
                statusMessage = if (found.isEmpty()) {
                    "કોઈ સભ્ય સાથે મેળ ખાતો ચહેરો મળ્યો નથી. સ્પષ્ટ પ્રકાશમાં ફરી પ્રયત્ન કરો."
                } else {
                    "${found.size} સંભવિત સભ્ય મળ્યા — પસંદ કરો:"
                }
                isMatching = false
            }
        }
    }

    fun scanCurrentCameraFrame() {
        val copy = frameLock.withLock {
            val frame = latestFrameRef.get()
            if (frame != null && !frame.isRecycled) frame.copy(Bitmap.Config.ARGB_8888, false)
            else null
        }
        if (copy == null) {
            statusMessage = "કેમેરા ફ્રેમ તૈયાર નથી — ફરી પ્રયત્ન કરો."
            return
        }
        scope.launch {
            isMatching = true
            matches = emptyList()
            statusMessage = "ચહેરો સ્કેન કરી રહ્યા છીએ..."
            val sig = try {
                FaceRecognitionHelper.extractSignature(context, copy, useMirrorAugment = true)
            } finally {
                copy.recycle()
            }
            if (sig == null) {
                faceDetected = false
                statusMessage = "સ્પષ્ટ ચહેરો મળ્યો નથી — ચહેરો ફ્રેમની વચ્ચે રાખો."
                isMatching = false
                return@launch
            }
            faceDetected = true
            if (membersWithPhotos.isEmpty()) {
                statusMessage = "ચહેરો ડિટેક્ટ થયો ✓ (મેચ કરવા સભ્યોના ફોટા ઉમેરો)"
                isMatching = false
                return@launch
            }
            statusMessage = "${membersWithPhotos.size} સભ્ય ફોટા સાથે મેચ કરી રહ્યા છીએ..."
            val found = FaceRecognitionHelper.matchAgainstMembers(
                context = context,
                querySignature = sig,
                members = membersWithPhotos,
                onProgress = { done, total ->
                    indexDone = done
                    indexTotal = total
                }
            )
            matches = found
            statusMessage = if (found.isEmpty()) {
                "કોઈ મેળ ખાતો સભ્ય મળ્યો નથી. પ્રકાશ અથવા એંગલ બદલી ફરી પ્રયાસ કરો."
            } else {
                "${found.size} સંભવિત સભ્ય મળ્યા — પસંદ કરો:"
            }
            isMatching = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            frameLock.withLock {
                latestFrameRef.getAndSet(null)?.recycle()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Face,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "ફેસ ડીટેક્શન સભ્ય સર્ચ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ફોટા સાથેના સભ્યો: ${membersWithPhotos.size} / ${members.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = !isMatching && !isPrewarming,
                            onClick = {
                                scope.launch {
                                    isPrewarming = true
                                    matches = emptyList()
                                    statusMessage = "ફેસ મોડેલ કેશ રિફ્રેશ થઈ રહ્યું છે..."
                                    FaceRecognitionHelper.clearAllCache(context)
                                    indexDone = 0
                                    indexTotal = membersWithPhotos.size
                                    FaceRecognitionHelper.prewarmSignatures(context, membersWithPhotos) { done, total ->
                                        indexDone = done
                                        indexTotal = total
                                    }
                                    isPrewarming = false
                                    statusMessage = "બધા સભ્યોના ફોટા નવી AI રીતથી ઇન્ડેક્સ થઈ ગયા ✓"
                                }
                            },
                            modifier = Modifier.testTag("face_refresh_cache_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "ફોટા કેશ રિફ્રેશ કરો")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "બંધ કરો")
                        }
                    }
                }

                if (hasPermission) {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val busy = remember { AtomicBoolean(false) }
                    val detector = remember {
                        FaceDetection.getClient(
                            FaceDetectorOptions.Builder()
                                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                                .setMinFaceSize(0.18f)
                                .build()
                        )
                    }
                    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
                    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                    var boundPreview by remember { mutableStateOf<Preview?>(null) }
                    var boundAnalyzer by remember { mutableStateOf<ImageAnalysis?>(null) }

                    LaunchedEffect(previewViewRef, useFrontCamera) {
                        val previewView = previewViewRef ?: return@LaunchedEffect
                        try {
                            val cameraProvider = awaitCameraProvider(previewView.context)
                            boundProvider = cameraProvider

                            val desiredSelector = if (useFrontCamera) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            val fallbackSelector = if (useFrontCamera) {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            } else {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            }

                            val selector = when {
                                cameraProvider.hasCamera(desiredSelector) -> desiredSelector
                                cameraProvider.hasCamera(fallbackSelector) -> {
                                    statusMessage = "આ ડિવાઇસમાં માત્ર એક જ કેમેરો ઉપલબ્ધ છે."
                                    fallbackSelector
                                }
                                else -> {
                                    statusMessage = "કોઈ કેમેરો મળ્યો નથી."
                                    return@LaunchedEffect
                                }
                            }
                            val isFront = selector == CameraSelector.DEFAULT_FRONT_CAMERA

                            val preview = Preview.Builder()
                                .setTargetRotation(displayRotation)
                                .build()
                                .also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                            val resolutionSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(480, 360),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                            val analyzer = ImageAnalysis.Builder()
                                .setResolutionSelector(resolutionSelector)
                                .setTargetRotation(displayRotation)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analyzer.setAnalyzer(executor) { imageProxy ->
                                if (busy.get()) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                busy.set(true)
                                try {
                                    val rotation =
                                        ((imageProxy.imageInfo.rotationDegrees + currentManualTurns * 90) % 360 + 360) % 360
                                    val rawBmp = imageProxy.toBitmap()
                                    val upright = FaceRecognitionHelper.rotateAndMirrorBitmap(
                                        rawBmp,
                                        rotation,
                                        mirrorHorizontal = isFront
                                    )
                                    if (upright !== rawBmp) rawBmp.recycle()

                                    val input = InputImage.fromBitmap(upright, 0)
                                    detector.process(input)
                                        .addOnSuccessListener { faces ->
                                            val hasFace = faces.isNotEmpty()
                                            frameLock.withLock {
                                                val prev = latestFrameRef.getAndSet(upright)
                                                if (prev != null && prev !== upright) prev.recycle()
                                            }
                                            previewView.post {
                                                faceDetected = hasFace
                                            }
                                        }
                                        .addOnFailureListener {
                                            upright.recycle()
                                        }
                                        .addOnCompleteListener {
                                            busy.set(false)
                                            imageProxy.close()
                                        }
                                } catch (e: Exception) {
                                    busy.set(false)
                                    imageProxy.close()
                                }
                            }

                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                analyzer
                            )
                            boundPreview = preview
                            boundAnalyzer = analyzer
                        } catch (e: Exception) {
                            Log.w("FaceSearchDialog", "Camera bind failed: ${e.message}")
                            statusMessage = "કેમેરો ચાલુ થઈ શક્યો નથી."
                        }
                    }

                    LaunchedEffect(displayRotation, boundPreview, boundAnalyzer) {
                        boundPreview?.targetRotation = displayRotation
                        boundAnalyzer?.targetRotation = displayRotation
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { boundProvider?.unbindAll() }
                            detector.close()
                            executor.shutdown()
                        }
                    }

                    val isQuarterTurn = manualQuarterTurns % 2 == 1
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color.Black)
                            .border(
                                width = 2.dp,
                                color = if (faceDetected) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.medium
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewModifier = if (isQuarterTurn) {
                            Modifier
                                .requiredSize(width = maxHeight, height = maxWidth)
                                .graphicsLayer { rotationZ = manualQuarterTurns * 90f }
                        } else {
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = manualQuarterTurns * 90f }
                        }

                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }.also { previewViewRef = it }
                            },
                            modifier = previewModifier
                        )

                        // Status badge
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (faceDetected) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = if (faceDetected) "ચહેરો ડિટેક્ટ થયો ✓" else "ચહેરો શોધી રહ્યા છીએ...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (faceDetected) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        // Rotate 90° and switch front/back camera
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                IconButton(
                                    onClick = { manualQuarterTurns = (manualQuarterTurns + 1) % 4 },
                                    modifier = Modifier.testTag("face_rotate_camera_button")
                                ) {
                                    Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = "કેમેરો 90° ફેરવો")
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                IconButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    modifier = Modifier.testTag("face_switch_camera_button")
                                ) {
                                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "કેમેરા બદલો")
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "ફેસ સ્કેન માટે કેમેરાની પરવાનગી આપો.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("કેમેરા ચાલુ કરો")
                            }
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { scanCurrentCameraFrame() },
                        enabled = hasPermission && !isMatching,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("face_scan_match_button")
                    ) {
                        if (isMatching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("મેચ કરો")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isMatching,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("face_gallery_pick_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ફોટો")
                    }
                }

                if (indexTotal > 0 && (isMatching || isPrewarming || indexDone < indexTotal)) {
                    val progress = (indexDone.toFloat() / indexTotal.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (isPrewarming || isMatching) {
                                "ફોટા ઇન્ડેક્સ થઈ રહ્યા છે: $indexDone / $indexTotal (એકવાર પછી તરત સ્કેન થશે)"
                            } else {
                                "તૈયાર ફોટા: $indexDone / $indexTotal"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (indexTotal > 0 && indexDone >= indexTotal) {
                    Text(
                        text = "બધા $indexTotal ફોટા કેશ થયેલા છે ✓ (ઝડપી સ્કેન)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (matches.isNotEmpty()) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 200.dp)
                    ) {
                        items(matches, key = { it.member.rmId }) { res ->
                            val m = res.member
                            val imgModel = remember(m.photoPath) {
                                FaceRecognitionHelper.resolveImageModel(m.photoPath)
                            }
                            Card(
                                shape = MaterialTheme.shapes.small,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMemberSelected(m) }
                                    .testTag("face_match_item_${m.rmId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (imgModel != null) {
                                        AsyncImage(
                                            model = imgModel,
                                            contentDescription = m.memberName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Person, contentDescription = null)
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = m.memberName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "RM: ${m.rmId} • ${m.city}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "${res.matchPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
