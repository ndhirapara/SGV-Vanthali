package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DisplayMember
import com.example.data.model.FamilyMemberRecord
import com.example.data.model.sanitizeFirestoreDocId

private val IMPORT_RELATIONS = listOf("પોતે", "પત્ની", "પુત્ર", "પુત્રી", "પિતા", "માતા")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportRegMembersToFamilyDialog(
    allRegMembers: List<DisplayMember>,
    existingFamily: List<FamilyMemberRecord>,
    hasWebhook: Boolean,
    isImporting: Boolean,
    progress: Pair<Int, Int>?,
    onDismiss: () -> Unit,
    onConfirm: (
        selectedMembers: List<DisplayMember>,
        defaultRelation: String,
        defaultGender: String?,
        defaultEducation: String?,
        defaultOccupation: String?,
        defaultVanthaliAlumni: String?,
        skipExisting: Boolean,
        pushToSheet: Boolean
    ) -> Unit
) {
    var cityFilter by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("પોતે") }
    var relationExpanded by remember { mutableStateOf(false) }
    var gender by remember { mutableStateOf("પુરૂષ") } // "" = blank
    var vanthaliAlumni by remember { mutableStateOf("") } // "" / "હા" / "ના"
    var defaultEducation by remember { mutableStateOf("") }
    var defaultOccupation by remember { mutableStateOf("") }
    var skipExisting by remember { mutableStateOf(true) }
    var pushToSheet by remember(hasWebhook) { mutableStateOf(hasWebhook) }

    val existingRmIds = remember(existingFamily) {
        existingFamily
            .filter { it.relation == "પોતે" || it.id.startsWith("fam_self_") }
            .map { it.rmId.trim() }
            .toSet()
    }
    val existingIds = remember(existingFamily) {
        existingFamily.map { it.id }.toSet()
    }

    val filteredMembers = remember(allRegMembers, cityFilter) {
        val q = cityFilter.trim().lowercase()
        if (q.isEmpty()) allRegMembers
        else allRegMembers.filter { m ->
            m.city.lowercase().contains(q) ||
                m.memberName.lowercase().contains(q) ||
                m.rmId.lowercase().contains(q)
        }
    }

    val alreadyAddedCount = remember(filteredMembers, existingRmIds, existingIds) {
        filteredMembers.count { m ->
            val safeRm = m.rmId.trim()
            val selfId = sanitizeFirestoreDocId("fam_self_$safeRm", "fam")
            safeRm in existingRmIds || selfId in existingIds
        }
    }
    val pendingCount = (filteredMembers.size - alreadyAddedCount).coerceAtLeast(0)
    val willProcessCount = if (skipExisting) pendingCount else filteredMembers.size

    Dialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isImporting,
            dismissOnClickOutside = !isImporting
        )
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.GroupAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Reg.Member → FamilyMembers ઉમેરો",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "કુલ Reg.Member: ${filteredMembers.size} • પહેલેથી ઉમેરેલા: $alreadyAddedCount • બાકી: $pendingCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "નામ, RM ID, મોબાઇલ, શહેર અને ફોટો આપમેળે Reg.Member માંથી આવી જશે. નીચેના ડિફોલ્ટ ખાલી કોલમમાં ભરાશે (પહેલેથી ભરેલી વિગત બદલાશે નહીં).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                OutlinedTextField(
                    value = cityFilter,
                    onValueChange = { cityFilter = it },
                    label = { Text("ગામ / શહેર / નામ ફિલ્ટર (ખાલી = બધા સભ્યો)") },
                    placeholder = { Text("દા.ત. સુરત, જુનાગઢ, હેમાળ") },
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier.fillMaxWidth().testTag("family_import_filter_input")
                )

                // Default Relation Dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = relation,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ડિફોલ્ટ સંબંધ (Relation)") },
                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(enabled = !isImporting) { relationExpanded = true }
                    )
                    DropdownMenu(
                        expanded = relationExpanded,
                        onDismissRequest = { relationExpanded = false }
                    ) {
                        IMPORT_RELATIONS.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    relation = option
                                    relationExpanded = false
                                }
                            )
                        }
                    }
                }

                // Default Gender
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ડિફોલ્ટ લીંગ (Gender)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "ખાલી રાખો", "પુરૂષ" to "પુરૂષ", "સ્ત્રી" to "સ્ત્રી").forEach { (value, label) ->
                            FilterChip(
                                selected = gender == value,
                                onClick = { if (!isImporting) gender = value },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Default Vanthali Alumni
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "વંથલી ગુરુકુલ ભૂતપૂર્વ વિદ્યાર્થી (ડિફોલ્ટ)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "ખાલી રાખો", "હા" to "હા", "ના" to "ના").forEach { (value, label) ->
                            FilterChip(
                                selected = vanthaliAlumni == value,
                                onClick = { if (!isImporting) vanthaliAlumni = value },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultEducation,
                        onValueChange = { defaultEducation = it },
                        label = { Text("અભ્યાસ (વૈકલ્પિક)") },
                        singleLine = true,
                        enabled = !isImporting,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultOccupation,
                        onValueChange = { defaultOccupation = it },
                        label = { Text("વ્યવસાય (વૈકલ્પિક)") },
                        singleLine = true,
                        enabled = !isImporting,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "માત્ર બાકી રહેલા સભ્યો જ ઉમેરો (Duplicate ટાળો)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = skipExisting,
                        onCheckedChange = { skipExisting = it },
                        enabled = !isImporting
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasWebhook) "Google Sheet (FamilyMembers) પણ તરત અપડેટ કરો"
                        else "Google Sheet અપડેટ માટે Admin માં Webhook URL ઉમેરો",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasWebhook) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pushToSheet && hasWebhook,
                        onCheckedChange = { pushToSheet = it },
                        enabled = hasWebhook && !isImporting
                    )
                }

                if (isImporting) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val (done, total) = progress ?: (0 to willProcessCount.coerceAtLeast(1))
                        val fraction = if (total > 0) done.toFloat() / total.toFloat() else 0f
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (progress != null) "ઉમેરાઈ રહ્યું છે: $done / $total..."
                            else "પ્રોસેસ થઈ રહ્યું છે...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isImporting,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("રદ કરો")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                filteredMembers,
                                relation,
                                gender.ifBlank { null },
                                defaultEducation.ifBlank { null },
                                defaultOccupation.ifBlank { null },
                                vanthaliAlumni.ifBlank { null },
                                skipExisting,
                                pushToSheet && hasWebhook
                            )
                        },
                        enabled = !isImporting && willProcessCount > 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_family_import_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("$willProcessCount સભ્યો ઉમેરો")
                    }
                }
            }
        }
    }
}
