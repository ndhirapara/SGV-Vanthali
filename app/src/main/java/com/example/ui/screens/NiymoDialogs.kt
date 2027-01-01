package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DEFAULT_NIYMO_SMS_TEMPLATE
import com.example.data.model.MemberNiymoRecord
import com.example.data.model.NIYMO_CATEGORY_OPTIONS
import com.example.data.model.NiymoCatalogItem
import com.example.util.IntentUtils

fun buildNiymoReminderMessage(
    template: String,
    memberName: String,
    mandirName: String,
    rules: List<MemberNiymoRecord>
): String {
    val safeTemplate = template.trim().ifBlank { DEFAULT_NIYMO_SMS_TEMPLATE }
    val safeMandir = mandirName.trim().ifBlank { "SGV Mandir" }
    val rulesBlock = if (rules.isEmpty()) {
        "• હાલ કોઈ નિયમ બાકી નથી."
    } else {
        rules.mapIndexed { idx, r ->
            val target = r.targetNote?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val status = if (r.completed) " [પૂર્ણ ✓]" else " [ચાલુ]"
            "${idx + 1}. ${r.ruleTitle}$target$status"
        }.joinToString("\n")
    }

    val hasRulesPlaceholder = safeTemplate.contains("{rules}")
    val rendered = safeTemplate
        .replace("{name}", memberName)
        .replace("{mandir}", safeMandir)
        .replace("{rules}", rulesBlock)

    return if (hasRulesPlaceholder) rendered else "$rendered\n\n$rulesBlock"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NiymoCatalogFormDialog(
    initial: NiymoCatalogItem?,
    onDismiss: () -> Unit,
    onSave: (NiymoCatalogItem) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category?.ifBlank { "ભજન" } ?: "ભજન") }
    var defaultTarget by remember { mutableStateOf(initial?.defaultTarget.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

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
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "નવો ભજન-ભક્તિ નિયમ ઉમેરો" else "નિયમ એડિટ કરો",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("નિયમનું નામ *") },
                    placeholder = { Text("દા.ત. સ્વામિનારાયણ મહામંત્ર માળા") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("niymo_catalog_title_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "પ્રકાર (કેટેગરી)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NIYMO_CATEGORY_OPTIONS.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = defaultTarget,
                    onValueChange = { defaultTarget = it },
                    label = { Text("નિયમનું લક્ષ્ય / પ્રમાણ") },
                    placeholder = { Text("દા.ત. દરરોજ ૫ માળા, દરરોજ ૧ પેજ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("niymo_catalog_target_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("ટૂંકી વિગત (વૈકલ્પિક)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "સભ્યો માટે પસંદગીમાં દર્શાવો (સક્રિય)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("રદ કરો")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                NiymoCatalogItem(
                                    id = initial?.id.orEmpty(),
                                    title = title.trim(),
                                    category = category.trim().ifBlank { "ભજન" },
                                    defaultTarget = defaultTarget.trim().ifBlank { null },
                                    description = description.trim().ifBlank { null },
                                    active = active
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("niymo_catalog_save_button")
                    ) {
                        Text("સેવ કરો")
                    }
                }
            }
        }
    }
}

@Composable
fun NiymoSmsReminderDialog(
    memberName: String,
    mobile: String,
    mandirName: String,
    frequencyLabel: String,
    template: String,
    memberRules: List<MemberNiymoRecord>,
    onDismiss: () -> Unit,
    onSent: (List<MemberNiymoRecord>) -> Unit
) {
    val context = LocalContext.current
    val hasPending = remember(memberRules) { memberRules.any { !it.completed } }
    var includeOnlyPending by remember(memberRules) { mutableStateOf(hasPending) }

    val targetRules = remember(memberRules, includeOnlyPending) {
        if (includeOnlyPending) memberRules.filter { !it.completed } else memberRules
    }

    var messageText by remember(includeOnlyPending, memberRules, template) {
        mutableStateOf(
            buildNiymoReminderMessage(
                template = template,
                memberName = memberName,
                mandirName = mandirName,
                rules = targetRules
            )
        )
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
                .widthIn(max = 540.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "નિયમ રીમાઇન્ડર SMS મોકલો",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$memberName • મો.: ${mobile.ifBlank { "નંબર નથી" }} • સમયગાળો: $frequencyLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = includeOnlyPending,
                        onClick = { includeOnlyPending = true },
                        label = { Text("માત્ર ચાલુ (${memberRules.count { !it.completed }})") }
                    )
                    FilterChip(
                        selected = !includeOnlyPending,
                        onClick = { includeOnlyPending = false },
                        label = { Text("બધા નિયમો (${memberRules.size})") }
                    )
                }
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("SMS મેસેજ (મોકલતા પહેલા ફેરફાર કરી શકો છો)") },
                    minLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("niymo_sms_preview_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            IntentUtils.shareText(context, "$memberName - વિશેષ નિયમો", messageText)
                            onSent(targetRules.ifEmpty { memberRules })
                        },
                        enabled = messageText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("niymo_share_message_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("શેર કરો")
                    }
                    Button(
                        onClick = {
                            IntentUtils.openSmsNotification(context, mobile, messageText)
                            onSent(targetRules.ifEmpty { memberRules })
                        },
                        enabled = mobile.isNotBlank() && messageText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("niymo_send_sms_button")
                    ) {
                        Icon(Icons.Rounded.Sms, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("SMS મોકલો")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("બંધ કરો")
                    }
                }
            }
        }
    }
}
