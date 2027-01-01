package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.EditorEntry
import com.example.data.model.MandirSettings
import com.example.data.model.UserProfile
import com.example.data.remote.GoogleSheetSyncService
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.SectionHeader
import com.example.util.IntentUtils

@Composable
fun AdminSettingsScreen(
    userProfile: UserProfile,
    settings: MandirSettings,
    editors: List<EditorEntry>,
    isEditorMode: Boolean,
    isSyncingSheet: Boolean,
    isPushingSheet: Boolean,
    isBusyTool: Boolean = false,
    stateLocationCount: Int = 0,
    totalMembers: Int,
    familyCount: Int,
    niymoCount: Int,
    sevakCount: Int,
    yajmanCount: Int,
    yajmanPaidTotal: Double,
    attendanceCount: Int,
    onSaveSettings: (MandirSettings, String?) -> Unit,
    onSyncFromSheet: (String) -> Unit,
    onPushAllToSheet: (String) -> Unit,
    onSyncStateTab: () -> Unit = {},
    onLinkPhotosTab: (String) -> Unit = {},
    onMigrateFamilyToMembers: () -> Unit = {},
    onSaveEditor: (EditorEntry) -> Unit,
    onDeleteEditor: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var sheetUrl by remember(settings.googleSheetUrl) { mutableStateOf(settings.googleSheetUrl.orEmpty()) }
    var webhookUrl by remember(settings.googleSheetWebhookUrl) { mutableStateOf(settings.googleSheetWebhookUrl.orEmpty()) }
    var autoSyncEnabled by remember(settings.autoSheetSyncEnabled) { mutableStateOf(settings.autoSheetSyncEnabled != false) }
    var upiId by remember(settings.upiId) { mutableStateOf(settings.upiId) }
    var upiPayee by remember(settings.upiPayeeName) { mutableStateOf(settings.upiPayeeName) }
    var updateVersionCode by remember(settings.latestVersionCode) {
        mutableStateOf((settings.latestVersionCode ?: 0).takeIf { it > 0 }?.toString().orEmpty())
    }
    var updateVersionName by remember(settings.latestVersionName) { mutableStateOf(settings.latestVersionName.orEmpty()) }
    var updateApkUrl by remember(settings.updateApkUrl) { mutableStateOf(settings.updateApkUrl.orEmpty()) }
    var updateNotes by remember(settings.updateNotes) { mutableStateOf(settings.updateNotes.orEmpty()) }
    var forceUpdate by remember(settings.forceUpdate) { mutableStateOf(settings.forceUpdate == true) }
    var showUpdatePreviewDialog by remember { mutableStateOf(false) }
    var pinAttempt by remember { mutableStateOf("") }

    var newEditorName by remember { mutableStateOf("") }
    var newEditorEmail by remember { mutableStateOf("") }

    if (showUpdatePreviewDialog) {
        AppUpdateDialog(
            latestVersionCode = settings.latestVersionCode ?: BuildConfig.VERSION_CODE,
            latestVersionName = settings.latestVersionName.orEmpty(),
            apkUrl = settings.updateApkUrl.orEmpty(),
            releaseNotes = settings.updateNotes.orEmpty(),
            forceUpdate = false,
            onDismiss = { showUpdatePreviewDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile & Editor Mode Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.sgv_logo),
                                contentDescription = "SGV Gurukul Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.padding(3.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userProfile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${userProfile.email} • ${userProfile.role}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("લોગઆઉટ")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))

                    Text(
                        text = "કુલ આંકડા: સભ્યો $totalMembers • પરિવાર $familyCount • નિયમો $niymoCount • સ્વયંસેવક $sevakCount • યજમાન $yajmanCount (₹${yajmanPaidTotal.toInt()}) • હાજરી $attendanceCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditorMode) "એડિટર યુઝર મોડ ચાલુ છે (ડેટા એન્ટ્રી ઍક્સેસ)" else "એડમિન મોડ ચાલુ છે (સંપૂર્ણ ઍક્સેસ)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "એડિટર મોડમાં બધી ડેટા એન્ટ્રી એડ/એડિટ/ડિલીટ થઈ શકે છે; UPI અને એડમિન સેટિંગ્સ સુરક્ષિત રહે છે.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Switch(
                            checked = settings.editorModeActive,
                            onCheckedChange = { wantEditor ->
                                if (wantEditor) {
                                    onSaveSettings(settings.copy(editorModeActive = true), "એડિટર મોડ ચાલુ થયો.")
                                } else {
                                    if (pinAttempt == (settings.editorPin ?: "1234") || userProfile.role == "ADMIN" && (settings.editorPin.isNullOrBlank())) {
                                        onSaveSettings(settings.copy(editorModeActive = false), "એડમિન મોડ ચાલુ થયો.")
                                        pinAttempt = ""
                                    } else {
                                        onSaveSettings(settings, "એડમિન મોડ ખોલવા નીચે સાચો PIN દાખલ કરો.")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("editor_mode_switch")
                        )
                    }

                    if (settings.editorModeActive) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = pinAttempt,
                                onValueChange = { pinAttempt = it },
                                label = { Text("એડમિન PIN (ડિફોલ્ટ: 1234)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (pinAttempt == (settings.editorPin ?: "1234")) {
                                        onSaveSettings(settings.copy(editorModeActive = false), "એડમિન મોડ અનલોક થયો!")
                                        pinAttempt = ""
                                    } else {
                                        onSaveSettings(settings, "ખોટો PIN! ફરી પ્રયત્ન કરો.")
                                    }
                                }
                            ) {
                                Text("અનલોક")
                            }
                        }
                    }
                }
            }
        }

        // LIVE TWO-WAY GOOGLE SHEET SYNC CARD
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
                        title = "Google Sheet લાઇવ ટુ-વે સિંક",
                        subtitle = "શીટમાંથી લાઇવ વાંચો અને એપની દરેક એન્ટ્રી શીટમાં ઓટો-અપડેટ કરો"
                    )

                    OutlinedTextField(
                        value = sheetUrl,
                        onValueChange = { sheetUrl = it },
                        label = { Text("1. Google Sheet લિંક (CSV / Edit URL - ડેટા લાવવા)") },
                        placeholder = { Text("https://docs.google.com/spreadsheets/d/.../edit") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("google_sheet_url_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSyncFromSheet(sheetUrl) },
                            enabled = !isSyncingSheet && sheetUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("sync_from_sheet_button")
                        ) {
                            if (isSyncingSheet) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("શીટમાંથી લાઇવ સિંક")
                            }
                        }
                        if (sheetUrl.isNotBlank()) {
                            IconButton(onClick = { IntentUtils.openUrl(context, sheetUrl) }) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = "શીટ ખોલો")
                            }
                        }
                    }

                    HorizontalDivider()

                    val webhookWarning = remember(webhookUrl) {
                        GoogleSheetSyncService.webhookUrlWarning(webhookUrl)
                    }
                    OutlinedTextField(
                        value = webhookUrl,
                        onValueChange = { webhookUrl = it },
                        label = { Text("2. Apps Script Webhook URL (શીટમાં લાઇવ લખવા)") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        isError = webhookWarning != null,
                        supportingText = webhookWarning?.let { msg ->
                            {
                                Text(
                                    text = msg,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("google_sheet_webhook_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ઓટો લાઇવ સિંક (દરેક એન્ટ્રી પર તરત અપડેટ)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoSyncEnabled,
                            onCheckedChange = {
                                autoSyncEnabled = it
                                val cleanedWebhook = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                                webhookUrl = cleanedWebhook
                                onSaveSettings(
                                    settings.copy(
                                        googleSheetUrl = sheetUrl.trim(),
                                        googleSheetWebhookUrl = cleanedWebhook,
                                        autoSheetSyncEnabled = it
                                    ),
                                    if (it) "ઓટો લાઇવ સિંક ચાલુ થયું." else "ઓટો લાઇવ સિંક બંધ થયું."
                                )
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val cleaned = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                                webhookUrl = cleaned
                                onPushAllToSheet(cleaned)
                            },
                            enabled = !isPushingSheet && webhookUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("push_all_to_sheet_button")
                        ) {
                            if (isPushingSheet) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("બધો ડેટા શીટમાં મોકલો")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                IntentUtils.copyToClipboard(
                                    context,
                                    "SGV Apps Script",
                                    GoogleSheetSyncService.APPS_SCRIPT_TEMPLATE
                                )
                            },
                            modifier = Modifier.testTag("copy_apps_script_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Script કોપી")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onSyncStateTab,
                            enabled = !isBusyTool && webhookUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_sync_state_button")
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("State સિંક ($stateLocationCount)", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cleaned = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                                webhookUrl = cleaned
                                onLinkPhotosTab(cleaned)
                            },
                            enabled = !isBusyTool && webhookUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_link_photos_button")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Photo લિંક", maxLines = 1)
                        }
                    }
                    if (!isEditorMode) {
                        OutlinedButton(
                            onClick = onMigrateFamilyToMembers,
                            enabled = !isBusyTool && familyCount > 0,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_merge_family_button")
                        ) {
                            Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("FamilyMembers ડેટા → રજીસ્ટર સભ્યમાં મર્જ કરો")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "છેલ્લો Pull સિંક: ${settings.lastSheetSyncAt.orEmpty().ifBlank { "હજી નથી" }} (${settings.lastSheetSyncCount ?: 0} સભ્યો)",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "છેલ્લો Push અપડેટ: ${settings.lastSheetPushAt.orEmpty().ifBlank { "હજી નથી" }} • ${settings.lastSheetPushStatus.orEmpty().ifBlank { "Webhook ઉમેરો" }}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "સેટઅપ (Script v7): Google Sheet → Extensions → Apps Script માં 'Select All → Delete' કરી નવી Script v7 પેસ્ટ કરી Save કરો, પછી 'Deploy → Manage deployments → Edit → Version: New version → Deploy' કરો (Execute as: Me, Who has access: Anyone). HTTP 404 આવે તો Manage deployments માંથી ચાલુ Web app URL (.../exec) ફરી કોપી કરીને અહીં સેવ કરો.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (webhookUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val clean = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                                        val sep = if (clean.contains("?")) "&" else "?"
                                        IntentUtils.openUrl(context, "$clean${sep}action=LINK_PHOTOS&subFolder=Members")
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_test_photo_webhook_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Webhook લાઇવ ટેસ્ટ (Script વર્ઝન/ફોલ્ડર જુઓ)")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanedWebhook = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                            webhookUrl = cleanedWebhook
                            onSaveSettings(
                                settings.copy(
                                    googleSheetUrl = sheetUrl.trim(),
                                    googleSheetWebhookUrl = cleanedWebhook,
                                    autoSheetSyncEnabled = autoSyncEnabled
                                ),
                                "Google Sheet લિંક્સ સેવ થઈ ગઈ!"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Google Sheet લિંક્સ સેવ કરો")
                    }
                }
            }
        }

        // UPI Settings only (locked in Editor mode)
        if (!isEditorMode) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(title = "UPI સેટિંગ્સ")
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it },
                            label = { Text("UPI ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_upi_id_input")
                        )
                        OutlinedTextField(
                            value = upiPayee,
                            onValueChange = { upiPayee = it },
                            label = { Text("UPI ટ્રસ્ટ / મેળવનારનું નામ") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_upi_payee_input")
                        )
                        Button(
                            onClick = {
                                val cleanedWebhook = GoogleSheetSyncService.normalizeWebhookUrl(webhookUrl)
                                webhookUrl = cleanedWebhook
                                onSaveSettings(
                                    settings.copy(
                                        upiId = upiId.trim(),
                                        upiPayeeName = upiPayee.trim(),
                                        googleSheetUrl = sheetUrl.trim(),
                                        googleSheetWebhookUrl = cleanedWebhook,
                                        autoSheetSyncEnabled = autoSyncEnabled
                                    ),
                                    "UPI સેટિંગ્સ સેવ થઈ ગયા!"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_admin_settings_button")
                        ) {
                            Text("UPI સેટિંગ્સ સેવ કરો")
                        }
                    }
                }
            }

            // App APK Update Settings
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
                            title = "એપ અપડેટ (APK)",
                            subtitle = "વર્તમાન વર્ઝન: v${BuildConfig.VERSION_NAME} (Code: ${BuildConfig.VERSION_CODE})"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = updateVersionCode,
                                onValueChange = { updateVersionCode = it.filter { ch -> ch.isDigit() } },
                                label = { Text("નવો Version Code") },
                                placeholder = { Text("${BuildConfig.VERSION_CODE + 1}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("apk_version_code_input")
                            )
                            OutlinedTextField(
                                value = updateVersionName,
                                onValueChange = { updateVersionName = it },
                                label = { Text("Version Name") },
                                placeholder = { Text("1.1") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("apk_version_name_input")
                            )
                        }
                        OutlinedTextField(
                            value = updateApkUrl,
                            onValueChange = { updateApkUrl = it },
                            label = { Text("APK ડાઉનલોડ લિંક (https://...)") },
                            placeholder = { Text("https://.../SGV_Mandir_v1.1.apk") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("apk_update_url_input")
                        )
                        OutlinedTextField(
                            value = updateNotes,
                            onValueChange = { updateNotes = it },
                            label = { Text("અપડેટ નોંધ (નવું શું છે)") },
                            modifier = Modifier.fillMaxWidth().testTag("apk_update_notes_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ફરજિયાત અપડેટ (Force Update)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = forceUpdate,
                                onCheckedChange = { forceUpdate = it },
                                modifier = Modifier.testTag("apk_force_update_switch")
                            )
                        }
                        Text(
                            text = "નવું APK બનાવી (વધારેલા Version Code સાથે) Google Drive / Firebase Hosting / GitHub પર અપલોડ કરી તેની https:// લિંક અહીં મુકો. બધા ફોનમાં અપડેટ પોપઅપ આપમેળે દેખાશે.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val code = updateVersionCode.toIntOrNull() ?: 0
                                    val url = updateApkUrl.trim()
                                    if (url.isNotBlank() && !url.startsWith("https://", ignoreCase = true)) {
                                        Toast.makeText(context, "કૃપા કરીને માન્ય https:// લિંક દાખલ કરો.", Toast.LENGTH_LONG).show()
                                        return@Button
                                    }
                                    onSaveSettings(
                                        settings.copy(
                                            latestVersionCode = code,
                                            latestVersionName = updateVersionName.trim(),
                                            updateApkUrl = url,
                                            updateNotes = updateNotes.trim(),
                                            forceUpdate = forceUpdate
                                        ),
                                        "એપ અપડેટ સેટિંગ્સ સેવ થઈ ગયા!"
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("save_app_update_settings_button")
                            ) {
                                Text("અપડેટ સેવ કરો")
                            }
                            OutlinedButton(
                                onClick = {
                                    val latestCode = settings.latestVersionCode ?: 0
                                    val url = settings.updateApkUrl.orEmpty()
                                    if (latestCode > BuildConfig.VERSION_CODE && url.isNotBlank()) {
                                        showUpdatePreviewDialog = true
                                    } else {
                                        Toast.makeText(context, "તમારી એપ લેટેસ્ટ વર્ઝન પર છે ✓", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("check_apk_update_button")
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ચેક કરો")
                            }
                        }
                    }
                }
            }

            // Editor Management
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
                            title = "એડિટર યુઝર મેનેજમેન્ટ",
                            subtitle = "મર્યાદિત ઍક્સેસ ધરાવતા સ્વયંસેવક/ઓપરેટર"
                        )
                        OutlinedTextField(
                            value = newEditorName,
                            onValueChange = { newEditorName = it },
                            label = { Text("એડિટરનું નામ") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newEditorEmail,
                            onValueChange = { newEditorEmail = it },
                            label = { Text("Google ઈમેલ") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveEditor(
                                    EditorEntry(
                                        editorName = newEditorName.trim(),
                                        editorEmail = newEditorEmail.trim(),
                                        role = "EDITOR",
                                        accessEnabled = true
                                    )
                                )
                                newEditorName = ""
                                newEditorEmail = ""
                            },
                            enabled = newEditorName.isNotBlank() && newEditorEmail.contains("@"),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("એડિટર ઉમેરો")
                        }
                    }
                }
            }

            items(editors, key = { it.id }) { ed ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ed.editorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(ed.editorEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = ed.accessEnabled,
                            onCheckedChange = { enabled ->
                                onSaveEditor(ed.copy(accessEnabled = enabled))
                            }
                        )
                        IconButton(onClick = { onDeleteEditor(ed.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "દૂર કરો", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
