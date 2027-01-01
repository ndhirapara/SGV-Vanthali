package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DisplayMember
import com.example.data.model.SevakAttendanceRecord
import com.example.data.model.SevakRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FaceSearchDialog
import com.example.ui.components.LocalFaceSearchMembers
import com.example.ui.components.MemberLookupBar
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SearchWithScanRow
import com.example.ui.components.StatTile
import com.example.util.IntentUtils

@Composable
fun SevakScreen(
    sevaks: List<SevakRecord>,
    sevakAttendance: List<SevakAttendanceRecord>,
    defaultUtsav: String,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSaveSevak: (SevakRecord) -> Unit,
    onDeleteSevak: (SevakRecord) -> Unit,
    onMarkAttendance: (SevakAttendanceRecord) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val today = remember { IntentUtils.todayDate() }
    val todayRecords = remember(sevakAttendance, today) { sevakAttendance.filter { it.date == today } }
    val todayPresentCount = remember(todayRecords) { todayRecords.count { it.status == "PRESENT" } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("નોંધણી (${sevaks.size})") }
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("દૈનિક હાજરી ($todayPresentCount)") }
            )
        }

        if (tab == 0) {
            SevakRegistrationTab(
                sevaks = sevaks,
                defaultUtsav = defaultUtsav,
                isEditorMode = isEditorMode,
                searchMembers = searchMembers,
                findMemberExact = findMemberExact,
                onSaveSevak = onSaveSevak,
                onDeleteSevak = onDeleteSevak
            )
        } else {
            SevakAttendanceTab(
                sevaks = sevaks,
                todayRecords = todayRecords,
                allRecords = sevakAttendance,
                today = today,
                findMemberExact = findMemberExact,
                onMarkAttendance = onMarkAttendance,
                onExportCsv = { IntentUtils.exportSevakAttendanceCsv(context, sevakAttendance) }
            )
        }
    }
}

