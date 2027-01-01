package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.DisplayMember
import com.example.util.IntentUtils
import com.example.util.QrUtils
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
fun StatTile(
    title: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

val LocalFaceSearchMembers = compositionLocalOf<List<DisplayMember>> { emptyList() }
val LocalSheetWebhookUrl = compositionLocalOf { "" }

@Composable
fun SearchWithScanRow(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    onFaceScanClick: () -> Unit,
    onQrScanClick: () -> Unit,
    faceContentDescription: String = "ફેસ ડિટેક્શન",
    qrContentDescription: String = "ક્યુઆર કોડ સ્કેન",
    searchTestTag: String,
    faceTestTag: String,
    qrTestTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "શોધો",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder?.takeIf { it.isNotBlank() }?.let { "$label — $it" } ?: label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(searchTestTag)
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "સાફ કરો",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onFaceScanClick)
                    .testTag(faceTestTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Face,
                        contentDescription = faceContentDescription,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "ફેસ ડિટેક્શન",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onQrScanClick)
                    .testTag(qrTestTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = qrContentDescription,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "ક્યુઆર કોડ",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MemberLookupBar(
    label: String,
    query: String,
    onQueryChange: (String) -> Unit,
    searchResults: List<DisplayMember>,
    selectedMember: DisplayMember?,
    onMemberSelected: (DisplayMember) -> Unit,
    onClearSelection: () -> Unit,
    onScanClick: () -> Unit,
    testTagPrefix: String
) {
    val faceMembers = LocalFaceSearchMembers.current
    var showFaceScanner by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SearchWithScanRow(
            query = query,
            onQueryChange = onQueryChange,
            label = label,
            placeholder = "મોબાઇલ નંબર / RM ID / નામ",
            onFaceScanClick = { showFaceScanner = true },
            onQrScanClick = onScanClick,
            faceContentDescription = "ફેસ સ્કેનથી સભ્ય શોધો",
            qrContentDescription = "QR કોડ સ્કેન કરો",
            searchTestTag = "${testTagPrefix}_lookup_input",
            faceTestTag = "${testTagPrefix}_face_scan_button",
            qrTestTag = "${testTagPrefix}_qr_scan_button"
        )

        if (showFaceScanner) {
            FaceSearchDialog(
                members = faceMembers,
                onMemberSelected = { member ->
                    showFaceScanner = false
                    onMemberSelected(member)
                },
                onDismiss = { showFaceScanner = false }
            )
        }

        if (selectedMember != null) {
            Spacer(Modifier.height(10.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "પસંદ કરેલ સભ્ય",
                            tint = MaterialTheme.colorScheme.onTertiary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedMember.memberName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "RM: ${selectedMember.rmId} • ${selectedMember.mobile.ifBlank { "મોબાઇલ નથી" }} • ${selectedMember.city}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onClearSelection) {
                        Text("બદલો")
                    }
                }
            }
        } else if (query.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            if (searchResults.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "કોઈ રજીસ્ટર સભ્ય મળ્યો નથી. પહેલા સભ્ય વિભાગમાં નોંધણી કરો.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        searchResults.take(6).forEachIndexed { idx, member ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMemberSelected(member) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.memberName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "RM: ${member.rmId} • ${member.mobile} • ${member.city}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < searchResults.take(6).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MemberQrPassDialog(
    member: DisplayMember,
    mandirName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val village = remember(member.village, member.city) { member.village.ifBlank { member.city } }
    val payload = remember(member.rmId, member.mobile) {
        QrUtils.buildMemberQrPayload(member.rmId, member.mobile)
    }
    val qrBitmap = remember(payload) { QrUtils.generateQrBitmap(payload, 512) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = mandirName.ifBlank { "SGV Mandir" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "${member.memberName} QR કોડ",
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = member.memberName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                if (member.mobile.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "📞 ${member.mobile}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (village.isNotBlank()) {
                    Text(
                        text = village,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (qrBitmap != null) {
                                IntentUtils.shareMemberQrPass(
                                    context = context,
                                    mandirName = mandirName,
                                    memberName = member.memberName,
                                    mobile = member.mobile,
                                    village = village,
                                    qrBitmap = qrBitmap
                                )
                            }
                        },
                        enabled = qrBitmap != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("qr_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("શેર કરો")
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("બંધ કરો")
                    }
                }
            }
        }
    }
}

@Composable
fun UpiQrPaymentDialog(
    payeeName: String,
    upiId: String,
    amount: Double,
    note: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uri = remember(upiId, payeeName, amount, note) {
        QrUtils.buildUpiUri(upiId, payeeName, amount, note)
    }
    val qrBitmap = remember(uri) { QrUtils.generateQrBitmap(uri, 512) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "UPI QR કોડ પેમેન્ટ",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$payeeName • $upiId",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "UPI QR કોડ",
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "રકમ: ₹${amount.toInt()}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { IntentUtils.openUpiPayment(context, uri) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_upi_app_button")
                ) {
                    Text("UPI એપથી પેમેન્ટ કરો")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("બંધ કરો")
                }
            }
        }
    }
}

@Composable
internal fun rememberDisplayRotation(): Int {
    val context = LocalContext.current
    val displayManager = remember(context) {
        context.getSystemService(DisplayManager::class.java)
    }
    fun currentRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    var rotation by remember { mutableIntStateOf(currentRotation()) }

    DisposableEffect(displayManager) {
        if (displayManager == null) return@DisposableEffect onDispose {}
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) rotation = currentRotation()
            }

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) rotation = currentRotation()
            }
        }
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            displayManager.unregisterDisplayListener(listener)
        }
    }
    return rotation
}

