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
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import com.example.data.model.DisplayMember
import com.example.data.model.FAMILY_RELATION_OPTIONS
import com.example.data.model.FamilyMemberRecord
import com.example.data.model.GENDER_OPTIONS
import com.example.data.model.MemberRecord
import com.example.data.model.ResolvedFamilyMember
import com.example.data.model.YES_NO_OPTIONS
import com.example.data.model.normalizeGenderValue
import com.example.data.model.normalizeYesNoValue
import com.example.data.model.sanitizeFirestoreDocId
import com.example.data.remote.GoogleSheetSyncService
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FaceSearchDialog
import com.example.ui.components.LocalSheetWebhookUrl
import com.example.ui.components.MemberLookupBar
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

private fun formatBirthDateUtc(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(millis))
}

private fun parseBirthDateToUtcMillis(dateStr: String): Long? {
    val trimmed = dateStr.trim()
    if (trimmed.isEmpty()) return null
    return runCatching {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.isLenient = false
        sdf.parse(trimmed)?.time
    }.getOrNull()
}

private fun calculateAgeFromBirthDate(dateStr: String): Int? {
    val millis = parseBirthDateToUtcMillis(dateStr) ?: return null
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
fun FamilyMembersScreen(
    resolvedFamily: List<ResolvedFamilyMember>,
    familyMembers: List<FamilyMemberRecord>,
    allRegMembers: List<DisplayMember> = emptyList(),
    hasWebhook: Boolean = false,
    isBulkImporting: Boolean = false,
    importProgress: Pair<Int, Int>? = null,
    preselectedMember: DisplayMember?,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSave: (FamilyMemberRecord) -> Unit,
    onSaveMember: (MemberRecord) -> Unit = {},
    onDelete: (FamilyMemberRecord) -> Unit,
    onEditRegMember: (DisplayMember) -> Unit = {},
    onMigrateFamilyToMembers: () -> Unit = {},
    onBulkImport: (
        selectedMembers: List<DisplayMember>,
        defaultRelation: String,
        defaultGender: String?,
        defaultEducation: String?,
        defaultOccupation: String?,
        defaultVanthaliAlumni: String?,
        skipExisting: Boolean,
        pushToSheet: Boolean,
        onDone: (Boolean) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onPushSheet: () -> Unit = {},
    onPullSheet: () -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember(preselectedMember) {
        mutableStateOf(preselectedMember?.rmId.orEmpty())
    }
    var showForm by remember(preselectedMember) { mutableStateOf(false) }
    var formHeadOverride by remember { mutableStateOf<DisplayMember?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showFaceScanner by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FamilyMemberRecord?>(null) }
    var pendingDeleteFamilyMember by remember { mutableStateOf<ResolvedFamilyMember?>(null) }

    val filtered by remember(resolvedFamily, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) resolvedFamily
            else resolvedFamily.filter { rf ->
                rf.displayName.lowercase().contains(q) ||
                    rf.displayHeadName.lowercase().contains(q) ||
                    rf.record.rmId.lowercase().contains(q) ||
                    rf.record.memberRmId.orEmpty().lowercase().contains(q) ||
                    rf.record.relation.lowercase().contains(q) ||
                    rf.displayMobile.contains(q) ||
                    rf.displayVillageOrCity.lowercase().contains(q) ||
                    rf.displayDistrict.lowercase().contains(q) ||
                    rf.displayEducation.lowercase().contains(q) ||
                    rf.displayOccupation.lowercase().contains(q)
            }
        }
    }

    val groupedByHead by remember(filtered) {
        derivedStateOf {
            filtered.groupBy { it.record.rmId.trim() }
                .entries
                .sortedBy { it.value.firstOrNull()?.displayHeadName?.lowercase().orEmpty() }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editing = null
                    formHeadOverride = preselectedMember
                    showForm = true
                },
                modifier = Modifier.testTag("add_family_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "પરિવારનો સભ્ય ઉમેરો")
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
                label = "પરિવાર શોધો (${resolvedFamily.size})",
                placeholder = "નામ, મુખ્ય સભ્ય, મોબાઇલ",
                onFaceScanClick = { showFaceScanner = true },
                onQrScanClick = { showScanner = true },
                faceContentDescription = "ફેસ સ્કેનથી પરિવાર શોધો",
                qrContentDescription = "QR સ્કેન",
                searchTestTag = "family_search_input",
                faceTestTag = "family_list_face_scan_button",
                qrTestTag = "family_list_qr_scan_button"
            )

            Spacer(Modifier.height(6.dp))

            if (groupedByHead.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.FamilyRestroom,
                    title = "કોઈ પરિવાર સભ્ય મળ્યો નથી",
                    subtitle = "+ બટન દબાવી મુખ્ય સભ્ય અને પરિવારના સભ્યો જોડો અથવા ઉમેરો."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp)
                ) {
                    items(groupedByHead, key = { it.key }) { (headRmId, groupItems) ->
                        val headName = groupItems.firstOrNull()?.displayHeadName ?: headRmId
                        val headMember = remember(allRegMembers, headRmId) {
                            allRegMembers.firstOrNull { it.rmId.equals(headRmId, ignoreCase = true) }
                        }
                        FamilyGroupCard(
                            headName = headName,
                            members = groupItems,
                            isEditorMode = isEditorMode,
                            onAddMemberToFamily = {
                                editing = null
                                formHeadOverride = headMember ?: DisplayMember(
                                    rmId = headRmId,
                                    memberName = headName,
                                    mobile = groupItems.firstOrNull()?.displayMobile.orEmpty(),
                                    city = groupItems.firstOrNull()?.displayVillageOrCity.orEmpty()
                                )
                                showForm = true
                            },
                            onCall = { mobile -> IntentUtils.openDialer(context, mobile) },
                            onChangeRelation = { rf, newRel ->
                                onSave(rf.record.copy(relation = newRel))
                            },
                            onEditItem = { rf ->
                                if (rf.isLinkedToRegMember && rf.linkedMember != null) {
                                    onEditRegMember(rf.linkedMember)
                                } else {
                                    editing = rf.record
                                    formHeadOverride = headMember
                                    showForm = true
                                }
                            },
                            onDeleteItem = { rf -> pendingDeleteFamilyMember = rf }
                        )
                    }
                }
            }
        }
    }

    if (showForm) {
        FamilyFormDialog(
            initial = editing,
            initialHead = if (editing == null) (formHeadOverride ?: preselectedMember) else null,
            existingFamilyForCheck = familyMembers,
            searchMembers = searchMembers,
            findMemberExact = findMemberExact,
            onDismiss = { showForm = false },
            onSave = { rec ->
                onSave(rec)
                showForm = false
            },
            onSaveNewRegAndLink = { regRec, famRec ->
                onSaveMember(regRec)
                onSave(famRec)
                showForm = false
            }
        )
    }

    if (showImportDialog) {
        ImportRegMembersToFamilyDialog(
            allRegMembers = allRegMembers,
            existingFamily = familyMembers,
            hasWebhook = hasWebhook,
            isImporting = isBulkImporting,
            progress = importProgress,
            onDismiss = { showImportDialog = false },
            onConfirm = { list, rel, gender, edu, occ, alumni, skip, push ->
                onBulkImport(list, rel, gender, edu, occ, alumni, skip, push) { ok ->
                    if (ok) showImportDialog = false
                }
            }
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
            members = allRegMembers,
            onMemberSelected = { matched ->
                searchQuery = matched.rmId
                showFaceScanner = false
            },
            onDismiss = { showFaceScanner = false }
        )
    }

    pendingDeleteFamilyMember?.let { rf ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFamilyMember = null },
            title = { Text("પરિવારમાંથી સભ્ય દૂર કરો?") },
            text = {
                Text("'${rf.displayName}' ફક્ત આ પરિવારમાંથી જ દૂર થશે. મુખ્ય સભ્ય યાદીમાંથી સાવ ડિલીટ નહીં થાય.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(rf.record)
                        pendingDeleteFamilyMember = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_remove_from_family_button")
                ) {
                    Text("દૂર કરો")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteFamilyMember = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("રદ કરો")
                }
            }
        )
    }
}

