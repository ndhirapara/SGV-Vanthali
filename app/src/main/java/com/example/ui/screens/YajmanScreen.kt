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
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.example.data.model.DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE
import com.example.data.model.DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE
import com.example.data.model.DisplayMember
import com.example.data.model.MandirSettings
import com.example.data.model.YajmanRecord
import com.example.data.model.YajmanSevaType
import com.example.data.model.YajmanUtsavItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FaceSearchDialog
import com.example.ui.components.LocalFaceSearchMembers
import com.example.ui.components.MemberLookupBar
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SearchWithScanRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.ui.components.UpiQrPaymentDialog
import com.example.util.IntentUtils
import com.example.util.YajmanReportUtils

private data class YajmanSmsRequest(
    val title: String,
    val yajman: YajmanRecord,
    val initialMessage: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YajmanScreen(
    yajmans: List<YajmanRecord>,
    utsavs: List<YajmanUtsavItem>,
    sevaTypes: List<YajmanSevaType>,
    settings: MandirSettings,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSaveYajman: (YajmanRecord, (YajmanRecord?) -> Unit) -> Unit,
    onDeleteYajman: (YajmanRecord) -> Unit,
    onSaveUtsav: (YajmanUtsavItem, (Boolean) -> Unit) -> Unit,
    onDeleteUtsav: (YajmanUtsavItem) -> Unit,
    onSaveSevaType: (YajmanSevaType, (Boolean) -> Unit) -> Unit,
    onDeleteSevaType: (YajmanSevaType) -> Unit,
    onSaveYajmanSettings: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    // Form state — auto-prefill from Admin-selected Default Utsav
    val activeUtsavs = remember(utsavs) { utsavs.filter { it.active } }
    val defaultUtsav = remember(utsavs, settings.yajmanUtsavName, settings.activeUtsavName) {
        utsavs.firstOrNull { it.isDefault && it.active }?.name
            ?: utsavs.firstOrNull { it.isDefault }?.name
            ?: utsavs.firstOrNull { it.active }?.name
            ?: settings.yajmanUtsavName?.takeIf { it.isNotBlank() }
            ?: settings.activeUtsavName
    }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DisplayMember?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    var utsavName by remember(defaultUtsav) { mutableStateOf(defaultUtsav) }
    var utsavMenuExpanded by remember { mutableStateOf(false) }
    var sevaType by remember { mutableStateOf("") }
    var sevaMenuExpanded by remember { mutableStateOf(false) }
    var pledgedText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf("UPI") }
    var txnRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // List filters
    val faceMembers = LocalFaceSearchMembers.current
    var listSearch by remember { mutableStateOf("") }
    var showListQrScanner by remember { mutableStateOf(false) }
    var showListFaceScanner by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, PARTIAL, PAID

    // Admin settings tab state
    var acceptSmsTemplate by remember(settings.yajmanAcceptSmsTemplate) {
        mutableStateOf(
            settings.yajmanAcceptSmsTemplate?.takeIf { it.isNotBlank() } ?: DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE
        )
    }
    var reminderSmsTemplate by remember(settings.yajmanReminderSmsTemplate) {
        mutableStateOf(
            settings.yajmanReminderSmsTemplate?.takeIf { it.isNotBlank() } ?: DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE
        )
    }

    // Dialog states
    var upiDialogYajman by remember { mutableStateOf<YajmanRecord?>(null) }
    var editingYajman by remember { mutableStateOf<YajmanRecord?>(null) }
    var smsRequest by remember { mutableStateOf<YajmanSmsRequest?>(null) }
    var showUtsavDialog by remember { mutableStateOf(false) }
    var editingUtsav by remember { mutableStateOf<YajmanUtsavItem?>(null) }
    var showSevaTypeDialog by remember { mutableStateOf(false) }
    var editingSevaType by remember { mutableStateOf<YajmanSevaType?>(null) }

    val activeSevaTypes = remember(sevaTypes) { sevaTypes.filter { it.active } }
    val results = remember(query) { searchMembers(query) }

    val totalPledged = remember(yajmans) { yajmans.sumOf { it.pledgedAmount } }
    val totalPaid = remember(yajmans) { yajmans.sumOf { it.paidAmount } }
    val totalPending = (totalPledged - totalPaid).coerceAtLeast(0.0)

    val filteredYajmans = remember(yajmans, listSearch, statusFilter) {
        val q = listSearch.trim().lowercase()
        yajmans.filter { y ->
            val matchStatus = when (statusFilter) {
                "PENDING" -> y.pledgedAmount > y.paidAmount && y.paidAmount <= 0.0
                "PARTIAL" -> y.paidAmount > 0.0 && y.paidAmount < y.pledgedAmount
                "PAID" -> y.paymentStatus == "PAID" || (y.pledgedAmount > 0 && y.paidAmount >= y.pledgedAmount)
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                y.memberName.lowercase().contains(q) ||
                y.rmId.lowercase().contains(q) ||
                y.mobile.contains(q) ||
                y.sevaType.lowercase().contains(q) ||
                y.utsavName.lowercase().contains(q) ||
                y.city.orEmpty().lowercase().contains(q)
            matchStatus && matchQuery
        }
    }

    fun submitRegistration(openAcceptSmsAfterSave: Boolean) {
        val m = selected ?: return
        val pledged = pledgedText.toDoubleOrNull() ?: 0.0
        val paid = paidText.toDoubleOrNull() ?: 0.0
        val status = when {
            paid >= pledged && pledged > 0 -> "PAID"
            paid > 0 -> "PARTIAL"
            else -> "PENDING"
        }
        // Keep receiptNumber internally for Firestore schema compatibility without exposing receipt creation UI
        val internalRef = "SGV-${System.currentTimeMillis() % 1000000}"
        val record = YajmanRecord(
            rmId = m.rmId,
            memberName = m.memberName,
            mobile = m.mobile,
            city = m.city.ifBlank { null },
            utsavName = utsavName.trim().ifBlank { defaultUtsav },
            sevaType = sevaType.trim(),
            pledgedAmount = pledged,
            paidAmount = paid,
            paymentStatus = status,
            paymentMode = paymentMode,
            receiptNumber = internalRef,
            transactionRef = txnRef.trim().ifBlank { null },
            notes = notes.trim().ifBlank { null }
        )
        onSaveYajman(record) { saved ->
            if (saved != null) {
                selected = null
                pledgedText = ""
                paidText = ""
                txnRef = ""
                notes = ""
                if (openAcceptSmsAfterSave) {
                    val body = YajmanReportUtils.buildYajmanSms(
                        template = settings.yajmanAcceptSmsTemplate,
                        fallbackTemplate = DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE,
                        mandirName = settings.mandirName,
                        yajman = saved
                    )
                    smsRequest = YajmanSmsRequest(
                        title = "યજમાન સ્વીકાર SMS",
                        yajman = saved,
                        initialMessage = body
                    )
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("નોંધણી", maxLines = 1) },
                modifier = Modifier.testTag("yajman_tab_register")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("યાદી (${yajmans.size})", maxLines = 1) },
                modifier = Modifier.testTag("yajman_tab_list")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("સેવા / સેટિંગ્સ", maxLines = 1) },
                modifier = Modifier.testTag("yajman_tab_settings")
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                title = "કુલ જમા",
                                value = "₹${totalPaid.toInt()}",
                                icon = Icons.Rounded.CurrencyRupee,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                title = "બાકી રકમ",
                                value = "₹${totalPending.toInt()}",
                                icon = Icons.Rounded.ReceiptLong,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                    title = "યજમાન નોંધણી",
                                    subtitle = "રજીસ્ટર સભ્ય પસંદ કરી યજમાન સેવા નોંધો"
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
                                    testTagPrefix = "yajman"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = utsavName,
                                        onValueChange = { utsavName = it },
                                        label = { Text("ઉત્સવનું નામ *") },
                                        placeholder = { Text("ડિફોલ્ટ ઉત્સવ પસંદ કરો અથવા લખો") },
                                        singleLine = true,
                                        trailingIcon = {
                                            if (activeUtsavs.isNotEmpty()) {
                                                IconButton(onClick = { utsavMenuExpanded = true }) {
                                                    Icon(
                                                        Icons.Rounded.ArrowDropDown,
                                                        contentDescription = "ઉત્સવ પસંદ કરો"
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("yajman_utsav_input")
                                    )
                                    DropdownMenu(
                                        expanded = utsavMenuExpanded,
                                        onDismissRequest = { utsavMenuExpanded = false }
                                    ) {
                                        activeUtsavs.forEach { u ->
                                            DropdownMenuItem(
                                                text = { Text(if (u.isDefault) "★ ${u.name} (ડિફોલ્ટ)" else u.name) },
                                                onClick = {
                                                    utsavName = u.name
                                                    utsavMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                    if (activeUtsavs.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            activeUtsavs.take(6).forEach { u ->
                                                FilterChip(
                                                    selected = utsavName == u.name,
                                                    onClick = { utsavName = u.name },
                                                    label = {
                                                        Text(
                                                            if (u.isDefault) "★ ${u.name}" else u.name,
                                                            maxLines = 1
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = sevaType,
                                        onValueChange = { sevaType = it },
                                        label = { Text("યજમાન સેવાનો પ્રકાર *") },
                                        placeholder = { Text("પસંદ કરો અથવા જાતે લખો") },
                                        singleLine = true,
                                        trailingIcon = {
                                            if (activeSevaTypes.isNotEmpty()) {
                                                IconButton(onClick = { sevaMenuExpanded = true }) {
                                                    Icon(
                                                        Icons.Rounded.ArrowDropDown,
                                                        contentDescription = "સેવા પ્રકાર પસંદ કરો"
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("yajman_seva_type_input")
                                    )
                                    DropdownMenu(
                                        expanded = sevaMenuExpanded,
                                        onDismissRequest = { sevaMenuExpanded = false }
                                    ) {
                                        activeSevaTypes.forEach { st ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (st.defaultAmount > 0.0) "${st.name} (₹${st.defaultAmount.toInt()})"
                                                        else st.name
                                                    )
                                                },
                                                onClick = {
                                                    sevaType = st.name
                                                    if (st.defaultAmount > 0.0) {
                                                        pledgedText = st.defaultAmount.toInt().toString()
                                                    }
                                                    sevaMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                    if (activeSevaTypes.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            activeSevaTypes.take(8).forEach { st ->
                                                FilterChip(
                                                    selected = sevaType == st.name,
                                                    onClick = {
                                                        sevaType = st.name
                                                        if (st.defaultAmount > 0.0) {
                                                            pledgedText = st.defaultAmount.toInt().toString()
                                                        }
                                                    },
                                                    label = {
                                                        Text(
                                                            if (st.defaultAmount > 0.0) "${st.name} ₹${st.defaultAmount.toInt()}"
                                                            else st.name,
                                                            maxLines = 1
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = pledgedText,
                                        onValueChange = { pledgedText = it.filter { c -> c.isDigit() || c == '.' } },
                                        label = { Text("લખાયેલ રકમ ₹ *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("yajman_pledged_input")
                                    )
                                    OutlinedTextField(
                                        value = paidText,
                                        onValueChange = { paidText = it.filter { c -> c.isDigit() || c == '.' } },
                                        label = { Text("જમા રકમ ₹") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("yajman_paid_input")
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("UPI", "CASH", "BANK", "CHEQUE").forEach { mode ->
                                        FilterChip(
                                            selected = paymentMode == mode,
                                            onClick = { paymentMode = mode },
                                            label = { Text(mode) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = txnRef,
                                    onValueChange = { txnRef = it },
                                    label = { Text("UTR / ટ્રાન્ઝેક્શન રેફરન્સ (વૈકલ્પિક)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text("નોંધ (વૈકલ્પિક)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                val canSave = selected != null &&
                                    sevaType.isNotBlank() &&
                                    (pledgedText.toDoubleOrNull() ?: 0.0) > 0.0

                                Button(
                                    onClick = { submitRegistration(openAcceptSmsAfterSave = false) },
                                    enabled = canSave,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("yajman_save_button")
                                ) {
                                    Text("યજમાન નોંધણી કરો")
                                }
                                OutlinedButton(
                                    onClick = { submitRegistration(openAcceptSmsAfterSave = true) },
                                    enabled = canSave,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("yajman_save_with_sms_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("નોંધણી + સ્વીકાર SMS")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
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
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "યજમાન યાદી (${filteredYajmans.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Button(
                                        onClick = {
                                            val label = when (statusFilter) {
                                                "PENDING" -> "બાકી રકમ"
                                                "PARTIAL" -> "આંશિક જમા"
                                                "PAID" -> "ચૂકવાયેલ"
                                                else -> "બધા યજમાન"
                                            }
                                            YajmanReportUtils.exportYajmanPdf(
                                                context = context,
                                                mandirName = settings.mandirName,
                                                filterLabel = label,
                                                yajmans = filteredYajmans
                                            )
                                        },
                                        enabled = filteredYajmans.isNotEmpty(),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("yajman_pdf_report_button")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF રિપોર્ટ")
                                    }
                                }
                                SearchWithScanRow(
                                    query = listSearch,
                                    onQueryChange = { listSearch = it },
                                    label = "RM / મોબાઇલ / નામ / સેવા",
                                    onFaceScanClick = { showListFaceScanner = true },
                                    onQrScanClick = { showListQrScanner = true },
                                    faceContentDescription = "ફેસ સ્કેનથી યજમાન શોધો",
                                    qrContentDescription = "QR સ્કેનથી યજમાન શોધો",
                                    searchTestTag = "yajman_list_search_input",
                                    faceTestTag = "yajman_list_face_scan_button",
                                    qrTestTag = "yajman_list_qr_scan_button"
                                )
                                if (showListQrScanner) {
                                    QrScannerDialog(
                                        onResult = { code ->
                                            val exact = findMemberExact(code)
                                            listSearch = exact?.rmId ?: code
                                            showListQrScanner = false
                                        },
                                        onDismiss = { showListQrScanner = false }
                                    )
                                }
                                if (showListFaceScanner) {
                                    FaceSearchDialog(
                                        members = faceMembers,
                                        onMemberSelected = { matched ->
                                            listSearch = matched.rmId
                                            showListFaceScanner = false
                                        },
                                        onDismiss = { showListFaceScanner = false }
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "ALL" to "બધા",
                                        "PENDING" to "બાકી",
                                        "PARTIAL" to "આંશિક",
                                        "PAID" to "ચૂકવાયેલ"
                                    ).forEach { (key, lbl) ->
                                        FilterChip(
                                            selected = statusFilter == key,
                                            onClick = { statusFilter = key },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredYajmans.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.CurrencyRupee,
                                title = "કોઈ યજમાન મળ્યા નથી",
                                subtitle = "નોંધણી ટેબમાંથી રજીસ્ટર સભ્ય પસંદ કરી યજમાન સેવા નોંધો."
                            )
                        }
                    } else {
                        items(filteredYajmans, key = { it.id }) { y ->
                            val balance = (y.pledgedAmount - y.paidAmount).coerceAtLeast(0.0)
                            val statusLabel = when (y.paymentStatus) {
                                "PAID" -> "ચૂકવાયેલ"
                                "PARTIAL" -> "આંશિક"
                                else -> "બાકી"
                            }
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = y.memberName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${y.sevaType} • ${y.utsavName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "RM: ${y.rmId} • મો: ${y.mobile}${if (!y.city.isNullOrBlank()) " • ${y.city}" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = when (y.paymentStatus) {
                                                "PAID" -> MaterialTheme.colorScheme.tertiaryContainer
                                                "PARTIAL" -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.errorContainer
                                            }
                                        ) {
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Text(
                                        text = "લખાયેલ: ₹${y.pledgedAmount.toInt()} • જમા: ₹${y.paidAmount.toInt()} • બાકી: ₹${balance.toInt()} (${y.paymentMode})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (balance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )

                                    if (!y.notes.isNullOrBlank()) {
                                        Text(
                                            text = "નોંધ: ${y.notes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                smsRequest = YajmanSmsRequest(
                                                    title = "યજમાન સ્વીકાર SMS",
                                                    yajman = y,
                                                    initialMessage = YajmanReportUtils.buildYajmanSms(
                                                        template = settings.yajmanAcceptSmsTemplate,
                                                        fallbackTemplate = DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE,
                                                        mandirName = settings.mandirName,
                                                        yajman = y
                                                    )
                                                )
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("yajman_accept_sms_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("સ્વીકાર SMS")
                                        }

                                        if (balance > 0) {
                                            Button(
                                                onClick = {
                                                    smsRequest = YajmanSmsRequest(
                                                        title = "બાકી રકમ રીમાઇન્ડર SMS",
                                                        yajman = y,
                                                        initialMessage = YajmanReportUtils.buildYajmanSms(
                                                            template = settings.yajmanReminderSmsTemplate,
                                                            fallbackTemplate = DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE,
                                                            mandirName = settings.mandirName,
                                                            yajman = y
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("yajman_reminder_sms_button")
                                            ) {
                                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("રીમાઇન્ડ SMS")
                                            }

                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    onSaveYajman(
                                                        y.copy(paidAmount = y.pledgedAmount, paymentStatus = "PAID")
                                                    ) {}
                                                },
                                                label = { Text("પૂરું જમા") }
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingYajman = y },
                                            modifier = Modifier.testTag("yajman_edit_button")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "એડિટ કરો", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = { upiDialogYajman = y },
                                            modifier = Modifier.testTag("yajman_upi_qr_button")
                                        ) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = "UPI QR", tint = MaterialTheme.colorScheme.tertiary)
                                        }
                                        IconButton(
                                            onClick = { onDeleteYajman(y) },
                                            modifier = Modifier.testTag("yajman_delete_button")
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "ડિલીટ કરો", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isEditorMode) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "એડિટર મોડ ચાલુ છે — ઉત્સવ, સેવા પ્રકાર અને યજમાન એડ/એડિટ/ડિલીટ કરી શકાશે; SMS ટેમ્પલેટ ફક્ત એડમિન બદલી શકે છે.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Admin Yajman Utsav Master List (Add/Edit/Delete + Default Selection)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ઉત્સવનું નામ (${utsavs.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "તારા (★) પર ક્લિક કરી ડિફોલ્ટ ઉત્સવ પસંદ કરો",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    editingUtsav = null
                                    showUtsavDialog = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("add_yajman_utsav_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ઉત્સવ ઉમેરો")
                            }
                        }
                    }

                    if (utsavs.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.StarOutline,
                                title = "હજી કોઈ ઉત્સવ ઉમેરેલ નથી",
                                subtitle = "ઉપરના 'ઉત્સવ ઉમેરો' બટનથી ઉત્સવનું નામ ઉમેરો અને ડિફોલ્ટ સેટ કરો."
                            )
                        }
                    } else {
                        items(utsavs, key = { it.id }) { u ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (u.isDefault) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (!u.isDefault) {
                                                onSaveUtsav(u.copy(isDefault = true, active = true)) {}
                                            }
                                        },
                                        modifier = Modifier.testTag("yajman_utsav_star_button")
                                    ) {
                                        Icon(
                                            imageVector = if (u.isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = if (u.isDefault) "ડિફોલ્ટ ઉત્સવ" else "ડિફોલ્ટ બનાવો",
                                            tint = if (u.isDefault) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = u.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (u.isDefault) "ડિફોલ્ટ" else "સામાન્ય")
                                                append(if (u.active) " • સક્રિય" else " • નિષ્ક્રિય")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (u.isDefault) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!u.notes.isNullOrBlank()) {
                                            Text(
                                                text = u.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingUtsav = u
                                        showUtsavDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "એડિટ કરો", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteUtsav(u) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "ડિલીટ કરો", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    // Admin Manual SMS Templates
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
                                    title = "SMS મેસેજ સેટિંગ્સ",
                                    subtitle = "એડમિન મેન્યુઅલ સેટ કરી શકે"
                                )
                                OutlinedTextField(
                                    value = acceptSmsTemplate,
                                    onValueChange = { acceptSmsTemplate = it },
                                    enabled = !isEditorMode,
                                    label = { Text("યજમાન સ્વીકાર SMS ટેમ્પલેટ") },
                                    supportingText = { Text("પ્લેસહોલ્ડર: {name}, {utsav}, {seva}, {pledged}, {paid}, {balance}, {mandir}") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_yajman_accept_sms_input")
                                )
                                OutlinedTextField(
                                    value = reminderSmsTemplate,
                                    onValueChange = { reminderSmsTemplate = it },
                                    enabled = !isEditorMode,
                                    label = { Text("બાકી રકમ રીમાઇન્ડર SMS ટેમ્પલેટ") },
                                    supportingText = { Text("પ્લેસહોલ્ડર: {name}, {utsav}, {seva}, {pledged}, {paid}, {balance}, {mandir}") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_yajman_reminder_sms_input")
                                )
                                if (!isEditorMode) {
                                    Button(
                                        onClick = {
                                            onSaveYajmanSettings(
                                                defaultUtsav,
                                                acceptSmsTemplate.trim(),
                                                reminderSmsTemplate.trim()
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("save_yajman_settings_button")
                                    ) {
                                        Text("SMS સેટિંગ્સ સેવ કરો")
                                    }
                                }
                            }
                        }
                    }

                    // Admin Seva Type Catalog
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "યજમાન સેવા પ્રકાર (${sevaTypes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = {
                                    editingSevaType = null
                                    showSevaTypeDialog = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("add_yajman_seva_type_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("સેવા ઉમેરો")
                            }
                        }
                    }

                    if (sevaTypes.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.CurrencyRupee,
                                title = "હજી કોઈ સેવા પ્રકાર ઉમેરેલ નથી",
                                subtitle = "ઉપરના 'સેવા ઉમેરો' બટનથી યજમાન સેવાના પ્રકાર ઉમેરો."
                            )
                        }
                    } else {
                        items(sevaTypes, key = { it.id }) { st ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (st.defaultAmount > 0.0) "ડિફોલ્ટ: ₹${st.defaultAmount.toInt()}" else "રકમ: મેન્યુઅલ")
                                                append(if (st.active) " • સક્રિય" else " • નિષ્ક્રિય")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!st.notes.isNullOrBlank()) {
                                            Text(
                                                text = st.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingSevaType = st
                                        showSevaTypeDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "એડિટ કરો", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteSevaType(st) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "ડિલીટ કરો", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (upiDialogYajman != null) {
        val y = upiDialogYajman!!
        val payable = (y.pledgedAmount - y.paidAmount).takeIf { it > 0 } ?: y.pledgedAmount
        UpiQrPaymentDialog(
            payeeName = settings.upiPayeeName.ifBlank { "SGV Mandir Trust" },
            upiId = settings.upiId.ifBlank { "sgvmandir@upi" },
            amount = payable,
            note = "${y.sevaType} (${y.utsavName})",
            onDismiss = { upiDialogYajman = null }
        )
    }

    if (editingYajman != null) {
        YajmanEditDialog(
            yajman = editingYajman!!,
            utsavs = utsavs,
            sevaTypes = sevaTypes,
            onSave = { updated ->
                onSaveYajman(updated) { saved ->
                    if (saved != null) editingYajman = null
                }
            },
            onDismiss = { editingYajman = null }
        )
    }

    if (showUtsavDialog) {
        YajmanUtsavFormDialog(
            initial = editingUtsav,
            onSave = { item ->
                onSaveUtsav(item) { ok ->
                    if (ok) {
                        showUtsavDialog = false
                        editingUtsav = null
                    }
                }
            },
            onDismiss = {
                showUtsavDialog = false
                editingUtsav = null
            }
        )
    }

    if (smsRequest != null) {
        val req = smsRequest!!
        YajmanSmsDialog(
            title = req.title,
            recipientName = req.yajman.memberName,
            mobile = req.yajman.mobile,
            initialMessage = req.initialMessage,
            onSendSms = { body ->
                IntentUtils.openSmsNotification(context, req.yajman.mobile, body)
                smsRequest = null
            },
            onShareText = { body ->
                IntentUtils.shareText(context, req.title, body)
            },
            onDismiss = { smsRequest = null }
        )
    }

    if (showSevaTypeDialog) {
        YajmanSevaTypeFormDialog(
            initial = editingSevaType,
            onSave = { item ->
                onSaveSevaType(item) { ok ->
                    if (ok) {
                        showSevaTypeDialog = false
                        editingSevaType = null
                    }
                }
            },
            onDismiss = {
                showSevaTypeDialog = false
                editingSevaType = null
            }
        )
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
