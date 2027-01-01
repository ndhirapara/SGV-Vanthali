package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DEFAULT_NIYMO_SMS_TEMPLATE
import com.example.data.model.DisplayMember
import com.example.data.model.MandirSettings
import com.example.data.model.MemberNiymoRecord
import com.example.data.model.NIYMO_REMINDER_FREQUENCIES
import com.example.data.model.NiymoCatalogItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberLookupBar
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.util.IntentUtils

private data class SmsTargetMember(
    val rmId: String,
    val memberName: String,
    val mobile: String,
    val rules: List<MemberNiymoRecord>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NiymoScreen(
    settings: MandirSettings,
    catalogItems: List<NiymoCatalogItem>,
    memberNiymos: List<MemberNiymoRecord>,
    isEditorMode: Boolean,
    searchMembers: (String) -> List<DisplayMember>,
    findMemberExact: (String) -> DisplayMember?,
    onSaveCatalogItem: (NiymoCatalogItem, (Boolean) -> Unit) -> Unit,
    onDeleteCatalogItem: (NiymoCatalogItem) -> Unit,
    onSeedStarterCatalog: () -> Unit,
    onAddMemberNiymos: (DisplayMember, List<NiymoCatalogItem>, String, String?, (Int) -> Unit) -> Unit,
    onToggleCompleted: (MemberNiymoRecord, Boolean, String) -> Unit,
    onMarkReminderSent: (List<MemberNiymoRecord>, String) -> Unit,
    onDeleteMemberNiymo: (MemberNiymoRecord) -> Unit,
    onSaveSmsSettings: (String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val today = remember { IntentUtils.todayDate() }

    // Tab 0 state (Take multiple rules)
    var lookupQuery by remember { mutableStateOf("") }
    var selectedMember by remember { mutableStateOf<DisplayMember?>(null) }
    var selectedCatalogIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var assignNotes by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    // Tab 1 state (Member rules tracking)
    var listSearch by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("બધા") }

    // Dialog states
    var showCatalogDialog by remember { mutableStateOf(false) }
    var editingCatalogItem by remember { mutableStateOf<NiymoCatalogItem?>(null) }
    var smsTarget by remember { mutableStateOf<SmsTargetMember?>(null) }

    // SMS Settings state (Tab 2)
    var smsTemplateDraft by remember(settings.niymoSmsTemplate) {
        mutableStateOf(settings.niymoSmsTemplate?.takeIf { it.isNotBlank() } ?: DEFAULT_NIYMO_SMS_TEMPLATE)
    }
    var smsFrequencyDraft by remember(settings.niymoReminderFrequency) {
        mutableStateOf(settings.niymoReminderFrequency?.takeIf { it.isNotBlank() } ?: "દર અઠવાડિયે")
    }

    val activeCatalog by remember(catalogItems) {
        derivedStateOf { catalogItems.filter { it.active } }
    }
    val completedTotal by remember(memberNiymos) {
        derivedStateOf { memberNiymos.count { it.completed } }
    }
    val pendingTotal by remember(memberNiymos) {
        derivedStateOf { memberNiymos.count { !it.completed } }
    }
    val selectedMemberRules by remember(memberNiymos, selectedMember) {
        derivedStateOf {
            val rmId = selectedMember?.rmId ?: return@derivedStateOf emptyList()
            memberNiymos.filter { it.rmId.equals(rmId, ignoreCase = true) }
        }
    }

    val filteredMemberGroups by remember(memberNiymos, listSearch, statusFilter) {
        derivedStateOf {
            val q = listSearch.trim().lowercase()
            val byStatus = when (statusFilter) {
                "ચાલુ" -> memberNiymos.filter { !it.completed }
                "પૂર્ણ" -> memberNiymos.filter { it.completed }
                else -> memberNiymos
            }
            val matched = if (q.isEmpty()) byStatus else byStatus.filter {
                it.memberName.lowercase().contains(q) ||
                    it.rmId.lowercase().contains(q) ||
                    it.mobile.contains(q) ||
                    it.ruleTitle.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
            matched.groupBy { it.rmId }
        }
    }

    val lookupResults = remember(lookupQuery) { searchMembers(lookupQuery) }
    val activeTemplate = settings.niymoSmsTemplate?.takeIf { it.isNotBlank() } ?: DEFAULT_NIYMO_SMS_TEMPLATE
    val activeFrequency = settings.niymoReminderFrequency?.takeIf { it.isNotBlank() } ?: "દર અઠવાડિયે"

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("નિયમ લો", maxLines = 1) },
                modifier = Modifier.testTag("niymo_tab_assign")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("સભ્ય યાદી (${memberNiymos.size})", maxLines = 1) },
                modifier = Modifier.testTag("niymo_tab_members")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("નિયમ / SMS", maxLines = 1) },
                modifier = Modifier.testTag("niymo_tab_admin")
            )
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .clip(RoundedCornerShape(20.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_niymo_banner),
                            contentDescription = "નૂતન મંદિર નિમિતે વિશેષ નિયમો",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.74f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "નૂતન મંદિર નિમિતે વિશેષ નિયમો",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ભજન-ભક્તિના એકથી વધુ નિયમો પસંદ કરી યાદીમાં ઉમેરો",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionHeader(
                                title = "૧. રજીસ્ટર સભ્ય પસંદ કરો",
                                subtitle = "મોબાઇલ નંબર અથવા QR કોડ સ્કેન દ્વારા"
                            )
                            MemberLookupBar(
                                label = "સભ્ય શોધો *",
                                query = lookupQuery,
                                onQueryChange = { lookupQuery = it },
                                searchResults = lookupResults,
                                selectedMember = selectedMember,
                                onMemberSelected = {
                                    selectedMember = it
                                    lookupQuery = ""
                                    selectedCatalogIds = emptySet()
                                },
                                onClearSelection = {
                                    selectedMember = null
                                    selectedCatalogIds = emptySet()
                                },
                                onScanClick = { showScanner = true },
                                testTagPrefix = "niymo"
                            )
                        }
                    }
                }

                if (selectedMember != null) {
                    val member = selectedMember!!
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
                                    title = "૨. ભજન-ભક્તિના નિયમો પસંદ કરો",
                                    subtitle = "એકથી વધુ નિયમ ટીક કરી સભ્યની યાદીમાં ઉમેરો"
                                )

                                if (activeCatalog.isEmpty()) {
                                    EmptyStateView(
                                        icon = Icons.Rounded.MenuBook,
                                        title = "નિયમોની મુખ્ય યાદી ખાલી છે",
                                        subtitle = "પહેલા 'નિયમ / SMS' ટેબમાંથી એડમિન દ્વારા ભજન-ભક્તિ નિયમો ઉમેરો."
                                    )
                                    OutlinedButton(
                                        onClick = { selectedTab = 2 },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text("નિયમોની યાદી તૈયાર કરો")
                                    }
                                } else {
                                    activeCatalog.forEach { catItem ->
                                        val isChecked = catItem.id in selectedCatalogIds
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            border = BorderStroke(
                                                width = if (isChecked) 1.5.dp else 1.dp,
                                                color = if (isChecked) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.small)
                                                .clickable {
                                                    selectedCatalogIds = if (isChecked) {
                                                        selectedCatalogIds - catItem.id
                                                    } else {
                                                        selectedCatalogIds + catItem.id
                                                    }
                                                }
                                                .testTag("niymo_pick_${catItem.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        selectedCatalogIds = if (checked) {
                                                            selectedCatalogIds + catItem.id
                                                        } else {
                                                            selectedCatalogIds - catItem.id
                                                        }
                                                    }
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = catItem.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    val sub = listOfNotNull(
                                                        catItem.category.takeIf { it.isNotBlank() },
                                                        catItem.defaultTarget?.takeIf { it.isNotBlank() }
                                                    ).joinToString(" • ")
                                                    if (sub.isNotBlank()) {
                                                        Text(
                                                            text = sub,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    if (!catItem.description.isNullOrBlank()) {
                                                        Text(
                                                            text = catItem.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = assignNotes,
                                        onValueChange = { assignNotes = it },
                                        label = { Text("સભ્ય માટે ખાસ નોંધ (વૈકલ્પિક)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {
                                            val chosen = activeCatalog.filter { it.id in selectedCatalogIds }
                                            onAddMemberNiymos(member, chosen, today, assignNotes) { count ->
                                                if (count > 0) {
                                                    selectedCatalogIds = emptySet()
                                                    assignNotes = ""
                                                }
                                            }
                                        },
                                        enabled = selectedCatalogIds.isNotEmpty(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("niymo_add_selected_button")
                                    ) {
                                        Icon(Icons.Rounded.PlaylistAddCheck, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (selectedCatalogIds.isEmpty()) "પસંદ કરેલ નિયમો યાદીમાં ઉમેરો"
                                            else "પસંદ કરેલ ${selectedCatalogIds.size} નિયમો યાદીમાં ઉમેરો"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Show selected member's current rules immediately below
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${member.memberName} ના નિયમો (${selectedMemberRules.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "પૂર્ણ: ${selectedMemberRules.count { it.completed }} • ચાલુ: ${selectedMemberRules.count { !it.completed }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectedMemberRules.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        smsTarget = SmsTargetMember(
                                            rmId = member.rmId,
                                            memberName = member.memberName,
                                            mobile = member.mobile,
                                            rules = selectedMemberRules
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("niymo_selected_member_sms_button")
                                ) {
                                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("SMS")
                                }
                            }
                        }
                    }

                    if (selectedMemberRules.isEmpty()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "આ સભ્યે હજી કોઈ નિયમ લીધો નથી. ઉપરથી ભજન-ભક્તિના નિયમો પસંદ કરી ઉમેરો.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(selectedMemberRules, key = { "sel_${it.id}" }) { rec ->
                            MemberNiymoRowCard(
                                record = rec,
                                isEditorMode = isEditorMode,
                                onToggleComplete = { onToggleCompleted(rec, !rec.completed, today) },
                                onDelete = { onDeleteMemberNiymo(rec) }
                            )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            title = "કુલ નિયમો",
                            value = "${memberNiymos.size}",
                            icon = Icons.Rounded.MenuBook,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "ચાલુ",
                            value = "$pendingTotal",
                            icon = Icons.Rounded.RadioButtonUnchecked,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "પૂર્ણ થયેલ",
                            value = "$completedTotal",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = listSearch,
                        onValueChange = { listSearch = it },
                        label = { Text("સભ્ય અથવા નિયમ શોધો") },
                        placeholder = { Text("નામ, મોબાઇલ, RM ID, નિયમ") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "શોધો") },
                        trailingIcon = {
                            if (listSearch.isNotEmpty()) {
                                IconButton(onClick = { listSearch = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "સાફ કરો")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("niymo_list_search_input")
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("બધા", "ચાલુ", "પૂર્ણ").forEach { status ->
                            FilterChip(
                                selected = statusFilter == status,
                                onClick = { statusFilter = status },
                                label = { Text(status) }
                            )
                        }
                    }
                }

                if (filteredMemberGroups.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.PlaylistAddCheck,
                            title = "કોઈ સભ્ય નિયમ મળ્યો નથી",
                            subtitle = "'નિયમ લો' ટેબમાંથી સભ્ય માટે ભજન-ભક્તિના નિયમો ઉમેરો."
                        )
                    }
                } else {
                    items(filteredMemberGroups.entries.toList(), key = { it.key }) { (_, groupRules) ->
                        val head = groupRules.first()
                        val doneCount = groupRules.count { it.completed }
                        val lastSent = groupRules.mapNotNull { it.lastReminderSentAt?.takeIf { s -> s.isNotBlank() } }.maxOrNull()

                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = head.memberName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "RM: ${head.rmId} • ${head.mobile.ifBlank { "-" }} • પૂર્ણ: $doneCount/${groupRules.size}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!lastSent.isNullOrBlank()) {
                                            Text(
                                                text = "છેલ્લો SMS: $lastSent",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            smsTarget = SmsTargetMember(
                                                rmId = head.rmId,
                                                memberName = head.memberName,
                                                mobile = head.mobile,
                                                rules = memberNiymos.filter { it.rmId == head.rmId }
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("niymo_group_sms_${head.rmId}")
                                    ) {
                                        Icon(Icons.Rounded.Sms, contentDescription = "SMS મોકલો", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("SMS")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                groupRules.forEach { rec ->
                                    MemberNiymoInlineRow(
                                        record = rec,
                                        isEditorMode = isEditorMode,
                                        onToggleComplete = { onToggleCompleted(rec, !rec.completed, today) },
                                        onDelete = { onDeleteMemberNiymo(rec) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Admin Master Rules Catalog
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
                                title = "ભજન-ભક્તિ નિયમોની યાદી (${catalogItems.size})",
                                subtitle = "અહીં તૈયાર કરેલ નિયમોમાંથી સભ્યો એકથી વધુ નિયમ લઈ શકશે"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        editingCatalogItem = null
                                        showCatalogDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("niymo_add_catalog_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("નવો નિયમ ઉમેરો")
                                }
                                if (catalogItems.isEmpty()) {
                                    OutlinedButton(
                                        onClick = onSeedStarterCatalog,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("niymo_seed_catalog_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("ઉદાહરણ ઉમેરો")
                                    }
                                }
                            }
                        }
                    }
                }

                if (catalogItems.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.MenuBook,
                            title = "હજી કોઈ નિયમ ઉમેરાયો નથી",
                            subtitle = "ઉપર 'નવો નિયમ ઉમેરો' અથવા 'ઉદાહરણ ઉમેરો' દબાવી ભજન-ભક્તિ નિયમોની યાદી બનાવો."
                        )
                    }
                } else {
                    items(catalogItems, key = { it.id }) { cat ->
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = cat.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (cat.active) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (cat.active) cat.category else "બંધ",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (!cat.defaultTarget.isNullOrBlank()) {
                                        Text(
                                            text = "લક્ષ્ય: ${cat.defaultTarget}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (!cat.description.isNullOrBlank()) {
                                        Text(
                                            text = cat.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingCatalogItem = cat
                                        showCatalogDialog = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "એડિટ કરો")
                                }
                                IconButton(onClick = { onDeleteCatalogItem(cat) }) {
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

                // SMS Reminder Template Settings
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
                                title = "સમયાંતરે SMS રીમાઇન્ડર સેટિંગ્સ",
                                subtitle = "મેસેજ નિયમો સાથે એડમિન દ્વારા મેન્યુઅલી સેટ કરો"
                            )
                            Text(
                                text = "રીમાઇન્ડર સમયગાળો",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NIYMO_REMINDER_FREQUENCIES.forEach { freq ->
                                    FilterChip(
                                        selected = smsFrequencyDraft == freq,
                                        onClick = { if (!isEditorMode) smsFrequencyDraft = freq },
                                        label = { Text(freq) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = smsTemplateDraft,
                                onValueChange = { if (!isEditorMode) smsTemplateDraft = it },
                                readOnly = isEditorMode,
                                label = { Text("મેન્યુઅલ SMS મેસેજ ટેમ્પલેટ") },
                                supportingText = {
                                    Text("ઉપયોગ: {name} = સભ્યનું નામ, {rules} = લીધેલા નિયમોની યાદી, {mandir} = મંદિરનું નામ")
                                },
                                minLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("niymo_sms_template_input")
                            )
                            if (!isEditorMode) {
                                Button(
                                    onClick = {
                                        onSaveSmsSettings(smsTemplateDraft.trim(), smsFrequencyDraft)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("niymo_save_sms_settings_button")
                                ) {
                                    Text("SMS સેટિંગ્સ સેવ કરો")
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
                    selectedMember = match
                    lookupQuery = ""
                    selectedCatalogIds = emptySet()
                } else {
                    lookupQuery = code
                }
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showCatalogDialog) {
        NiymoCatalogFormDialog(
            initial = editingCatalogItem,
            onDismiss = { showCatalogDialog = false },
            onSave = { item ->
                onSaveCatalogItem(item) { ok ->
                    if (ok) showCatalogDialog = false
                }
            }
        )
    }

    if (smsTarget != null) {
        val target = smsTarget!!
        NiymoSmsReminderDialog(
            memberName = target.memberName,
            mobile = target.mobile,
            mandirName = settings.mandirName,
            frequencyLabel = activeFrequency,
            template = activeTemplate,
            memberRules = target.rules,
            onDismiss = { smsTarget = null },
            onSent = { sentRules ->
                onMarkReminderSent(sentRules, today)
                smsTarget = null
            }
        )
    }
}

@Composable
private fun MemberNiymoRowCard(
    record: MemberNiymoRecord,
    isEditorMode: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (record.completed) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            MemberNiymoInlineRow(
                record = record,
                isEditorMode = isEditorMode,
                onToggleComplete = onToggleComplete,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun MemberNiymoInlineRow(
    record: MemberNiymoRecord,
    isEditorMode: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleComplete,
            modifier = Modifier.testTag("niymo_toggle_done_${record.id}")
        ) {
            Icon(
                imageVector = if (record.completed) Icons.Rounded.CheckCircle
                else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (record.completed) "પૂર્ણ થયેલ" else "પૂર્ણ કરો",
                tint = if (record.completed) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.outline
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.ruleTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (record.completed) TextDecoration.LineThrough else TextDecoration.None
            )
            val meta = buildList {
                add(record.category)
                record.targetNote?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (record.completed && !record.completedDate.isNullOrBlank()) {
                    add("પૂર્ણ: ${record.completedDate}")
                } else {
                    add("શરૂ: ${record.startDate}")
                }
            }.joinToString(" • ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = if (record.completed) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!record.notes.isNullOrBlank()) {
                Text(
                    text = "નોંધ: ${record.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (record.completed) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onToggleComplete)
        ) {
            Text(
                text = if (record.completed) "પૂર્ણ ✓" else "પૂર્ણ કરો",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (record.completed) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "દૂર કરો",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}