@Composable
private fun FamilyGroupCard(
    headName: String,
    members: List<ResolvedFamilyMember>,
    isEditorMode: Boolean,
    onAddMemberToFamily: () -> Unit,
    onCall: (String) -> Unit,
    onChangeRelation: (ResolvedFamilyMember, String) -> Unit,
    onEditItem: (ResolvedFamilyMember) -> Unit,
    onDeleteItem: (ResolvedFamilyMember) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "મુખ્ય સભ્ય: $headName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "કુલ સભ્ય: ${members.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = onAddMemberToFamily,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("એડ સભ્ય")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Sort "પોતે" first
            val sortedMembers = remember(members) {
                members.sortedWith(compareBy({ if (it.record.relation == "પોતે") 0 else 1 }, { it.displayName.lowercase() }))
            }

            sortedMembers.forEachIndexed { idx, rf ->
                FamilyLinkedMemberRow(
                    rf = rf,
                    isEditorMode = isEditorMode,
                    onCall = { onCall(rf.displayMobile) },
                    onChangeRelation = { onChangeRelation(rf, it) },
                    onEdit = { onEditItem(rf) },
                    onDelete = { onDeleteItem(rf) }
                )
                if (idx < sortedMembers.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}

@Composable
private fun FamilyLinkedMemberRow(
    rf: ResolvedFamilyMember,
    isEditorMode: Boolean,
    onCall: () -> Unit,
    onChangeRelation: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var relExpanded by remember { mutableStateOf(false) }
    val photoModel = remember(rf.displayPhotoPath) {
        FaceRecognitionHelper.resolveImageModel(rf.displayPhotoPath)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Photo + Full Name
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (photoModel != null) {
                AsyncImage(
                    model = photoModel,
                    contentDescription = rf.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = rf.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }

        // Mobile + Call Dial Button + Relation Dropdown on same row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (rf.displayMobile.isNotBlank()) {
                    Text(
                        text = rf.displayMobile,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier.testTag("family_call_button_${rf.record.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Call,
                            contentDescription = "કોલ કરો",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Text(
                        text = "મોબાઇલ નથી",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { relExpanded = true }
                        .testTag("family_inline_relation_${rf.record.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rf.record.relation.ifBlank { "સંબંધ" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Icon(
                            Icons.Rounded.ArrowDropDown,
                            contentDescription = "સંબંધ બદલો",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = relExpanded,
                    onDismissRequest = { relExpanded = false }
                ) {
                    FAMILY_RELATION_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                onChangeRelation(option)
                                relExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Edit + Remove from family only
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (rf.isLinkedToRegMember) "સભ્ય એડિટ" else "એડિટ")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("family_delete_button_${rf.record.id}")
            ) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "પરિવારમાંથી દૂર કરો",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FamilyFormDialog(
    initial: FamilyMemberRecord?,
    initialHead: DisplayMember?,
    existingFamilyForCheck: List<FamilyMemberRecord>,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onDismiss: () -> Unit,
    onSave: (FamilyMemberRecord) -> Unit,
    onSaveNewRegAndLink: (MemberRecord, FamilyMemberRecord) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webhookUrl = LocalSheetWebhookUrl.current

    // Mode: true = Search & link Registered Member (Single Source of Truth), false = Manual Add
    var isLinkMode by remember { mutableStateOf(initial == null) }

    var headLookupQuery by remember { mutableStateOf(initial?.rmId ?: initialHead?.rmId.orEmpty()) }
    var selectedHead by remember {
        mutableStateOf(
            initialHead ?: initial?.let {
                DisplayMember(
                    rmId = it.rmId,
                    memberName = it.headMemberName,
                    mobile = it.mobile,
                    city = it.city.orEmpty()
                )
            }
        )
    }
    var showHeadScanner by remember { mutableStateOf(false) }

    // Linked member search state
    var memberLookupQuery by remember { mutableStateOf("") }
    var selectedLinkedMember by remember { mutableStateOf<DisplayMember?>(null) }
    var showMemberScanner by remember { mutableStateOf(false) }
    var relation by remember { mutableStateOf(initial?.relation.orEmpty().ifBlank { "પત્ની" }) }
    var relationMenuExpanded by remember { mutableStateOf(false) }

    // Manual fields
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var photoPath by remember { mutableStateOf(initial?.photoPath.orEmpty()) }
    var birthDate by remember { mutableStateOf(initial?.birthDate.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var gender by remember { mutableStateOf(normalizeGenderValue(initial?.gender)) }
    var mobile by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var education by remember {
        mutableStateOf(initial?.education?.takeIf { it.isNotBlank() } ?: initial?.educationOrWork.orEmpty())
    }
    var occupation by remember { mutableStateOf(initial?.occupation.orEmpty()) }
    var city by remember { mutableStateOf(initial?.city?.takeIf { it.isNotBlank() } ?: initialHead?.city.orEmpty()) }
    var vanthaliAlumni by remember { mutableStateOf(normalizeYesNoValue(initial?.vanthaliAlumni)) }
    var satsangi by remember { mutableStateOf(normalizeYesNoValue(initial?.satsangi)) }
    var alsoSaveToRegMembers by remember { mutableStateOf(initial == null) }

    val computedAge by remember(birthDate) { derivedStateOf { calculateAgeFromBirthDate(birthDate) } }
    val headHasSelfEntry by remember(selectedHead, existingFamilyForCheck) {
        derivedStateOf {
            val h = selectedHead ?: return@derivedStateOf true
            existingFamilyForCheck.any {
                it.rmId.equals(h.rmId, ignoreCase = true) &&
                    (it.relation == "પોતે" || it.memberRmId.equals(h.rmId, ignoreCase = true))
            }
        }
    }

    var isUploadingPhoto by remember { mutableStateOf(false) }
    var photoUploadNote by remember { mutableStateOf<String?>(null) }
    var photoUploadFailed by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    suspend fun persistAndUploadPhoto(uri: Uri) {
        isUploadingPhoto = true
        photoUploadFailed = false
        photoUploadNote = "ફોટો સેવ થઈ રહ્યો છે..."
        val tagId = "fam_${selectedHead?.rmId?.ifBlank { "x" } ?: "x"}_${System.currentTimeMillis()}"
        val persisted = FaceRecognitionHelper.saveMemberPhotoLocally(context, uri, tagId)
        photoPath = persisted ?: uri.toString()
        if (persisted != null && webhookUrl.isNotBlank()) {
            photoUploadNote = "Google Drive માં અપલોડ થઈ રહ્યું છે..."
            val uploadRes = GoogleSheetSyncService.uploadPhotoToDrive(
                webhookUrl = webhookUrl,
                imageFile = File(persisted),
                fileName = "$tagId.jpg",
                subFolder = "Members"
            )
            uploadRes.onSuccess { res ->
                photoPath = res.directUrl
                photoUploadFailed = false
                photoUploadNote = "Google Drive માં સેવ થયો ✓"
                Toast.makeText(context, "ફોટો Google Drive માં અપલોડ થયો ✓", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                photoUploadFailed = true
                photoUploadNote = "ફોનમાં સેવ થયો ✓\nDrive ભૂલ: ${err.message.orEmpty()}"
            }
        }
        isUploadingPhoto = false
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { persistAndUploadPhoto(uri) }
    }
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCameraUri
        val f = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (ok && u != null) {
            scope.launch {
                persistAndUploadPhoto(u)
                runCatching { f?.delete() }
            }
        } else {
            runCatching { f?.delete() }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File(dir, "family_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            pendingCameraFile = tempFile
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure {
            Toast.makeText(context, "કેમેરો ખોલી શકાયો નથી.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCameraCapture() else Toast.makeText(context, "કેમેરાની પરવાનગી જરૂરી છે.", Toast.LENGTH_SHORT).show()
    }

    val headResults = remember(headLookupQuery) { searchMembers(headLookupQuery) }
    val memberResults = remember(memberLookupQuery) { searchMembers(memberLookupQuery) }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "પરિવારના સભ્ય ઉમેરો" else "પરિવાર સભ્ય એડિટ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Step 1: Head Member lookup
                MemberLookupBar(
                    label = "1. મુખ્ય સભ્ય શોધો *",
                    query = headLookupQuery,
                    onQueryChange = { headLookupQuery = it },
                    searchResults = headResults,
                    selectedMember = selectedHead,
                    onMemberSelected = {
                        selectedHead = it
                        headLookupQuery = ""
                        if (city.isBlank()) city = it.village.ifBlank { it.city }
                    },
                    onClearSelection = { selectedHead = null },
                    onScanClick = { showHeadScanner = true },
                    testTagPrefix = "family_head"
                )

                if (initial == null && selectedHead != null && !headHasSelfEntry) {
                    OutlinedButton(
                        onClick = {
                            val h = selectedHead!!
                            onSave(
                                FamilyMemberRecord(
                                    id = sanitizeFirestoreDocId("fam_self_${h.rmId}", "fam"),
                                    rmId = h.rmId,
                                    memberRmId = h.rmId,
                                    headMemberName = h.memberName,
                                    name = h.memberName,
                                    photoPath = h.photoPath.ifBlank { null },
                                    relation = "પોતે",
                                    birthDate = h.birthDate.ifBlank { null },
                                    mobile = h.mobile,
                                    age = calculateAgeFromBirthDate(h.birthDate) ?: 0,
                                    gender = h.gender.ifBlank { null },
                                    education = h.education.ifBlank { null },
                                    occupation = h.occupation.ifBlank { null },
                                    city = h.village.ifBlank { h.city }.ifBlank { null },
                                    vanthaliAlumni = h.vanthaliAlumni.ifBlank { null },
                                    satsangi = h.satsangi.ifBlank { null }
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("family_add_head_self_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("મુખ્ય સભ્ય (${selectedHead!!.memberName}) ને 'પોતે' તરીકે ઉમેરો")
                    }
                }

                if (initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = isLinkMode,
                            onClick = { isLinkMode = true },
                            label = { Text("રજીસ્ટર સભ્યમાંથી ઉમેરો") },
                            modifier = Modifier.weight(1f).testTag("family_mode_link_chip")
                        )
                        FilterChip(
                            selected = !isLinkMode,
                            onClick = { isLinkMode = false },
                            label = { Text("મેન્યુઅલ ઉમેરો") },
                            modifier = Modifier.weight(1f).testTag("family_mode_manual_chip")
                        )
                    }
                }

                if (isLinkMode && initial == null) {
                    // Single Source of Truth Mode: Search Registered Member + Relation dropdown
                    MemberLookupBar(
                        label = "2. પરિવારનો સભ્ય શોધો (રજીસ્ટર સભ્યમાંથી) *",
                        query = memberLookupQuery,
                        onQueryChange = { memberLookupQuery = it },
                        searchResults = memberResults,
                        selectedMember = selectedLinkedMember,
                        onMemberSelected = {
                            selectedLinkedMember = it
                            memberLookupQuery = ""
                            if (selectedHead != null && it.rmId.equals(selectedHead!!.rmId, ignoreCase = true)) {
                                relation = "પોતે"
                            }
                        },
                        onClearSelection = { selectedLinkedMember = null },
                        onScanClick = { showMemberScanner = true },
                        testTagPrefix = "family_member_link"
                    )

                    selectedLinkedMember?.let { lm ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("રજીસ્ટર સભ્યનો લાઇવ ડેટા (ઓટો-લિંક):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("નામ: ${lm.memberName} (RM: ${lm.rmId})", style = MaterialTheme.typography.bodySmall)
                                if (lm.mobile.isNotBlank()) Text("મોબાઇલ: ${lm.mobile}", style = MaterialTheme.typography.bodySmall)
                                val loc = listOf(lm.village.ifBlank { lm.city }, lm.taluka, lm.district, lm.state)
                                    .filter { it.isNotBlank() }.distinct().joinToString(", ")
                                if (loc.isNotBlank()) Text("સરનામું: $loc", style = MaterialTheme.typography.bodySmall)
                                if (lm.education.isNotBlank() || lm.occupation.isNotBlank()) {
                                    Text("અભ્યાસ/વ્યવસાય: ${listOf(lm.education, lm.occupation).filter { it.isNotBlank() }.joinToString(" / ")}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // Relation Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = relation,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("3. મુખ્ય સભ્ય સાથેનો સંબંધ *") },
                            trailingIcon = {
                                Icon(
                                    if (relationMenuExpanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                                    contentDescription = "સંબંધ પસંદ કરો"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("family_relation_dropdown")
                        )
                        Box(modifier = Modifier.matchParentSize().clickable { relationMenuExpanded = true })
                        DropdownMenu(
                            expanded = relationMenuExpanded,
                            onDismissRequest = { relationMenuExpanded = false }
                        ) {
                            FAMILY_RELATION_OPTIONS.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        relation = option
                                        relationMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Manual Mode
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("પરિવારના સભ્યનું નામ *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("family_name_input")
                    )

                    // Photo Camera / Gallery / Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val previewModel = remember(photoPath) { FaceRecognitionHelper.resolveImageModel(photoPath) }
                        if (previewModel != null) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "ફોટો",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Rounded.Person, contentDescription = null) }
                        }
                        Text(
                            text = photoUploadNote ?: if (photoPath.isNotBlank()) "ફોટો સેવ થયેલ ✓" else "કેમેરા / ગેલેરીથી ફોટો",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (photoUploadFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (photoPath.isNotBlank()) {
                            IconButton(onClick = { photoPath = ""; photoUploadNote = null }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "ફોટો ડિલીટ કરો", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            enabled = !isUploadingPhoto,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("family_take_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ફોટો પાડો")
                        }
                        OutlinedButton(
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !isUploadingPhoto,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("family_photo_picker_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ગેલેરી")
                        }
                    }

                    // Relation Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = relation,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("મુખ્ય સભ્ય સાથેનો સંબંધ *") },
                            trailingIcon = {
                                Icon(
                                    if (relationMenuExpanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                                    contentDescription = "સંબંધ પસંદ કરો"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("family_relation_dropdown")
                        )
                        Box(modifier = Modifier.matchParentSize().clickable { relationMenuExpanded = true })
                        DropdownMenu(
                            expanded = relationMenuExpanded,
                            onDismissRequest = { relationMenuExpanded = false }
                        ) {
                            FAMILY_RELATION_OPTIONS.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = { relation = option; relationMenuExpanded = false }
                                )
                            }
                        }
                    }

                    // BirthDate
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = birthDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("જન્મ તારીખ") },
                            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                            supportingText = computedAge?.let { a -> { Text("અંદાજિત ઉંમર: $a વર્ષ") } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(modifier = Modifier.matchParentSize().clickable { showDatePicker = true })
                    }

                    SingleSelectOptionRow("લીંગ", GENDER_OPTIONS, gender, { gender = it }, "family_gender")

                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("મોબાઇલ નંબર") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = education,
                        onValueChange = { education = it },
                        label = { Text("અભ્યાસ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = occupation,
                        onValueChange = { occupation = it },
                        label = { Text("વ્યવસાય / નોકરીની વિગત") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("ગામ / શહેર") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SingleSelectOptionRow("વંથલી ગુરુકુલના ભૂતપૂર્વ વિદ્યાર્થી છો ?", YES_NO_OPTIONS, vanthaliAlumni, { vanthaliAlumni = it }, "family_alumni")
                    SingleSelectOptionRow("સત્સંગી છો ?", YES_NO_OPTIONS, satsangi, { satsangi = it }, "family_satsangi")

                    if (initial == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoSaveToRegMembers = !alsoSaveToRegMembers }
                        ) {
                            Checkbox(
                                checked = alsoSaveToRegMembers,
                                onCheckedChange = { alsoSaveToRegMembers = it }
                            )
                            Text(
                                text = "રજીસ્ટર સભ્ય ટેબલમાં પણ સેવ કરો (એક જ જગ્યાએ ડેટા રહે)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("રદ કરો")
                    }
                    Spacer(Modifier.width(8.dp))
                    val canSave = if (isLinkMode && initial == null) {
                        selectedHead != null && selectedLinkedMember != null && relation.isNotBlank()
                    } else {
                        selectedHead != null && name.isNotBlank() && relation.isNotBlank()
                    }
                    Button(
                        onClick = {
                            val head = selectedHead ?: return@Button
                            if (isLinkMode && initial == null) {
                                val lm = selectedLinkedMember ?: return@Button
                                val docId = if (lm.rmId.equals(head.rmId, ignoreCase = true) || relation == "પોતે") {
                                    sanitizeFirestoreDocId("fam_self_${head.rmId}", "fam")
                                } else {
                                    sanitizeFirestoreDocId("fam_${head.rmId}_${lm.rmId}", "fam")
                                }
                                onSave(
                                    FamilyMemberRecord(
                                        id = docId,
                                        rmId = head.rmId,
                                        memberRmId = lm.rmId,
                                        headMemberName = head.memberName,
                                        name = lm.memberName,
                                        photoPath = lm.photoPath.ifBlank { null },
                                        relation = relation.trim(),
                                        birthDate = lm.birthDate.ifBlank { null },
                                        mobile = lm.mobile,
                                        age = calculateAgeFromBirthDate(lm.birthDate) ?: 0,
                                        gender = lm.gender.ifBlank { null },
                                        education = lm.education.ifBlank { null },
                                        occupation = lm.occupation.ifBlank { null },
                                        city = lm.village.ifBlank { lm.city }.ifBlank { null },
                                        vanthaliAlumni = lm.vanthaliAlumni.ifBlank { null },
                                        satsangi = lm.satsangi.ifBlank { null }
                                    )
                                )
                            } else {
                                val finalEdu = education.trim().ifBlank { null }
                                val finalOcc = occupation.trim().ifBlank { null }
                                val combined = listOfNotNull(finalEdu, finalOcc).joinToString(" / ").take(160).ifBlank { null }
                                val resolvedAge = computedAge ?: (initial?.age ?: 0)
                                val newMemberRmId = initial?.memberRmId?.takeIf { it.isNotBlank() }
                                    ?: if (initial == null && alsoSaveToRegMembers) "${head.rmId}-F${System.currentTimeMillis() % 10000}" else null
                                val famRec = FamilyMemberRecord(
                                    id = initial?.id.orEmpty(),
                                    rmId = head.rmId,
                                    memberRmId = newMemberRmId,
                                    headMemberName = head.memberName,
                                    name = name.trim(),
                                    photoPath = photoPath.trim().ifBlank { null },
                                    relation = relation.trim(),
                                    birthDate = birthDate.trim().ifBlank { null },
                                    mobile = mobile.trim(),
                                    age = resolvedAge.coerceIn(0, 130),
                                    gender = gender.trim().ifBlank { null },
                                    education = finalEdu,
                                    occupation = finalOcc,
                                    educationOrWork = combined,
                                    city = city.trim().ifBlank { null },
                                    vanthaliAlumni = vanthaliAlumni.takeIf { it == "હા" || it == "ના" },
                                    satsangi = satsangi.takeIf { it == "હા" || it == "ના" }
                                )
                                if (initial == null && alsoSaveToRegMembers && newMemberRmId != null) {
                                    val regRec = MemberRecord(
                                        rmId = newMemberRmId,
                                        memberName = name.trim(),
                                        mobile = mobile.trim(),
                                        city = city.trim(),
                                        birthDate = birthDate.trim().ifBlank { null },
                                        gender = gender.trim().ifBlank { null },
                                        village = city.trim().ifBlank { null },
                                        education = finalEdu,
                                        occupation = finalOcc,
                                        vanthaliAlumni = vanthaliAlumni.takeIf { it == "હા" || it == "ના" },
                                        satsangi = satsangi.takeIf { it == "હા" || it == "ના" },
                                        photoPath = photoPath.trim(),
                                        deletedFlag = false,
                                        source = "APP"
                                    )
                                    onSaveNewRegAndLink(regRec, famRec)
                                } else {
                                    onSave(famRec)
                                }
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("family_save_button")
                    ) {
                        Text(if (isLinkMode && initial == null) "પરિવારમાં જોડો" else "સેવ કરો")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = parseBirthDateToUtcMillis(birthDate))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { birthDate = formatBirthDateUtc(it) }
                    showDatePicker = false
                }) { Text("પસંદ કરો") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("રદ કરો") } }
        ) { DatePicker(state = datePickerState) }
    }

    if (showHeadScanner) {
        QrScannerDialog(
            onResult = { code ->
                showHeadScanner = false
                val match = findMemberExact(code)
                if (match != null) { selectedHead = match; headLookupQuery = "" }
                else headLookupQuery = code
            },
            onDismiss = { showHeadScanner = false }
        )
    }
    if (showMemberScanner) {
        QrScannerDialog(
            onResult = { code ->
                showMemberScanner = false
                val match = findMemberExact(code)
                if (match != null) { selectedLinkedMember = match; memberLookupQuery = "" }
                else memberLookupQuery = code
            },
            onDismiss = { showMemberScanner = false }
        )
    }
}

@Composable
private fun SingleSelectOptionRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    testTagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { option ->
                val isSelected = selected == option
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