internal suspend fun awaitCameraProvider(context: Context): ProcessCameraProvider {
    val future = ProcessCameraProvider.getInstance(context)
    return suspendCancellableCoroutine { cont ->
        future.addListener(
            {
                try {
                    if (cont.isActive) cont.resume(future.get())
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }
}

private fun extractAndRotateLuminance(
    imageProxy: ImageProxy,
    rotationDegrees: Int
): Triple<ByteArray, Int, Int>? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val width = imageProxy.width
    val height = imageProxy.height
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride

    val yBytes = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width) {
        buffer.rewind()
        buffer.get(yBytes, 0, minOf(buffer.remaining(), yBytes.size))
    } else {
        val limit = buffer.limit()
        for (row in 0 until height) {
            val rowStart = row * rowStride
            for (col in 0 until width) {
                val index = rowStart + col * pixelStride
                if (index < limit) {
                    yBytes[row * width + col] = buffer.get(index)
                }
            }
        }
    }

    val normalized = ((rotationDegrees % 360) + 360) % 360
    return when (normalized) {
        90 -> {
            val out = ByteArray(width * height)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    out[x * height + (height - 1 - y)] = yBytes[y * width + x]
                }
            }
            Triple(out, height, width)
        }
        180 -> {
            val out = ByteArray(width * height)
            val total = width * height
            for (i in 0 until total) {
                out[total - 1 - i] = yBytes[i]
            }
            Triple(out, width, height)
        }
        270 -> {
            val out = ByteArray(width * height)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    out[(width - 1 - x) * height + y] = yBytes[y * width + x]
                }
            }
            Triple(out, height, width)
        }
        else -> Triple(yBytes, width, height)
    }
}

@Composable
fun QrScannerDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val displayRotation = rememberDisplayRotation()
    var manualCode by remember { mutableStateOf("") }
    var useFrontCamera by remember { mutableStateOf(false) }
    var manualQuarterTurns by remember { mutableIntStateOf(0) }
    val currentManualTurns by rememberUpdatedState(manualQuarterTurns)
    var cameraNote by remember { mutableStateOf<String?>(null) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "QR કોડ સ્કેન કરો",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "બંધ કરો")
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (hasPermission) {
                    val scanned = remember { AtomicBoolean(false) }
                    val executor = remember { Executors.newSingleThreadExecutor() }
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
                                cameraProvider.hasCamera(desiredSelector) -> {
                                    cameraNote = null
                                    desiredSelector
                                }
                                cameraProvider.hasCamera(fallbackSelector) -> {
                                    cameraNote = "આ ડિવાઇસમાં માત્ર એક જ કેમેરો ઉપલબ્ધ છે."
                                    fallbackSelector
                                }
                                else -> {
                                    cameraNote = "કોઈ કેમેરો મળ્યો નથી."
                                    return@LaunchedEffect
                                }
                            }

                            val preview = Preview.Builder()
                                .setTargetRotation(displayRotation)
                                .build()
                                .also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                            val analyzer = ImageAnalysis.Builder()
                                .setTargetRotation(displayRotation)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            val reader = MultiFormatReader()
                            analyzer.setAnalyzer(executor) { imageProxy ->
                                try {
                                    if (scanned.get()) return@setAnalyzer
                                    val totalRotation =
                                        (imageProxy.imageInfo.rotationDegrees + currentManualTurns * 90) % 360
                                    val rotated = extractAndRotateLuminance(imageProxy, totalRotation)
                                        ?: return@setAnalyzer
                                    val (bytes, w, h) = rotated
                                    val source = PlanarYUVLuminanceSource(
                                        bytes,
                                        w,
                                        h,
                                        0,
                                        0,
                                        w,
                                        h,
                                        false
                                    )
                                    val bitmap = BinaryBitmap(HybridBinarizer(source))
                                    val result = runCatching { reader.decodeWithState(bitmap) }.getOrNull()
                                    reader.reset()
                                    if (result != null && scanned.compareAndSet(false, true)) {
                                        val parsed = QrUtils.parseMemberQrPayload(result.text)
                                        previewView.post {
                                            onResult(parsed)
                                        }
                                    }
                                } catch (_: Exception) {
                                } finally {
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
                            Log.w("QrScannerDialog", "Camera bind failed: ${e.message}")
                            cameraNote = "કેમેરો ચાલુ થઈ શક્યો નથી."
                        }
                    }

                    LaunchedEffect(displayRotation, boundPreview, boundAnalyzer) {
                        boundPreview?.targetRotation = displayRotation
                        boundAnalyzer?.targetRotation = displayRotation
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { boundProvider?.unbindAll() }
                            executor.shutdown()
                        }
                    }

                    val isQuarterTurn = manualQuarterTurns % 2 == 1
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color.Black),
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
                                    modifier = Modifier.testTag("qr_rotate_camera_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Rotate90DegreesCw,
                                        contentDescription = "કેમેરો 90° ફેરવો"
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                IconButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    modifier = Modifier.testTag("qr_switch_camera_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Cameraswitch,
                                        contentDescription = "કેમેરા બદલો"
                                    )
                                }
                            }
                        }
                    }

                    if (cameraNote != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = cameraNote.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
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
                                text = "QR સ્કેન કરવા માટે કેમેરાની પરવાનગી આપો.",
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

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text("અથવા RM ID / મોબાઇલ લખો") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (manualCode.isNotBlank()) {
                            onResult(QrUtils.parseMemberQrPayload(manualCode))
                        }
                    },
                    enabled = manualCode.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("શોધો")
                }
            }
        }
    }
}
