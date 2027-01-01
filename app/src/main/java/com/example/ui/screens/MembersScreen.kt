package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.LocationLevel
import com.example.data.local.StateLocationEntity
import com.example.data.model.DisplayMember
import com.example.data.model.GENDER_OPTIONS
import com.example.data.model.MemberRecord
import com.example.data.model.YES_NO_OPTIONS
import com.example.data.model.normalizeGenderValue
import com.example.data.model.normalizeMobile
import com.example.data.model.normalizeYesNoValue
import com.example.data.remote.DrivePhotoLinkItem
import com.example.data.remote.GoogleSheetSyncService
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FaceSearchDialog
import com.example.ui.components.LocalSheetWebhookUrl
import com.example.ui.components.MemberQrPassDialog
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SearchWithScanRow
import com.example.util.FaceRecognitionHelper
import com.example.util.IntentUtils
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun formatMemberDobUtc(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(millis))
}

private fun parseMemberDobUtcMillis(dateStr: String): Long? {
    val trimmed = dateStr.trim()
    if (trimmed.isEmpty()) return null
    return runCatching {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.isLenient = false
        sdf.parse(trimmed)?.time
    }.getOrNull()
}

private fun calculateMemberAge(dateStr: String): Int? {
    val millis = parseMemberDobUtcMillis(dateStr) ?: return null
    val dob = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
    val todayMonth = today.get(Calendar.MONTH)
    val dobMonth = dob.get(Calendar.MONTH)
    if (todayMonth < dobMonth || (todayMonth == dobMonth && today.get(Calendar.DAY_OF_MONTH) < dob.get(Calendar.DAY_OF_MONTH))) {
        age--
    }
    return age.coerceIn(0, 130)
}

