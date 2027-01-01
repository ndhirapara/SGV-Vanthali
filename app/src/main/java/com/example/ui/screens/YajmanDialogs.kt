package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.data.model.YajmanRecord
import com.example.data.model.YajmanSevaType
import com.example.data.model.YajmanUtsavItem

@Composable
fun YajmanUtsavFormDialog(
    initial: YajmanUtsavItem?,
    onSave: (YajmanUtsavItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var isDefault by remember(initial) { mutableStateOf(initial?.isDefault ?: false) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "નવો ઉત્સવ ઉમેરો" else "ઉત્સવ એડિટ કરો") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ઉત્સવનું નામ *") },
                    placeholder = { Text("દા.ત. પ્રાણ પ્રતિષ્ઠા મહોત્સવ 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("yajman_utsav_dialog_name_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("નોંધ (વૈકલ્પિક)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ડિફોલ્ટ ઉત્સવ રાખો", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isDefault,
                        onCheckedChange = { isDefault = it },
                        modifier = Modifier.testTag("yajman_utsav_default_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("યાદીમાં સક્રિય રાખો", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: YajmanUtsavItem()).copy(
                            name = name.trim(),
                            isDefault = isDefault,
                            active = active,
                            notes = notes.trim().ifBlank { null }
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("yajman_utsav_dialog_save_button")
            ) {
                Text("સેવ કરો")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("રદ કરો") }
        }
    )
}

@Composable
fun YajmanSevaTypeFormDialog(
    initial: YajmanSevaType?,
    onSave: (YajmanSevaType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var defaultAmtText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.defaultAmount > 0.0) initial.defaultAmount.toInt().toString() else ""
        )
    }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "નવો સેવા પ્રકાર ઉમેરો" else "સેવા પ્રકાર એડિટ કરો") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("સેવા પ્રકારનું નામ *") },
                    placeholder = { Text("દા.ત. મહાપ્રસાદ યજમાન") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("yajman_seva_type_name_input")
                )
                OutlinedTextField(
                    value = defaultAmtText,
                    onValueChange = { defaultAmtText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("ડિફોલ્ટ રકમ ₹ (વૈકલ્પિક)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("yajman_seva_type_amount_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("નોંધ (વૈકલ્પિક)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("યાદીમાં સક્રિય રાખો", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = defaultAmtText.toDoubleOrNull() ?: 0.0
                    onSave(
                        (initial ?: YajmanSevaType()).copy(
                            name = name.trim(),
                            defaultAmount = amt.coerceAtLeast(0.0),
                            active = active,
                            notes = notes.trim().ifBlank { null }
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("yajman_seva_type_save_button")
            ) {
                Text("સેવ કરો")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("રદ કરો") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YajmanEditDialog(
    yajman: YajmanRecord,
    utsavs: List<YajmanUtsavItem>,
    sevaTypes: List<YajmanSevaType>,
    onSave: (YajmanRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var utsavName by remember(yajman) { mutableStateOf(yajman.utsavName) }
    var sevaType by remember(yajman) { mutableStateOf(yajman.sevaType) }
    var pledgedText by remember(yajman) { mutableStateOf(yajman.pledgedAmount.toInt().toString()) }
    var paidText by remember(yajman) { mutableStateOf(yajman.paidAmount.toInt().toString()) }
    var paymentMode by remember(yajman) { mutableStateOf(yajman.paymentMode) }
    var txnRef by remember(yajman) { mutableStateOf(yajman.transactionRef.orEmpty()) }
    var notes by remember(yajman) { mutableStateOf(yajman.notes.orEmpty()) }
    var utsavMenuExpanded by remember { mutableStateOf(false) }
    var sevaMenuExpanded by remember { mutableStateOf(false) }

    val activeUtsavs = remember(utsavs) { utsavs.filter { it.active } }
    val activeSevaTypes = remember(sevaTypes) { sevaTypes.filter { it.active } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("યજમાન વિગત એડિટ કરો") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${yajman.memberName} (RM: ${yajman.rmId})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Column {
                    OutlinedTextField(
                        value = utsavName,
                        onValueChange = { utsavName = it },
                        label = { Text("ઉત્સવનું નામ *") },
                        singleLine = true,
                        trailingIcon = {
                            if (activeUtsavs.isNotEmpty()) {
                                IconButton(onClick = { utsavMenuExpanded = true }) {
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "ઉત્સવ પસંદ કરો")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("yajman_edit_utsav_input")
                    )
                    DropdownMenu(
                        expanded = utsavMenuExpanded,
                        onDismissRequest = { utsavMenuExpanded = false }
                    ) {
                        activeUtsavs.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(if (u.isDefault) "★ ${u.name}" else u.name) },
                                onClick = {
                                    utsavName = u.name
                                    utsavMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Column {
                    OutlinedTextField(
                        value = sevaType,
                        onValueChange = { sevaType = it },
                        label = { Text("યજમાન સેવાનો પ્રકાર *") },
                        singleLine = true,
                        trailingIcon = {
                            if (activeSevaTypes.isNotEmpty()) {
                                IconButton(onClick = { sevaMenuExpanded = true }) {
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "સેવા પ્રકાર પસંદ કરો")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("yajman_edit_seva_input")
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
                                    if (st.defaultAmount > 0.0 && pledgedText.isBlank()) {
                                        pledgedText = st.defaultAmount.toInt().toString()
                                    }
                                    sevaMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pledgedText,
                        onValueChange = { pledgedText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("લખાયેલ રકમ ₹ *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("yajman_edit_pledged_input")
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("જમા રકમ ₹") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("yajman_edit_paid_input")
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
                    label = { Text("UTR / ટ્રાન્ઝેક્શન રેફરન્સ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("નોંધ (વૈકલ્પિક)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pledged = pledgedText.toDoubleOrNull() ?: 0.0
                    val paid = paidText.toDoubleOrNull() ?: 0.0
                    val status = when {
                        paid >= pledged && pledged > 0 -> "PAID"
                        paid > 0 -> "PARTIAL"
                        else -> "PENDING"
                    }
                    onSave(
                        yajman.copy(
                            utsavName = utsavName.trim(),
                            sevaType = sevaType.trim(),
                            pledgedAmount = pledged,
                            paidAmount = paid,
                            paymentStatus = status,
                            paymentMode = paymentMode,
                            transactionRef = txnRef.trim().ifBlank { null },
                            notes = notes.trim().ifBlank { null }
                        )
                    )
                },
                enabled = utsavName.isNotBlank() && sevaType.isNotBlank() && (pledgedText.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.testTag("yajman_edit_save_button")
            ) {
                Text("અપડેટ કરો")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("રદ કરો") }
        }
    )
}

@Composable
fun YajmanSmsDialog(
    title: String,
    recipientName: String,
    mobile: String,
    initialMessage: String,
    onSendSms: (String) -> Unit,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var message by remember(initialMessage) { mutableStateOf(initialMessage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "મેળવનાર: $recipientName ($mobile)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("મેસેજ (જરૂર મુજબ બદલી શકો)") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("yajman_sms_body_input")
                )
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = { onShareText(message) },
                    enabled = message.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("અન્ય એપથી શેર કરો")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendSms(message) },
                enabled = message.isNotBlank() && mobile.isNotBlank(),
                modifier = Modifier.testTag("yajman_sms_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("SMS મોકલો")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("બંધ કરો") }
        }
    )
}
