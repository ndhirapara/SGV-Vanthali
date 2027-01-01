package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceEventItem
import com.example.data.model.AttendanceRecord
import com.example.data.model.DEFAULT_ATTENDANCE_SMS_TEMPLATE
import com.example.data.model.DisplayMember
import com.example.data.model.MandirSettings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FaceSearchDialog
import com.example.ui.components.LocalFaceSearchMembers
import com.example.ui.components.MemberLookupBar
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SearchWithScanRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.util.AttendanceReportUtils
import com.example.util.IntentUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    records: List<AttendanceRecord>,
    events: List<AttendanceEventItem>,
    settings: MandirSettings,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSaveAttendance: (AttendanceRecord, (AttendanceRecord?) -> Unit) -> Unit,
    onDeleteAttendance: (AttendanceRecord) -> Unit,
    onSaveEvent: (AttendanceEventItem, (Boolean) -> Unit) -> Unit,
    onDeleteEvent: (AttendanceEventItem) -> Unit,
    onSaveSmsTemplate: (String) -> Unit
) {
    val context = LocalContext.current
    val today = remember { IntentUtils.todayDate() }
    val mandirName = settings.mandirName.ifBlank { "SGV Mandir" }
    val smsTemplate = settings.attendanceSmsTemplate?.takeIf { it.isNotBlank() } ?: DEFAULT_ATTENDANCE_SMS_TEMPLATE

    var selectedTab by remember { mutableIntStateOf(0) }

    // Resolve default event name automatically
    val resolvedDefaultEvent = remember(events, settings.activeUtsavName) {
        events.firstOrNull { it.isDefault && it.active }?.name
            ?: events.firstOrNull { it.isDefault }?.name
            ?: settings.activeUtsavName.takeIf { it.isNotBlank() }
            ?: "રવિસભા"
    }

    // Tab 0 form state
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DisplayMember?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var eventName by remember { mutableStateOf(resolvedDefaultEvent) }
    var eventMenuExpanded by remember { mutableStateOf(false) }
    var dateText by remember { mutableStateOf(today) }
    var timeText by remember { mutableStateOf(IntentUtils.currentTime()) }
    var dressCodeWorn by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    // Auto-populate eventName whenever the default event changes
    LaunchedEffect(resolvedDefaultEvent) {
        eventName = resolvedDefaultEvent
    }

    // Tab 1 report filter state
    val faceMembers = LocalFaceSearchMembers.current
    var reportSearch by remember { mutableStateOf("") }
    var showReportQrScanner by remember { mutableStateOf(false) }
    var showReportFaceScanner by remember { mutableStateOf(false) }
    var reportEventFilter by remember { mutableStateOf("બધી સભા") }
    var reportOnlyToday by remember { mutableStateOf(false) }

    // Tab 2 admin event dialog & SMS template draft
    var editingAttendance by remember { mutableStateOf<AttendanceRecord?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AttendanceEventItem?>(null) }
    var smsTemplateDraft by remember(settings.attendanceSmsTemplate) {
        mutableStateOf(smsTemplate)
    }

    val results = remember(query) { searchMembers(query) }
    val activeEvents = remember(events) { events.filter { it.active } }
    val memberSabhaCounts by remember(records) {
        derivedStateOf { AttendanceReportUtils.computeMemberSabhaCounts(records) }
    }

    val reportEventsList by remember(records, events) {
        derivedStateOf {
            val fromRecords = records.map { it.eventName.trim() }.filter { it.isNotEmpty() }
            val fromCatalog = events.map { it.name.trim() }.filter { it.isNotEmpty() }
            listOf("બધી સભા") + (fromCatalog + fromRecords).distinct()
        }
    }

    val filteredReportRecords by remember(records, reportEventFilter, reportOnlyToday, reportSearch, today) {
        derivedStateOf {
            val q = reportSearch.trim().lowercase()
            records.filter { rec ->
                val evOk = reportEventFilter == "બધી સભા" || rec.eventName.equals(reportEventFilter, ignoreCase = true)
                val dtOk = !reportOnlyToday || rec.date == today
                val qOk = q.isEmpty() ||
                    rec.rmId.lowercase().contains(q) ||
                    rec.memberName.lowercase().contains(q) ||
                    rec.mobile.contains(q) ||
                    rec.city.orEmpty().lowercase().contains(q)
                evOk && dtOk && qOk
            }
        }
    }

    val hourlySlots by remember(filteredReportRecords) {
        derivedStateOf { AttendanceReportUtils.groupByHour(filteredReportRecords) }
    }
    val villageGroups by remember(filteredReportRecords) {
        derivedStateOf { AttendanceReportUtils.groupByVillage(filteredReportRecords) }
    }
    val memberSummaryList by remember(filteredReportRecords, memberSabhaCounts) {
        derivedStateOf {
            filteredReportRecords
                .groupBy { it.rmId }
                .entries
                .map { (rmId, list) ->
                    val first = list.first()
                    Triple(first, list.size, memberSabhaCounts[rmId.trim()] ?: list.size)
                }
                .sortedByDescending { it.third }
        }
    }

    val todayCount = remember(records, today) { records.count { it.date == today } }
    val dressTotalCount = remember(records) { records.count { it.dressCodeWorn } }

    fun submitAttendance(sendSms: Boolean) {
        val m = selected ?: return
        val ev = eventName.trim()
        val dt = dateText.trim()
        val tm = timeText.trim()
        val hasMobile = m.mobile.any { it.isDigit() }
        val willSendSms = sendSms && hasMobile
        val rec = AttendanceRecord(
            rmId = m.rmId,
            memberName = m.memberName,
            mobile = m.mobile,
            city = m.city.ifBlank { null },
            eventName = ev,
            date = dt,
            presentTime = tm,
            dressCodeWorn = dressCodeWorn,
            smsNotified = willSendSms,
            notes = notes.trim().ifBlank { null }
        )
        onSaveAttendance(rec) { saved ->
            if (saved != null) {
                if (willSendSms) {
                    val smsBody = AttendanceReportUtils.buildAttendanceSms(smsTemplate, mandirName, saved)
                    IntentUtils.openSmsNotification(context, saved.mobile, smsBody)
                }
                selected = null
                notes = ""
                timeText = IntentUtils.currentTime()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("હાજરી નોંધ", maxLines = 1) },
                modifier = Modifier.testTag("attendance_tab_entry")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("રિપોર્ટ / ગામ", maxLines = 1) },
                modifier = Modifier.testTag("attendance_tab_reports")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("સભા / SMS", maxLines = 1) },
                modifier = Modifier.testTag("attendance_tab_admin")
            )
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            title = "આજની હાજરી",
                            value = "$todayCount",
                            icon = Icons.Rounded.HowToReg,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "ડ્રેસ કોડ સાથે",
                            value = "$dressTotalCount",
                            icon = Icons.Rounded.Checkroom,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "સભા / ઉત્સવ હાજરી નોંધો",
                                subtitle = "ડિફોલ્ટ સભા આપમેળે પસંદ થાય છે"
                            )
                            MemberLookupBar(
                                label = "રજીસ્ટર સભ્ય શોધો *",
                                query = query,
                                onQueryChange = { query = it },
                                searchResults = results,
                                selectedMember = selected,
                                onMemberSelected = {
                                    selected = it
                                    query = ""
                                    timeText = IntentUtils.currentTime()
                                },
                                onClearSelection = { selected = null },
                                onScanClick = { showScanner = true },
                                testTagPrefix = "attendance"
                            )

                            if (selected != null) {
                                val pastCount = memberSabhaCounts[selected!!.rmId.trim()] ?: 0
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "આ સભ્યની અત્યાર સુધીની કુલ સભા હાજરી: $pastCount સભા",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            // Event / Sabha input with Dropdown selector from admin list
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = eventName,
                                    onValueChange = { eventName = it },
                                    label = { Text("ઉત્સવ / સભાનું નામ *") },
                                    trailingIcon = {
                                        if (activeEvents.isNotEmpty()) {
                                            IconButton(onClick = { eventMenuExpanded = true }) {
                                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "સભા પસંદ કરો")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attendance_event_input")
                                )
                                DropdownMenu(
                                    expanded = eventMenuExpanded,
                                    onDismissRequest = { eventMenuExpanded = false }
                                ) {
                                    activeEvents.forEach { ev ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (ev.isDefault) "${ev.name} (ડિફોલ્ટ)" else ev.name)
                                            },
                                            onClick = {
                                                eventName = ev.name
                                                eventMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dateText,
                                    onValueChange = { dateText = it },
                                    label = { Text("તારીખ") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = timeText,
                                    onValueChange = { timeText = it },
                                    label = { Text("હાજર સમય") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "નિયત કરેલ ડ્રેસ કોડ પહેરેલ છે?",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = dressCodeWorn,
                                    onCheckedChange = { dressCodeWorn = it },
                                    modifier = Modifier.testTag("attendance_dresscode_switch")
                                )
                            }
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("નોંધ (વૈકલ્પિક)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // TWO SEPARATE ACTION BUTTONS: Save Only vs Save + Send SMS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { submitAttendance(sendSms = false) },
                                    enabled = selected != null && eventName.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("attendance_save_only_button")
                                ) {
                                    Icon(Icons.Rounded.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ફક્ત હાજરી નોંધો", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = { submitAttendance(sendSms = true) },
                                    enabled = selected != null && eventName.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("attendance_save_sms_button")
                                ) {
                                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("હાજરી + SMS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "હાજર સભ્યોની યાદી (${records.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (records.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.HowToReg,
                            title = "હજી કોઈ હાજરી નોંધાઈ નથી",
                            subtitle = "ઉપરથી રજીસ્ટર સભ્ય પસંદ કરીને હાજરી નોંધો."
                        )
                    }
                } else {
                    items(records, key = { it.id }) { rec ->
                        val totalSabha = memberSabhaCounts[rec.rmId.trim()] ?: 1
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "હાજર",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(rec.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${rec.eventName} • ${rec.date} (${rec.presentTime})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "કુલ સભા: $totalSabha",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (!rec.city.isNullOrBlank()) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.small,
                                                    color = MaterialTheme.colorScheme.surfaceVariant
                                                ) {
                                                    Text(
                                                        text = rec.city,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = if (rec.dressCodeWorn) MaterialTheme.colorScheme.tertiaryContainer
                                                else MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Text(
                                                    text = if (rec.dressCodeWorn) "ડ્રેસ: હા" else "ડ્રેસ: ના",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (rec.smsNotified) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.small,
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "SMS ✓",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (!rec.notes.isNullOrBlank()) {
                                            Text(
                                                text = rec.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            val smsBody = AttendanceReportUtils.buildAttendanceSms(smsTemplate, mandirName, rec)
                                            IntentUtils.openSmsNotification(context, rec.mobile, smsBody)
                                        },
                                        modifier = Modifier.testTag("attendance_sms_button_${rec.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Sms,
                                            contentDescription = "SMS મોકલો",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingAttendance = rec },
                                        modifier = Modifier.testTag("attendance_edit_button_${rec.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "એડિટ કરો",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteAttendance(rec) },
                                        modifier = Modifier.testTag("attendance_delete_button_${rec.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "ડિલીટ",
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

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "રિપોર્ટ ફિલ્ટર / સર્ચ",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SearchWithScanRow(
                            query = reportSearch,
                            onQueryChange = { reportSearch = it },
                            label = "RM / મોબાઇલ / નામ",
                            onFaceScanClick = { showReportFaceScanner = true },
                            onQrScanClick = { showReportQrScanner = true },
                            faceContentDescription = "ફેસ સ્કેનથી હાજરી શોધો",
                            qrContentDescription = "QR સ્કેનથી હાજરી શોધો",
                            searchTestTag = "attendance_report_search_input",
                            faceTestTag = "attendance_report_face_scan_button",
                            qrTestTag = "attendance_report_qr_scan_button"
                        )
                        if (showReportQrScanner) {
                            QrScannerDialog(
                                onResult = { code ->
                                    val exact = findMemberExact(code)
                                    reportSearch = exact?.rmId ?: code
                                    showReportQrScanner = false
                                },
                                onDismiss = { showReportQrScanner = false }
                            )
                        }
                        if (showReportFaceScanner) {
                            FaceSearchDialog(
                                members = faceMembers,
                                onMemberSelected = { matched ->
                                    reportSearch = matched.rmId
                                    showReportFaceScanner = false
                                },
                                onDismiss = { showReportFaceScanner = false }
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = !reportOnlyToday,
                                onClick = { reportOnlyToday = false },
                                label = { Text("બધી તારીખ") }
                            )
                            FilterChip(
                                selected = reportOnlyToday,
                                onClick = { reportOnlyToday = true },
                                label = { Text("આજે ($today)") }
                            )
                            reportEventsList.forEach { ev ->
                                FilterChip(
                                    selected = reportEventFilter == ev,
                                    onClick = { reportEventFilter = ev },
                                    label = { Text(ev) }
                                )
                            }
                        }
                    }
                }

                // KPI Report Tiles
                item {
                    val total = filteredReportRecords.size
                    val dressYes = filteredReportRecords.count { it.dressCodeWorn }
                    val dressNo = total - dressYes
                    val smsDone = filteredReportRecords.count { it.smsNotified }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                title = "સભ્ય હાજર સંખ્યા",
                                value = "$total",
                                icon = Icons.Rounded.HowToReg,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                title = "ડ્રેસ કોડ હાજર",
                                value = "$dressYes",
                                icon = Icons.Rounded.Checkroom,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                title = "ડ્રેસ કોડ વગર",
                                value = "$dressNo",
                                icon = Icons.Rounded.Checkroom,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                title = "SMS મોકલેલ",
                                value = "$smsDone",
                                icon = Icons.Rounded.Sms,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Export Buttons (PDF + CSV)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val label = buildString {
                                    append(reportEventFilter)
                                    if (reportOnlyToday) append(" • $today")
                                }
                                AttendanceReportUtils.exportAttendancePdf(
                                    context = context,
                                    mandirName = mandirName,
                                    filterLabel = label,
                                    filteredRecords = filteredReportRecords,
                                    allRecords = records
                                )
                            },
                            enabled = filteredReportRecords.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("attendance_export_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("PDF રિપોર્ટ")
                        }
                        OutlinedButton(
                            onClick = { IntentUtils.exportAttendanceCsv(context, filteredReportRecords, memberSabhaCounts) },
                            enabled = filteredReportRecords.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("attendance_export_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("CSV રિપોર્ટ")
                        }
                    }
                }

                if (filteredReportRecords.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.Schedule,
                            title = "આ ફિલ્ટર માટે હાજરી નથી",
                            subtitle = "બીજી સભા અથવા બધી તારીખ પસંદ કરીને રિપોર્ટ જુઓ."
                        )
                    }
                } else {
                    // 1-Hour Slot Breakdown
                    item {
                        SectionHeader(
                            title = "૧-૧ કલાકના સમય ગાળા મુજબ હાજરી",
                            subtitle = "કયા કલાકમાં કેટલા અને કયા સભ્યો હાજર રહ્યા"
                        )
                    }
                    items(hourlySlots, key = { "hr_${it.hour24}" }) { slot ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text(slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${slot.records.size} સભ્યો",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = slot.records.joinToString(", ") { "${it.memberName} (${it.presentTime})" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Village-Wise List
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeader(
                            title = "ગામ / શહેર વાઇઝ યાદી (${villageGroups.size} ગામ)",
                            subtitle = "દરેક ગામના હાજર સભ્યો અને ડ્રેસ કોડ સંખ્યા"
                        )
                    }
                    items(villageGroups, key = { "vg_${it.city}" }) { vg ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.LocationCity, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Text(vg.city, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    ) {
                                        Text(
                                            text = "હાજર: ${vg.records.size} • ડ્રેસ: ${vg.dressCodeCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = vg.records.joinToString(", ") { it.memberName },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Member-wise Total Sabha Count
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeader(
                            title = "સભ્ય વાઇઝ કુલ સભા હાજરી (${memberSummaryList.size} સભ્યો)",
                            subtitle = "દરેક સભ્ય કુલ કેટલી સભામાં હાજર રહ્યા છે"
                        )
                    }
                    items(memberSummaryList, key = { "ms_${it.first.rmId}" }) { (member, _, totalAllSabha) ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "RM: ${member.rmId} • ${member.city.orEmpty().ifBlank { "શહેર નથી" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "$totalAllSabha સભા",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Admin Event / Sabha List Management
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "ઉત્સવ / સભાની યાદી (${events.size})",
                                subtitle = "સ્ટાર દબાવી ડિફોલ્ટ સભા સેટ કરો — ફોર્મ ખુલતા જ આવી જશે"
                            )
                            Button(
                                onClick = {
                                    editingEvent = null
                                    showEventDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("attendance_add_event_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("નવી ઉત્સવ / સભા ઉમેરો")
                            }
                        }
                    }
                }

                if (events.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.Event,
                            title = "હજી કોઈ સભા/ઉત્સવ ઉમેરાયો નથી",
                            subtitle = "હાલનું ડિફોલ્ટ નામ: '$resolvedDefaultEvent'. નવું નામ ઉમેરી તેને ડિફોલ્ટ સેટ કરો."
                        )
                    }
                } else {
                    items(events, key = { it.id }) { ev ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (!ev.isDefault) {
                                            onSaveEvent(ev.copy(isDefault = true)) {}
                                        }
                                    },
                                    modifier = Modifier.testTag("attendance_event_default_${ev.id}")
                                ) {
                                    Icon(
                                        imageVector = if (ev.isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = if (ev.isDefault) "ડિફોલ્ટ સભા" else "ડિફોલ્ટ બનાવો",
                                        tint = if (ev.isDefault) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ev.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (ev.isDefault) {
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "ડિફોલ્ટ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!ev.notes.isNullOrBlank()) {
                                        Text(
                                            text = ev.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    editingEvent = ev
                                    showEventDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "એડિટ કરો")
                                }
                                IconButton(onClick = { onDeleteEvent(ev) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "ડિલીટ કરો",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Manual Attendance SMS Template Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "સભા હાજરી SMS મેસેજ સેટિંગ્સ",
                                subtitle = "હાજરી નોંધ સાથે મોકલાતો મેસેજ અહીંથી મેન્યુઅલી સેટ કરો"
                            )
                            OutlinedTextField(
                                value = smsTemplateDraft,
                                onValueChange = { if (!isEditorMode) smsTemplateDraft = it },
                                readOnly = isEditorMode,
                                label = { Text("મેન્યુઅલ હાજરી SMS ટેમ્પલેટ") },
                                supportingText = {
                                    Text("ઉપયોગ: {name}, {event}, {date}, {time}, {dress}, {mandir}")
                                },
                                minLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("attendance_sms_template_input")
                            )
                            if (!isEditorMode) {
                                Button(
                                    onClick = { onSaveSmsTemplate(smsTemplateDraft.trim()) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("attendance_save_sms_template_button")
                                ) {
                                    Text("SMS મેસેજ સેવ કરો")
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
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
                    timeText = IntentUtils.currentTime()
                } else {
                    query = code
                }
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showEventDialog) {
        AttendanceEventFormDialog(
            initial = editingEvent,
            onDismiss = { showEventDialog = false },
            onSave = { ev ->
                onSaveEvent(ev) { ok ->
                    if (ok) showEventDialog = false
                }
            }
        )
    }

    editingAttendance?.let { rec ->
        AttendanceEditDialog(
            initial = rec,
            events = events,
            onDismiss = { editingAttendance = null },
            onSave = { updated ->
                onSaveAttendance(updated) { saved ->
                    if (saved != null) editingAttendance = null
                }
            }
        )
    }
}