@Composable
fun MembersScreen(
    members: List<DisplayMember>,
    stateLocations: List<StateLocationEntity> = emptyList(),
    mandirName: String,
    isEditorMode: Boolean,
    isBusyTool: Boolean = false,
    initialEditMember: DisplayMember? = null,
    drivePhotoItems: List<DrivePhotoLinkItem> = emptyList(),
    unmatchedDrivePhotos: List<DrivePhotoLinkItem> = emptyList(),
    lastPhotoLinkSummary: String? = null,
    showDriveLinkerDialog: Boolean = false,
    onOpenDriveLinker: () -> Unit = {},
    onDismissDriveLinker: () -> Unit = {},
    onLinkSingleDrivePhoto: (DrivePhotoLinkItem, DisplayMember) -> Unit = { _, _ -> },
    onClearInitialEdit: () -> Unit = {},
    onSaveMember: (MemberRecord) -> Unit,
    onUpdatePhoto: (DisplayMember, String, String?) -> Unit = { _, _, _ -> },
    onSyncStateTab: () -> Unit = {},
    onLinkPhotosTab: (Boolean) -> Unit = {},
    onMigrateFamilyToMembers: () -> Unit = {},
    onAddLocationOption: (LocationLevel, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onRenameLocationOption: (LocationLevel, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteLocationOption: (LocationLevel, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onOpenFamilyForMember: (DisplayMember) -> Unit
) {
    val context = LocalContext.current
    val webhookUrl = LocalSheetWebhookUrl.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf("બધા") }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<DisplayMember?>(null) }
    var photoDialogMember by remember { mutableStateOf<DisplayMember?>(null) }
    var driveTargetMember by remember { mutableStateOf<DisplayMember?>(null) }
    var qrMember by remember { mutableStateOf<DisplayMember?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var showFaceScanner by remember { mutableStateOf(false) }

    LaunchedEffect(initialEditMember) {
        if (initialEditMember != null) {
            editingMember = initialEditMember
            showFormDialog = true
            onClearInitialEdit()
        }
    }

    val topCities by remember(members) {
        derivedStateOf {
            listOf("બધા") + members
                .mapNotNull { it.village.ifBlank { it.city }.trim().takeIf { c -> c.isNotEmpty() } }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(8)
                .map { it.key }
        }
    }

    val filteredMembers by remember(members, searchQuery, selectedCity) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val qDigits = normalizeMobile(searchQuery)
            members.asSequence().filter { m ->
                val place = m.village.ifBlank { m.city }
                val cityOk = selectedCity == "બધા" || place.equals(selectedCity, ignoreCase = true)
                if (!cityOk) return@filter false
                if (q.isEmpty()) return@filter true
                m.rmId.lowercase().contains(q) ||
                    m.memberName.lowercase().contains(q) ||
                    m.city.lowercase().contains(q) ||
                    m.village.lowercase().contains(q) ||
                    m.taluka.lowercase().contains(q) ||
                    m.district.lowercase().contains(q) ||
                    m.state.lowercase().contains(q) ||
                    m.nativeVillage.lowercase().contains(q) ||
                    (qDigits.isNotEmpty() && normalizeMobile(m.mobile).contains(qDigits))
            }.take(120).toList()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMember = null
                    showFormDialog = true
                },
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "નવો સભ્ય ઉમેરો")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            SearchWithScanRow(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                label = "સભ્ય શોધો (${members.size})",
                placeholder = "નામ, મોબાઇલ, ગામ",
                onFaceScanClick = { showFaceScanner = true },
                onQrScanClick = { showScanner = true },
                faceContentDescription = "ફેસ સ્કેનથી સભ્ય શોધો",
                qrContentDescription = "QR સ્કેન",
                searchTestTag = "members_search_input",
                faceTestTag = "members_face_scan_button",
                qrTestTag = "members_qr_scan_button"
            )

            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(topCities) { city ->
                    FilterChip(
                        selected = selectedCity == city,
                        onClick = { selectedCity = city },
                        label = { Text(city, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            if (filteredMembers.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                EmptyStateView(
                    icon = Icons.Rounded.Groups,
                    title = "કોઈ સભ્ય મળ્યો નથી",
                    subtitle = "બીજો મોબાઇલ નંબર/નામ શોધો અથવા + બટનથી નવો સભ્ય ઉમેરો."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp)
                ) {
                    items(filteredMembers, key = { it.rmId }) { member ->
                        MemberItemCard(
                            member = member,
                            isEditorMode = isEditorMode,
                            onPhotoClick = { photoDialogMember = member },
                            onEdit = {
                                editingMember = member
                                showFormDialog = true
                            },
                            onShowQr = { qrMember = member },
                            onCall = { IntentUtils.openDialer(context, member.mobile) },
                            onSms = {
                                IntentUtils.openSmsNotification(
                                    context,
                                    member.mobile,
                                    "જય શ્રી સ્વામિનારાયણ ${member.memberName}, $mandirName તરફથી શુભેચ્છા."
                                )
                            },
                            onOpenFamily = { onOpenFamilyForMember(member) },
                            onSoftDelete = {
                                onSaveMember(
                                    MemberRecord(
                                        rmId = member.rmId,
                                        memberName = member.memberName,
                                        mobile = member.mobile,
                                        city = member.city,
                                        birthDate = member.birthDate.ifBlank { null },
                                        gender = member.gender.ifBlank { null },
                                        addressLine = member.addressLine.ifBlank { null },
                                        village = member.village.ifBlank { null },
                                        taluka = member.taluka.ifBlank { null },
                                        district = member.district.ifBlank { null },
                                        state = member.state.ifBlank { null },
                                        country = member.country.ifBlank { null },
                                        area = member.area.ifBlank { null },
                                        pincode = member.pincode.ifBlank { null },
                                        education = member.education.ifBlank { null },
                                        occupation = member.occupation.ifBlank { null },
                                        nativeVillage = member.nativeVillage.ifBlank { null },
                                        vanthaliAlumni = member.vanthaliAlumni.ifBlank { null },
                                        satsangi = member.satsangi.ifBlank { null },
                                        email = member.email.ifBlank { null },
                                        photoPath = member.photoPath,
                                        notes = member.notes.ifBlank { null },
                                        deletedFlag = true,
                                        source = member.source
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        MemberFormDialog(
            initial = editingMember,
            stateLocations = stateLocations,
            isSyncingState = isBusyTool,
            onSyncStateTab = onSyncStateTab,
            onAddLocationOption = onAddLocationOption,
            onRenameLocationOption = onRenameLocationOption,
            onDeleteLocationOption = onDeleteLocationOption,
            suggestedRmId = if (editingMember == null) "RM-${System.currentTimeMillis() % 100000}" else editingMember!!.rmId,
            onDismiss = { showFormDialog = false },
            onSave = { rec ->
                onSaveMember(rec)
                showFormDialog = false
            }
        )
    }

    photoDialogMember?.let { pm ->
        MemberPhotoManagerDialog(
            member = pm,
            hasWebhook = webhookUrl.isNotBlank(),
            onDismiss = { photoDialogMember = null },
            onPickFromDrive = {
                photoDialogMember = null
                driveTargetMember = pm
                if (drivePhotoItems.isEmpty()) {
                    onLinkPhotosTab(true)
                } else {
                    onOpenDriveLinker()
                }
            },
            onUpdatePhoto = { newPath, oldUrlToDelete ->
                onUpdatePhoto(pm, newPath, oldUrlToDelete)
                photoDialogMember = null
            }
        )
    }

    if (showDriveLinkerDialog) {
        DrivePhotoLinkerDialog(
            allDrivePhotos = drivePhotoItems,
            unmatchedPhotos = unmatchedDrivePhotos,
            members = members,
            summaryText = lastPhotoLinkSummary,
            targetMember = driveTargetMember,
            isRefreshing = isBusyTool,
            onRefreshDrive = { onLinkPhotosTab(true) },
            onClearTargetMember = { driveTargetMember = null },
            onLinkPhotoToMember = { photo, member ->
                onLinkSingleDrivePhoto(photo, member)
                if (driveTargetMember?.rmId == member.rmId) {
                    driveTargetMember = null
                    onDismissDriveLinker()
                }
            },
            onDismiss = {
                driveTargetMember = null
                onDismissDriveLinker()
            }
        )
    }

    if (qrMember != null) {
        MemberQrPassDialog(
            member = qrMember!!,
            mandirName = mandirName,
            onDismiss = { qrMember = null }
        )
    }

    if (showScanner) {
        QrScannerDialog(
            onResult = { code ->
                searchQuery = code
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showFaceScanner) {
        FaceSearchDialog(
            members = members,
            onMemberSelected = { matched ->
                searchQuery = matched.rmId
                selectedCity = "બધા"
                showFaceScanner = false
            },
            onDismiss = { showFaceScanner = false }
        )
    }
}

@Composable
private fun MemberItemCard(
    member: DisplayMember,
    isEditorMode: Boolean,
    onPhotoClick: () -> Unit,
    onEdit: () -> Unit,
    onShowQr: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onOpenFamily: () -> Unit,
    onSoftDelete: () -> Unit
) {
    val village = remember(member.village, member.city) {
        member.village.ifBlank { member.city }.trim()
    }
    val metaLine = remember(member.mobile, village, member.gender) {
        buildList {
            if (member.mobile.isNotBlank()) add(member.mobile.trim())
            if (village.isNotBlank()) add(village)
            if (member.gender.isNotBlank()) add(member.gender.trim())
        }.joinToString(" • ")
    }

    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val imageModel = remember(member.photoPath) {
                    FaceRecognitionHelper.resolveImageModel(member.photoPath)
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable { onPhotoClick() }
                        .testTag("member_photo_avatar_${member.rmId}")
                ) {
                    if (imageModel != null) {
                        AsyncImage(
                            model = imageModel,
                            contentDescription = "${member.memberName} - ફોટો બદલો/ડિલીટ કરો",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = "ફોટો ઉમેરો",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(16.dp)
                            .align(Alignment.BottomEnd)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        text = member.memberName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (metaLine.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onCall) {
                        Icon(
                            Icons.Rounded.Call,
                            contentDescription = "કોલ કરો",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onSms) {
                        Icon(
                            Icons.Rounded.Sms,
                            contentDescription = "SMS કરો",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onShowQr) {
                        Icon(
                            Icons.Rounded.QrCode2,
                            contentDescription = "QR પાસ",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onOpenFamily) {
                        Icon(
                            Icons.Rounded.FamilyRestroom,
                            contentDescription = "પરિવાર",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onPhotoClick) {
                        Icon(
                            Icons.Rounded.PhotoCamera,
                            contentDescription = "ફોટો એડ/એડિટ/ડિલીટ",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "એડિટ કરો",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (member.hasFirestoreOverride) {
                        IconButton(onClick = onSoftDelete) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "દૂર કરો",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberPhotoManagerDialog(
    member: DisplayMember,
    hasWebhook: Boolean = false,
    onPickFromDrive: () -> Unit = {},
    onDismiss: () -> Unit,
    onUpdatePhoto: (newPath: String, oldUrlToDelete: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webhookUrl = LocalSheetWebhookUrl.current
    var currentPath by remember(member.photoPath) { mutableStateOf(member.photoPath) }
    var isUploading by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }

    suspend fun handleUri(uri: Uri) {
        isUploading = true
        isError = false
        statusText = "ફોટો સેવ થઈ રહ્યો છે..."
        val persisted = FaceRecognitionHelper.saveMemberPhotoLocally(context, uri, member.rmId)
        val localPath = persisted ?: uri.toString()
        currentPath = localPath
        if (persisted != null && webhookUrl.isNotBlank()) {
            statusText = "Google Drive માં અપલોડ થઈ રહ્યું છે..."
            val uploadRes = GoogleSheetSyncService.uploadPhotoToDrive(
                webhookUrl = webhookUrl,
                imageFile = File(persisted),
                fileName = "RM_${member.rmId}_${System.currentTimeMillis()}.jpg",
                subFolder = "Members"
            )
            uploadRes.onSuccess { res ->
                currentPath = res.directUrl
                statusText = "Google Drive માં અપલોડ થયો ✓"
                isError = false
                onUpdatePhoto(res.directUrl, null)
            }.onFailure { err ->
                isError = true
                statusText = "ફોનમાં સેવ થયો ✓\nDrive ભૂલ: ${err.message.orEmpty()}"
                onUpdatePhoto(localPath, null)
            }
        } else {
            onUpdatePhoto(localPath, null)
        }
        isUploading = false
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) scope.launch { handleUri(uri) } }

    val takePicture = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val u = pendingUri
        val f = pendingFile
        pendingUri = null
        pendingFile = null
        if (ok && u != null) {
            scope.launch {
                handleUri(u)
                runCatching { f?.delete() }
            }
        } else {
            runCatching { f?.delete() }
        }
    }

    fun launchCam() {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File(dir, "member_photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            pendingFile = tempFile
            pendingUri = uri
            takePicture.launch(uri)
        }.onFailure {
            Toast.makeText(context, "કેમેરો ખોલી શકાયો નથી.", Toast.LENGTH_SHORT).show()
        }
    }

    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCam() else Toast.makeText(context, "કેમેરાની પરવાનગી જરૂરી છે.", Toast.LENGTH_SHORT).show()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${member.memberName} નો ફોટો",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val model = remember(currentPath) { FaceRecognitionHelper.resolveImageModel(currentPath) }
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = member.memberName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(160.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(64.dp))
                    }
                }

                if (!statusText.isNullOrBlank()) {
                    Text(
                        text = statusText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCam() else camPerm.launch(Manifest.permission.CAMERA)
                        },
                        enabled = !isUploading,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ફોટો પાડો")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isUploading,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ગેલેરી")
                    }
                }
                if (hasWebhook) {
                    OutlinedButton(
                        onClick = onPickFromDrive,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("member_photo_pick_drive_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Drive ફોલ્ડરમાંથી પસંદ કરો")
                    }
                }
                if (currentPath.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val oldUrl = currentPath
                            currentPath = ""
                            onUpdatePhoto("", oldUrl)
                        },
                        enabled = !isUploading,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("member_photo_delete_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ફોટો ડિલીટ કરો")
                    }
                }
                TextButton(onClick = onDismiss) { Text("બંધ કરો") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberFormDialog(
    initial: DisplayMember?,
    stateLocations: List<StateLocationEntity>,
    isSyncingState: Boolean,
    onSyncStateTab: () -> Unit,
    onAddLocationOption: (LocationLevel, String, String, String, String, String) -> Unit,
    onRenameLocationOption: (LocationLevel, String, String, String, String, String, String) -> Unit,
    onDeleteLocationOption: (LocationLevel, String, String, String, String, String) -> Unit,
    suggestedRmId: String,
    onDismiss: () -> Unit,
    onSave: (MemberRecord) -> Unit
) {
    var rmId by remember { mutableStateOf(initial?.rmId ?: suggestedRmId) }
    var name by remember { mutableStateOf(initial?.memberName.orEmpty()) }
    var photoPath by remember { mutableStateOf(initial?.photoPath.orEmpty()) }
    var birthDate by remember { mutableStateOf(initial?.birthDate.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var gender by remember { mutableStateOf(normalizeGenderValue(initial?.gender)) }
    var mobile by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var addressLine by remember { mutableStateOf(initial?.addressLine.orEmpty()) }

    // Cascading fields (9-13 from State tab)
    var country by remember { mutableStateOf(initial?.country?.ifBlank { "ભારત" } ?: "ભારત") }
    var state by remember { mutableStateOf(initial?.state.orEmpty()) }
    var district by remember { mutableStateOf(initial?.district.orEmpty()) }
    var taluka by remember { mutableStateOf(initial?.taluka.orEmpty()) }
    var village by remember { mutableStateOf(initial?.village?.ifBlank { initial.city }.orEmpty()) }

    var education by remember { mutableStateOf(initial?.education.orEmpty()) }
    var occupation by remember { mutableStateOf(initial?.occupation.orEmpty()) }
    var nativeVillage by remember { mutableStateOf(initial?.nativeVillage.orEmpty()) }
    var vanthaliAlumni by remember { mutableStateOf(normalizeYesNoValue(initial?.vanthaliAlumni)) }
    var satsangi by remember { mutableStateOf(normalizeYesNoValue(initial?.satsangi)) }

    var pendingAddLevel by remember { mutableStateOf<LocationLevel?>(null) }
    var pendingEditLocation by remember { mutableStateOf<Pair<LocationLevel, String>?>(null) }
    var pendingDeleteLocation by remember { mutableStateOf<Pair<LocationLevel, String>?>(null) }
    var locationDialogInput by remember { mutableStateOf("") }

    val computedAge by remember(birthDate) {
        derivedStateOf { calculateMemberAge(birthDate) }
    }

    // Derived cascading dropdown lists from Google Sheet 'State' tab
    val countryOptions by remember(stateLocations) {
        derivedStateOf {
            stateLocations.map { it.country.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
    }
    val stateOptions by remember(stateLocations, country) {
        derivedStateOf {
            val base = if (country.isBlank()) stateLocations
            else stateLocations.filter { it.country.equals(country, ignoreCase = true) }.ifEmpty { stateLocations }
            base.map { it.state.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
    }
    val districtOptions by remember(stateLocations, state) {
        derivedStateOf {
            if (state.isBlank()) emptyList()
            else stateLocations
                .filter { it.state.equals(state, ignoreCase = true) }
                .map { it.district.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
        }
    }
    val talukaOptions by remember(stateLocations, state, district) {
        derivedStateOf {
            if (district.isBlank()) emptyList()
            else stateLocations
                .filter {
                    (state.isBlank() || it.state.equals(state, ignoreCase = true)) &&
                        it.district.equals(district, ignoreCase = true)
                }
                .map { it.taluka.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
        }
    }
    val villageOptions by remember(stateLocations, state, district, taluka) {
        derivedStateOf {
            if (taluka.isBlank()) emptyList()
            else stateLocations
                .filter {
                    (state.isBlank() || it.state.equals(state, ignoreCase = true)) &&
                        (district.isBlank() || it.district.equals(district, ignoreCase = true)) &&
                        it.taluka.equals(taluka, ignoreCase = true)
                }
                .map { it.village.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webhookUrl = LocalSheetWebhookUrl.current
    var isSavingPhoto by remember { mutableStateOf(false) }
    var photoUploadNote by remember { mutableStateOf<String?>(null) }
    var photoUploadFailed by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    suspend fun persistAndUploadPhoto(uri: Uri) {
        isSavingPhoto = true
        photoUploadFailed = false
        photoUploadNote = "ફોટો સેવ થઈ રહ્યો છે..."
        val safeRm = rmId.ifBlank { suggestedRmId }
        val persisted = FaceRecognitionHelper.saveMemberPhotoLocally(context, uri, safeRm)
        photoPath = persisted ?: uri.toString()
        if (persisted != null && webhookUrl.isNotBlank()) {
            photoUploadNote = "Google Drive માં અપલોડ થઈ રહ્યું છે..."
            val uploadRes = GoogleSheetSyncService.uploadPhotoToDrive(
                webhookUrl = webhookUrl,
                imageFile = File(persisted),
                fileName = "RM_${safeRm}_${System.currentTimeMillis()}.jpg",
                subFolder = "Members"
            )
            uploadRes.onSuccess { res ->
                photoPath = res.directUrl
                photoUploadFailed = false
                photoUploadNote = "Google Drive (SGV_Mandir_Photos/Members) માં સેવ થયો ✓"
                Toast.makeText(context, "ફોટો Google Drive માં અપલોડ થયો ✓", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                photoUploadFailed = true
                photoUploadNote = "ફોનમાં સેવ થયો ✓\nDrive ભૂલ: ${err.message.orEmpty()}"
            }
        } else {
            photoUploadNote = if (webhookUrl.isBlank()) {
                "ફોનમાં સેવ થયો ✓ (Drive માટે Admin માં Webhook URL ઉમેરો)"
            } else {
                "ફોનમાં સેવ થયો ✓"
            }
        }
        isSavingPhoto = false
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> if (uri != null) scope.launch { persistAndUploadPhoto(uri) } }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val capturedUri = pendingCameraUri
        val capturedFile = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (success && capturedUri != null) {
            scope.launch {
                persistAndUploadPhoto(capturedUri)
                runCatching { capturedFile?.delete() }
            }
        } else {
            runCatching { capturedFile?.delete() }
        }
    }

    fun launchCameraCapture() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File(dir, "member_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            pendingCameraFile = tempFile
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCameraFile = null
            pendingCameraUri = null
            Toast.makeText(context, "કેમેરો ખોલી શકાયો નથી.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) launchCameraCapture()
        else Toast.makeText(context, "ફોટો પાડવા માટે કેમેરાની પરવાનગી જરૂરી છે.", Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial == null) "રજીસ્ટર સભ્ય ફોર્મ" else "રજીસ્ટર સભ્ય એડિટ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = rmId,
                    onValueChange = { if (initial == null) rmId = it },
                    label = { Text("RM ID *") },
                    enabled = initial == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 1 - રજીસ્ટર સભ્ય નામ
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("1. રજીસ્ટર સભ્ય નામ *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_form_name")
                )

                // 2 - સભ્યનો ફોટો
                Text(
                    text = "2. સભ્યનો ફોટો (કેમેરા / ગેલેરી / ડિલીટ)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                val previewModel = remember(photoPath) { FaceRecognitionHelper.resolveImageModel(photoPath) }
                if (previewModel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "સભ્યનો ફોટો",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape)
                        )
                        Text(
                            text = photoUploadNote ?: if (isSavingPhoto) "ફોટો સેવ થઈ રહ્યો છે..." else "ફોટો સેવ થયેલ ✓",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (photoUploadFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                photoPath = ""
                                photoUploadNote = "સેવ કરતા ફોટો દૂર થઈ જશે"
                                photoUploadFailed = false
                            },
                            modifier = Modifier.testTag("member_clear_photo_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "ફોટો ડિલીટ કરો", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                } else if (!photoUploadNote.isNullOrBlank()) {
                    Text(
                        text = photoUploadNote.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = !isSavingPhoto,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("member_take_photo_button")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ફોટો પાડો")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isSavingPhoto,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("member_pick_photo_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ગેલેરી")
                    }
                }

                // 3 - જન્મ તારીખ
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("3. જન્મ તારીખ") },
                        placeholder = { Text("dd/MM/yyyy પસંદ કરો") },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                        supportingText = computedAge?.let { a -> { Text("અંદાજિત ઉંમર: $a વર્ષ") } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_birthdate_input")
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showDatePicker = true })
                    if (birthDate.isNotBlank()) {
                        IconButton(
                            onClick = { birthDate = "" },
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "જન્મ તારીખ સાફ કરો")
                        }
                    }
                }

                // 4 - લીંગ
                MemberRadioOptionRow(
                    label = "4. લીંગ (કોઈપણ એક પસંદ કરો)",
                    options = GENDER_OPTIONS,
                    selected = gender,
                    onSelect = { gender = it },
                    testTagPrefix = "member_gender"
                )

                // 5 - મોબાઇલ નંબર
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("5. મોબાઇલ નંબર") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_form_mobile")
                )

                // 8 - સરનામુ
                OutlinedTextField(
                    value = addressLine,
                    onValueChange = { addressLine = it },
                    label = { Text("8. સરનામુ (હાલ જયાં રહેતા હોય તે)") },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "9–13. સરનામું ડ્રોપડાઉન (State ટેબ)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (webhookUrl.isNotBlank()) {
                        TextButton(onClick = onSyncStateTab, enabled = !isSyncingState) {
                            Text(if (isSyncingState) "સિંક..." else "State સિંક (${stateLocations.size})")
                        }
                    }
                }

                // 13 -> 12 -> 11 -> 10 -> 9 cascading dropdowns
                CascadingLocationDropdownField(
                    label = "13. દેશ (Country)",
                    level = LocationLevel.COUNTRY,
                    value = country,
                    options = countryOptions,
                    onValueChange = { newVal ->
                        if (!newVal.equals(country, ignoreCase = true)) {
                            country = newVal
                            state = ""
                            district = ""
                            taluka = ""
                            village = ""
                        }
                    },
                    onAddRequest = {
                        locationDialogInput = ""
                        pendingAddLevel = LocationLevel.COUNTRY
                    },
                    onEditRequest = { opt ->
                        locationDialogInput = opt
                        pendingEditLocation = LocationLevel.COUNTRY to opt
                    },
                    onDeleteRequest = { opt ->
                        pendingDeleteLocation = LocationLevel.COUNTRY to opt
                    },
                    testTag = "member_country_dropdown"
                )
                CascadingLocationDropdownField(
                    label = "12. રાજય (State)",
                    level = LocationLevel.STATE,
                    value = state,
                    options = stateOptions,
                    onValueChange = { newVal ->
                        if (!newVal.equals(state, ignoreCase = true)) {
                            state = newVal
                            district = ""
                            taluka = ""
                            village = ""
                        }
                    },
                    onAddRequest = {
                        locationDialogInput = ""
                        pendingAddLevel = LocationLevel.STATE
                    },
                    onEditRequest = { opt ->
                        locationDialogInput = opt
                        pendingEditLocation = LocationLevel.STATE to opt
                    },
                    onDeleteRequest = { opt ->
                        pendingDeleteLocation = LocationLevel.STATE to opt
                    },
                    testTag = "member_state_dropdown"
                )
                CascadingLocationDropdownField(
                    label = "11. જીલ્લો (District)",
                    level = LocationLevel.DISTRICT,
                    value = district,
                    options = districtOptions,
                    onValueChange = { newVal ->
                        if (!newVal.equals(district, ignoreCase = true)) {
                            district = newVal
                            taluka = ""
                            village = ""
                        }
                    },
                    onAddRequest = {
                        locationDialogInput = ""
                        pendingAddLevel = LocationLevel.DISTRICT
                    },
                    onEditRequest = { opt ->
                        locationDialogInput = opt
                        pendingEditLocation = LocationLevel.DISTRICT to opt
                    },
                    onDeleteRequest = { opt ->
                        pendingDeleteLocation = LocationLevel.DISTRICT to opt
                    },
                    placeholder = if (state.isBlank()) "પહેલા રાજ્ય પસંદ કરો" else "જીલ્લો પસંદ કરો",
                    testTag = "member_district_dropdown"
                )
                CascadingLocationDropdownField(
                    label = "10. તાલુકો (Taluka)",
                    level = LocationLevel.TALUKA,
                    value = taluka,
                    options = talukaOptions,
                    onValueChange = { newVal ->
                        if (!newVal.equals(taluka, ignoreCase = true)) {
                            taluka = newVal
                            village = ""
                        }
                    },
                    onAddRequest = {
                        locationDialogInput = ""
                        pendingAddLevel = LocationLevel.TALUKA
                    },
                    onEditRequest = { opt ->
                        locationDialogInput = opt
                        pendingEditLocation = LocationLevel.TALUKA to opt
                    },
                    onDeleteRequest = { opt ->
                        pendingDeleteLocation = LocationLevel.TALUKA to opt
                    },
                    placeholder = if (district.isBlank()) "પહેલા જીલ્લો પસંદ કરો" else "તાલુકો પસંદ કરો",
                    testTag = "member_taluka_dropdown"
                )
                CascadingLocationDropdownField(
                    label = "9. ગામ / શહેર (Village)",
                    level = LocationLevel.VILLAGE,
                    value = village,
                    options = villageOptions,
                    onValueChange = { village = it },
                    onAddRequest = {
                        locationDialogInput = ""
                        pendingAddLevel = LocationLevel.VILLAGE
                    },
                    onEditRequest = { opt ->
                        locationDialogInput = opt
                        pendingEditLocation = LocationLevel.VILLAGE to opt
                    },
                    onDeleteRequest = { opt ->
                        pendingDeleteLocation = LocationLevel.VILLAGE to opt
                    },
                    placeholder = if (taluka.isBlank()) "પહેલા તાલુકો પસંદ કરો અથવા લખો" else "ગામ પસંદ કરો",
                    testTag = "member_village_dropdown"
                )

                HorizontalDivider()

                // 14 - અભ્યાસ
                OutlinedTextField(
                    value = education,
                    onValueChange = { education = it },
                    label = { Text("14. અભ્યાસ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_education_input")
                )

                // 15 - વ્યવસાય / નોકરીની વિગત
                OutlinedTextField(
                    value = occupation,
                    onValueChange = { occupation = it },
                    label = { Text("15. વ્યવસાય / નોકરીની વિગત") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_occupation_input")
                )

                // 16 - મુળ વતન
                OutlinedTextField(
                    value = nativeVillage,
                    onValueChange = { nativeVillage = it },
                    label = { Text("16. મુળ વતન") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_native_input")
                )

                // 17 - વંથલી ગુરુકુલના ભુતપુર્વ વિદ્યાર્થી છો ?
                MemberRadioOptionRow(
                    label = "17. વંથલી ગુરુકુલના ભુતપુર્વ વિદ્યાર્થી છો ?",
                    options = YES_NO_OPTIONS,
                    selected = vanthaliAlumni,
                    onSelect = { vanthaliAlumni = it },
                    testTagPrefix = "member_alumni"
                )

                // 18 - સત્સંગી છો ?
                MemberRadioOptionRow(
                    label = "18. સત્સંગી છો ?",
                    options = YES_NO_OPTIONS,
                    selected = satsangi,
                    onSelect = { satsangi = it },
                    testTagPrefix = "member_satsangi"
                )

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("રદ કરો")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                MemberRecord(
                                    rmId = rmId.trim(),
                                    memberName = name.trim(),
                                    mobile = mobile.trim(),
                                    city = village.trim(),
                                    birthDate = birthDate.trim().ifBlank { null },
                                    gender = gender.trim().ifBlank { null },
                                    addressLine = addressLine.trim().ifBlank { null },
                                    village = village.trim().ifBlank { null },
                                    taluka = taluka.trim().ifBlank { null },
                                    district = district.trim().ifBlank { null },
                                    state = state.trim().ifBlank { null },
                                    country = country.trim().ifBlank { null },
                                    area = initial?.area?.ifBlank { null },
                                    pincode = initial?.pincode?.ifBlank { null },
                                    education = education.trim().ifBlank { null },
                                    occupation = occupation.trim().ifBlank { null },
                                    nativeVillage = nativeVillage.trim().ifBlank { null },
                                    vanthaliAlumni = vanthaliAlumni.takeIf { it == "હા" || it == "ના" },
                                    satsangi = satsangi.takeIf { it == "હા" || it == "ના" },
                                    email = initial?.email?.ifBlank { null },
                                    // Explicit string so clearing photo overrides CSV/SHEET photo
                                    photoPath = photoPath.trim(),
                                    notes = initial?.notes?.ifBlank { null },
                                    deletedFlag = false,
                                    source = "APP"
                                )
                            )
                        },
                        enabled = rmId.isNotBlank() && name.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("member_form_save_button")
                    ) {
                        Text("સેવ કરો")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseMemberDobUtcMillis(birthDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { birthDate = formatMemberDobUtc(it) }
                    showDatePicker = false
                }) { Text("પસંદ કરો") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("રદ કરો") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
    pendingAddLevel?.let { level ->
        val parentHint = when (level) {
            LocationLevel.COUNTRY -> null
            LocationLevel.STATE -> "દેશ: ${country.ifBlank { "ભારત" }}"
            LocationLevel.DISTRICT -> "રાજય: ${state.ifBlank { "-" }}"
            LocationLevel.TALUKA -> "જીલ્લો: ${district.ifBlank { "-" }}"
            LocationLevel.VILLAGE -> "તાલુકો: ${taluka.ifBlank { "-" }}"
        }
        AlertDialog(
            onDismissRequest = { pendingAddLevel = null },
            title = { Text("નવું ${level.labelGu} ઉમેરો") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (parentHint != null) {
                        Text(
                            text = parentHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = locationDialogInput,
                        onValueChange = { locationDialogInput = it },
                        label = { Text("${level.labelGu} નું નામ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("location_add_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = locationDialogInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddLocationOption(
                                level,
                                if (level == LocationLevel.COUNTRY) trimmed else country.ifBlank { "ભારત" },
                                if (level == LocationLevel.STATE) trimmed else state,
                                if (level == LocationLevel.DISTRICT) trimmed else district,
                                if (level == LocationLevel.TALUKA) trimmed else taluka,
                                if (level == LocationLevel.VILLAGE) trimmed else ""
                            )
                            when (level) {
                                LocationLevel.COUNTRY -> {
                                    country = trimmed; state = ""; district = ""; taluka = ""; village = ""
                                }
                                LocationLevel.STATE -> {
                                    state = trimmed; district = ""; taluka = ""; village = ""
                                }
                                LocationLevel.DISTRICT -> {
                                    district = trimmed; taluka = ""; village = ""
                                }
                                LocationLevel.TALUKA -> {
                                    taluka = trimmed; village = ""
                                }
                                LocationLevel.VILLAGE -> {
                                    village = trimmed
                                }
                            }
                            pendingAddLevel = null
                        }
                    },
                    enabled = locationDialogInput.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("location_add_confirm_button")
                ) { Text("ઉમેરો") }
            },
            dismissButton = {
                TextButton(onClick = { pendingAddLevel = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("રદ કરો")
                }
            }
        )
    }

    pendingEditLocation?.let { (level, oldVal) ->
        AlertDialog(
            onDismissRequest = { pendingEditLocation = null },
            title = { Text("${level.labelGu} એડિટ કરો") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "આ ફેરફાર સભ્યોના ડેટામાં ઓટોમેટિક અપડેટ થશે.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = locationDialogInput,
                        onValueChange = { locationDialogInput = it },
                        label = { Text("નવું ${level.labelGu} નામ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("location_edit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = locationDialogInput.trim()
                        if (trimmed.isNotEmpty() && trimmed != oldVal) {
                            onRenameLocationOption(level, oldVal, trimmed, country, state, district, taluka)
                            when (level) {
                                LocationLevel.COUNTRY -> if (country.equals(oldVal, ignoreCase = true)) country = trimmed
                                LocationLevel.STATE -> if (state.equals(oldVal, ignoreCase = true)) state = trimmed
                                LocationLevel.DISTRICT -> if (district.equals(oldVal, ignoreCase = true)) district = trimmed
                                LocationLevel.TALUKA -> if (taluka.equals(oldVal, ignoreCase = true)) taluka = trimmed
                                LocationLevel.VILLAGE -> if (village.equals(oldVal, ignoreCase = true)) village = trimmed
                            }
                        }
                        pendingEditLocation = null
                    },
                    enabled = locationDialogInput.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("location_edit_confirm_button")
                ) { Text("અપડેટ કરો") }
            },
            dismissButton = {
                TextButton(onClick = { pendingEditLocation = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("રદ કરો")
                }
            }
        )
    }

    pendingDeleteLocation?.let { (level, oldVal) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLocation = null },
            title = { Text("${level.labelGu} ડિલીટ કરો?") },
            text = {
                Text(
                    "'$oldVal' ડ્રોપડાઉન યાદીમાંથી દૂર થશે અને સભ્યોના ડેટામાં ઓટોમેટિક અપડેટ થશે."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLocationOption(level, oldVal, country, state, district, taluka)
                        when (level) {
                            LocationLevel.COUNTRY -> if (country.equals(oldVal, ignoreCase = true)) {
                                country = ""; state = ""; district = ""; taluka = ""; village = ""
                            }
                            LocationLevel.STATE -> if (state.equals(oldVal, ignoreCase = true)) {
                                state = ""; district = ""; taluka = ""; village = ""
                            }
                            LocationLevel.DISTRICT -> if (district.equals(oldVal, ignoreCase = true)) {
                                district = ""; taluka = ""; village = ""
                            }
                            LocationLevel.TALUKA -> if (taluka.equals(oldVal, ignoreCase = true)) {
                                taluka = ""; village = ""
                            }
                            LocationLevel.VILLAGE -> if (village.equals(oldVal, ignoreCase = true)) {
                                village = ""
                            }
                        }
                        pendingDeleteLocation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("location_delete_confirm_button")
                ) { Text("ડિલીટ કરો") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLocation = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("રદ કરો")
                }
            }
        )
    }
}

@Composable
private fun CascadingLocationDropdownField(
    label: String,
    level: LocationLevel,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    onAddRequest: () -> Unit,
    onEditRequest: (String) -> Unit,
    onDeleteRequest: (String) -> Unit,
    placeholder: String? = null,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    val filteredOptions = remember(options, value) {
        if (value.isBlank()) options.take(60)
        else {
            val matches = options.filter { it.contains(value, ignoreCase = true) }
            if (matches.isEmpty()) options.take(60) else matches.take(60)
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = placeholder?.let { { Text(it) } },
            trailingIcon = {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("${testTag}_toggle")
                ) {
                    Icon(
                        if (expanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                        contentDescription = "ડ્રોપડાઉન ખોલો"
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 260.dp, max = 380.dp)
                .heightIn(max = 320.dp)
        ) {
            filteredOptions.forEach { opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onValueChange(opt)
                            expanded = false
                        }
                        .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            expanded = false
                            onEditRequest(opt)
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "$opt એડિટ કરો",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            expanded = false
                            onDeleteRequest(opt)
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "$opt ડિલીટ કરો",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (filteredOptions.isEmpty()) {
                Text(
                    text = "યાદીમાં કોઈ ${level.labelGu} નથી",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                text = {
                    Text(
                        text = "નવું ${level.labelGu} ઉમેરો",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                onClick = {
                    expanded = false
                    onAddRequest()
                },
                modifier = Modifier.testTag("${testTag}_add_item")
            )
        }
    }
}

@Composable
private fun MemberRadioOptionRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    testTagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { option ->
                val isSelected = selected == option
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onSelect(option) }
                        .testTag("${testTagPrefix}_${option}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = isSelected, onClick = { onSelect(option) })
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrivePhotoLinkerDialog(
    allDrivePhotos: List<DrivePhotoLinkItem>,
    unmatchedPhotos: List<DrivePhotoLinkItem>,
    members: List<DisplayMember>,
    summaryText: String?,
    targetMember: DisplayMember?,
    isRefreshing: Boolean,
    onRefreshDrive: () -> Unit,
    onClearTargetMember: () -> Unit,
    onLinkPhotoToMember: (DrivePhotoLinkItem, DisplayMember) -> Unit,
    onDismiss: () -> Unit
) {
    var showAll by remember(unmatchedPhotos.size, targetMember) {
        mutableStateOf(targetMember != null || unmatchedPhotos.isEmpty())
    }
    var searchQuery by remember { mutableStateOf("") }
    var photoPendingMemberPick by remember { mutableStateOf<DrivePhotoLinkItem?>(null) }

    val displayedPhotos by remember(allDrivePhotos, unmatchedPhotos, showAll, searchQuery) {
        derivedStateOf {
            val base = if (showAll) allDrivePhotos else unmatchedPhotos
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) base
            else base.filter { item ->
                item.fileName.lowercase().contains(q) ||
                    item.rmId.lowercase().contains(q) ||
                    item.memberName.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .heightIn(max = 720.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Drive ફોટા લિંક કરો",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SGV_Mandir_Photos → Members",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshDrive,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("drive_linker_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = "Drive ફરી સ્કેન કરો")
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("drive_linker_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "બંધ કરો")
                    }
                }

                if (!summaryText.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (targetMember != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "પસંદ કરેલ સભ્ય: ${targetMember.memberName} (${targetMember.rmId}) — નીચેથી ફોટો ટેપ કરો",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearTargetMember) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "પસંદગી દૂર કરો",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showAll,
                        onClick = { showAll = false },
                        label = { Text("બાકી (${unmatchedPhotos.size})") },
                        modifier = Modifier.testTag("drive_linker_unmatched_tab")
                    )
                    FilterChip(
                        selected = showAll,
                        onClick = { showAll = true },
                        label = { Text("બધા Drive (${allDrivePhotos.size})") },
                        modifier = Modifier.testTag("drive_linker_all_tab")
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ફાઇલ નામ / RM ID શોધો") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "સાફ કરો")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("drive_linker_search_input")
                )

                if (displayedPhotos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (allDrivePhotos.isEmpty()) {
                                "કોઈ Drive ફોટો લોડ થયો નથી. ઉપર Refresh બટન દબાવો."
                            } else if (!showAll && unmatchedPhotos.isEmpty()) {
                                "બધા Drive ફોટા સભ્યો સાથે લિંક થઈ ગયા છે ✓"
                            } else {
                                "શોધ મુજબ કોઈ ફોટો મળ્યો નથી."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = displayedPhotos,
                            key = { "${it.fileId}_${it.fileName}" }
                        ) { photo ->
                            val imageModel = remember(photo.directUrl) {
                                FaceRecognitionHelper.resolveImageModel(photo.directUrl)
                            }
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (imageModel != null) {
                                            AsyncImage(
                                                model = imageModel,
                                                contentDescription = photo.fileName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Person, contentDescription = null)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = photo.fileName.ifBlank { "Drive Photo" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val hint = listOfNotNull(
                                            photo.rmId.takeIf { it.isNotBlank() }?.let { "RM: $it" },
                                            photo.memberName.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (hint.isNotBlank()) {
                                            Text(
                                                text = hint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (targetMember != null) {
                                                onLinkPhotoToMember(photo, targetMember)
                                            } else {
                                                photoPendingMemberPick = photo
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("drive_linker_pick_${photo.fileId.ifBlank { photo.fileName }}")
                                    ) {
                                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (targetMember != null) "પસંદ" else "લિંક")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    photoPendingMemberPick?.let { chosenPhoto ->
        MemberPickerForPhotoDialog(
            photo = chosenPhoto,
            members = members,
            onSelect = { member ->
                onLinkPhotoToMember(chosenPhoto, member)
                photoPendingMemberPick = null
            },
            onDismiss = { photoPendingMemberPick = null }
        )
    }
}

@Composable
private fun MemberPickerForPhotoDialog(
    photo: DrivePhotoLinkItem,
    members: List<DisplayMember>,
    onSelect: (DisplayMember) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf(photo.rmId.ifBlank { photo.memberName }) }
    var showQr by remember { mutableStateOf(false) }

    val results by remember(members, query) {
        derivedStateOf {
            val q = query.trim().lowercase()
            val qDigits = normalizeMobile(query)
            val list = if (q.isEmpty()) members
            else members.filter { m ->
                m.rmId.lowercase().contains(q) ||
                    m.memberName.lowercase().contains(q) ||
                    m.village.lowercase().contains(q) ||
                    m.city.lowercase().contains(q) ||
                    (qDigits.isNotEmpty() && normalizeMobile(m.mobile).contains(qDigits))
            }
            list.take(50)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val model = remember(photo.directUrl) {
                        FaceRecognitionHelper.resolveImageModel(photo.directUrl)
                    }
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = photo.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("આ ફોટો કયા સભ્યનો છે?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = photo.fileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "બંધ કરો")
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("નામ / RM ID / મોબાઇલ") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("member_picker_search_input")
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showQr = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = "QR સ્કેન",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(results, key = { it.rmId }) { m ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onSelect(m) }
                                .testTag("member_picker_row_${m.rmId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.memberName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    val meta = listOfNotNull(
                                        "RM: ${m.rmId}",
                                        m.mobile.takeIf { it.isNotBlank() },
                                        m.village.ifBlank { m.city }.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Rounded.Link, contentDescription = "લિંક કરો", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQr) {
        QrScannerDialog(
            onResult = { code ->
                query = code
                showQr = false
            },
            onDismiss = { showQr = false }
        )
    }
}

