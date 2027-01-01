package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.MandirSettings
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.util.IntentUtils

@Composable
fun HomeDashboardScreen(
    totalMembers: Int,
    familyCount: Int,
    niymoCount: Int,
    niymoCompletedCount: Int,
    sevakCount: Int,
    yajmanPaidTotal: Double,
    todayAttendanceCount: Int,
    settings: MandirSettings,
    isEditorMode: Boolean,
    isSyncingSheet: Boolean,
    onNavigate: (AppDestination) -> Unit,
    onQuickSync: () -> Unit
) {
    val sheetLinked = !settings.googleSheetUrl.isNullOrBlank() || !settings.googleSheetWebhookUrl.isNullOrBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_mandir_hero),
                    contentDescription = "SGV Mandir Hero",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.7f))
                            )
                        )
                )
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .size(54.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.sgv_logo),
                        contentDescription = "SGV Gurukul Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.padding(4.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isEditorMode) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (isEditorMode) "એડિટર મોડ" else "એડમિન મોડ",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEditorMode) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = settings.activeUtsavName.ifBlank { "નૂતન મંદિર ઉત્સવ 2026" },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = settings.mandirName.ifBlank { "SGV Mandir" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "આજની તારીખ: ${IntentUtils.todayDate()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Live Google Sheet status bar
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (sheetLinked) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!settings.googleSheetUrl.isNullOrBlank()) onQuickSync()
                        else onNavigate(AppDestination.ADMIN)
                    }
                    .testTag("home_live_sheet_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Google Sheet સિંક",
                        tint = if (sheetLinked) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isSyncingSheet -> "Google Sheet લાઇવ સિંક ચાલુ છે..."
                                sheetLinked -> "Google Sheet લાઇવ સિંક જોડાયેલ"
                                else -> "Google Sheet લિંક જોડો"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val detail = when {
                            !settings.lastSheetPushAt.isNullOrBlank() -> "છેલ્લો પુશ: ${settings.lastSheetPushAt}"
                            !settings.lastSheetSyncAt.isNullOrBlank() -> "છેલ્લો સિંક: ${settings.lastSheetSyncAt} (${settings.lastSheetSyncCount ?: 0})"
                            else -> "લાઇવ ડેટા અપડેટ માટે એડમિનમાંથી લિંક સેટ કરો"
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (sheetLinked) "સિંક" else "સેટ કરો",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // KPI Row 1
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    title = "કુલ સભ્યો",
                    value = "$totalMembers",
                    icon = Icons.Rounded.Groups,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "આજની હાજરી",
                    value = "$todayAttendanceCount",
                    icon = Icons.Rounded.FactCheck,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Row 2
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    title = "યજમાન જમા",
                    value = "₹${yajmanPaidTotal.toInt()}",
                    icon = Icons.Rounded.CurrencyRupee,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    title = "વિશેષ નિયમો",
                    value = "$niymoCount",
                    icon = Icons.Rounded.Gavel,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(
                title = "મુખ્ય વિભાગો",
                subtitle = "તમામ રજીસ્ટ્રેશન, ઉત્સવ અને હાજરી સેવાઓ"
            )
        }

        val modules = listOf(
            ModuleCardData("સભ્ય રજીસ્ટ્રેશન", "$totalMembers સભ્યો • સરનામું", Icons.Rounded.Badge, AppDestination.MEMBERS),
            ModuleCardData("પરિવારના સભ્યો", "$familyCount નોંધાયેલ", Icons.Rounded.FamilyRestroom, AppDestination.FAMILY),
            ModuleCardData("નૂતન મંદિર નિયમો", "$niymoCount નિયમો ($niymoCompletedCount પૂર્ણ)", Icons.Rounded.Gavel, AppDestination.NIYMO),
            ModuleCardData("ઉત્સવ સ્વયંસેવક", "$sevakCount સ્વયંસેવકો", Icons.Rounded.VolunteerActivism, AppDestination.SEVAK),
            ModuleCardData("ઉત્સવ યજમાન", "₹${yajmanPaidTotal.toInt()} જમા", Icons.Rounded.CurrencyRupee, AppDestination.YAJMAN),
            ModuleCardData("સભા/ઉત્સવ હાજરી", "SMS + રિપોર્ટ", Icons.Rounded.HowToReg, AppDestination.ATTENDANCE),
            ModuleCardData("એડમિન અને સિંક", "Google Sheet • UPI", Icons.Rounded.AdminPanelSettings, AppDestination.ADMIN)
        )

        items(count = (modules.size + 1) / 2) { rowIdx ->
            val left = modules[rowIdx * 2]
            val right = modules.getOrNull(rowIdx * 2 + 1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModuleTile(
                    data = left,
                    onClick = { onNavigate(left.destination) },
                    modifier = Modifier.weight(1f)
                )
                if (right != null) {
                    ModuleTile(
                        data = right,
                        onClick = { onNavigate(right.destination) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

private data class ModuleCardData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val destination: AppDestination
)

@Composable
private fun ModuleTile(
    data: ModuleCardData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("home_module_${data.destination.route}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = data.icon,
                    contentDescription = data.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