@Composable
private fun SevakRegistrationTab(
    sevaks: List<SevakRecord>,
    defaultUtsav: String,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSaveSevak: (SevakRecord) -> Unit,
    onDeleteSevak: (SevakRecord) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DisplayMember?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    var utsavName by remember(defaultUtsav) { mutableStateOf(defaultUtsav) }
    var department by remember { mutableStateOf("પ્રસાદ વિભાગ") }
    var shift by remember { mutableStateOf("સવાર (6:00 - 12:00)") }
    var roleNote by remember { mutableStateOf("") }
    val results = remember(query) { searchMembers(query) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ઉત્સવ સ્વયંસેવક નોંધણી",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    MemberLookupBar(
                        label = "રજીસ્ટર સભ્ય પસંદ કરો *",
                        query = query,
                        onQueryChange = { query = it },
                        searchResults = results,
                        selectedMember = selected,
                        onMemberSelected = {
                            selected = it
                            query = ""
                        },
                        onClearSelection = { selected = null },
                        onScanClick = { showScanner = true },
                        testTagPrefix = "sevak"
                    )
                    OutlinedTextField(
                        value = utsavName,
                        onValueChange = { utsavName = it },
                        label = { Text("ઉત્સવનું નામ *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("સેવા વિભાગ (પ્રસાદ, પાર્કિંગ, સભા...) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shift,
                        onValueChange = { shift = it },
                        label = { Text("શિફ્ટ સમય *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roleNote,
                        onValueChange = { roleNote = it },
                        label = { Text("વિશેષ જવાબદારી (વૈકલ્પિક)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val m = selected ?: return@Button
                            onSaveSevak(
                                SevakRecord(
                                    rmId = m.rmId,
                                    memberName = m.memberName,
                                    mobile = m.mobile,
                                    city = m.city.ifBlank { null },
                                    utsavName = utsavName.trim(),
                                    department = department.trim(),
                                    shift = shift.trim(),
                                    roleNote = roleNote.trim().ifBlank { null },
                                    status = "ACTIVE"
                                )
                            )
                            selected = null
                            roleNote = ""
                        },
                        enabled = selected != null && utsavName.isNotBlank() && department.isNotBlank() && shift.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sevak_register_button")
                    ) {
                        Text("સ્વયંસેવક તરીકે નોંધો")
                    }
                }
            }
        }

        if (sevaks.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.VolunteerActivism,
                    title = "કોઈ સ્વયંસેવક નોંધાયેલ નથી",
                    subtitle = "રજીસ્ટર સભ્ય પસંદ કરી ઉત્સવ સેવામાં જોડો."
                )
            }
        } else {
            items(sevaks, key = { it.id }) { s ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "RM: ${s.rmId} • ${s.department} • ${s.shift}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${s.utsavName} • ${s.mobile}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteSevak(s) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "ડિલીટ", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        QrScannerDialog(
            onResult = { code ->
                showScanner = false
                val match = findMemberExact(code)
                if (match != null) {
                    selected = match
                    query = ""
                } else {
                    query = code
                }
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun SevakAttendanceTab(
    sevaks: List<SevakRecord>,
    todayRecords: List<SevakAttendanceRecord>,
    allRecords: List<SevakAttendanceRecord>,
    today: String,
    findMemberExact: (String) -> DisplayMember?,
    onMarkAttendance: (SevakAttendanceRecord) -> Unit,
    onExportCsv: () -> Unit
) {
    val faceMembers = LocalFaceSearchMembers.current
    var searchQuery by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }
    var showFaceScanner by remember { mutableStateOf(false) }

    val presentCount = todayRecords.count { it.status == "PRESENT" }
    val absentCount = todayRecords.count { it.status == "ABSENT" }
    val statusBySevak = remember(todayRecords) { todayRecords.associateBy { it.sevakId } }

    val filteredSevaks = remember(sevaks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) sevaks
        else sevaks.filter { s ->
            s.rmId.lowercase().contains(q) ||
                s.memberName.lowercase().contains(q) ||
                s.mobile.contains(q) ||
                s.department.lowercase().contains(q) ||
                s.utsavName.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    title = "કુલ સ્વયંસેવક",
                    value = "${sevaks.size}",
                    icon = Icons.Rounded.Groups,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "આજે હાજર",
                    value = "$presentCount",
                    icon = Icons.Rounded.CheckCircle,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            SearchWithScanRow(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                label = "RM / મોબાઇલ / નામ શોધો",
                onFaceScanClick = { showFaceScanner = true },
                onQrScanClick = { showQrScanner = true },
                faceContentDescription = "ફેસ સ્કેનથી સ્વયંસેવક શોધો",
                qrContentDescription = "QR સ્કેનથી સ્વયંસેવક શોધો",
                searchTestTag = "sevak_attendance_search_input",
                faceTestTag = "sevak_attendance_face_scan_button",
                qrTestTag = "sevak_attendance_qr_scan_button"
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "તારીખ: $today (ગેરહાજર: $absentCount)",
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedButton(
                    onClick = onExportCsv,
                    enabled = allRecords.isNotEmpty(),
                    modifier = Modifier.testTag("sevak_export_csv_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("રિપોર્ટ CSV")
                }
            }
        }

        if (filteredSevaks.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.VolunteerActivism,
                    title = if (sevaks.isEmpty()) "પહેલા સ્વયંસેવક નોંધો" else "કોઈ સ્વયંસેવક મળ્યો નથી",
                    subtitle = if (sevaks.isEmpty()) "નોંધણી ટેબમાંથી સ્વયંસેવકો ઉમેરો." else "બીજો ID / મોબાઇલ / નામ શોધો."
                )
            }
        } else {
            items(filteredSevaks, key = { it.id }) { s ->
                val currentStatus = statusBySevak[s.id]?.status
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${s.department} • ${s.shift}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PRESENT" to "હાજર", "ABSENT" to "ગેરહાજર", "LEAVE" to "રજા").forEach { (code, label) ->
                                FilterChip(
                                    selected = currentStatus == code,
                                    onClick = {
                                        onMarkAttendance(
                                            SevakAttendanceRecord(
                                                sevakId = s.id,
                                                rmId = s.rmId,
                                                memberName = s.memberName,
                                                mobile = s.mobile.ifBlank { null },
                                                utsavName = s.utsavName,
                                                department = s.department.ifBlank { null },
                                                date = today,
                                                presentTime = IntentUtils.currentTime(),
                                                status = code
                                            )
                                        )
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            onResult = { code ->
                val exact = findMemberExact(code)
                searchQuery = exact?.rmId ?: code
                showQrScanner = false
            },
            onDismiss = { showQrScanner = false }
        )
    }
    if (showFaceScanner) {
        FaceSearchDialog(
            members = faceMembers,
            onMemberSelected = { matched ->
                searchQuery = matched.rmId
                showFaceScanner = false
            },
            onDismiss = { showFaceScanner = false }
        )
    }
}
