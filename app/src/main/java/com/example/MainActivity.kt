package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.GoogleAuthHelper
import com.example.data.model.AppDestination
import com.example.data.model.DisplayMember
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FamilyMembersScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.NiymoScreen
import com.example.ui.screens.SevakScreen
import com.example.ui.screens.YajmanScreen
import androidx.compose.runtime.mutableIntStateOf
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.LocalFaceSearchMembers
import com.example.ui.components.LocalSheetWebhookUrl
import com.example.ui.theme.SGVMandirTheme
import com.example.ui.viewmodel.MandirViewModel
import com.example.util.IntentUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SGVMandirTheme {
                SGVMandirRoot()
            }
        }
    }
}

@Composable
private fun SGVMandirRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            isSigningIn = true
            GoogleAuthHelper.attemptAutoSignIn(context).onSuccess { user ->
                currentUser = user
            }
            isSigningIn = false
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isLoading = isSigningIn,
            errorMessage = authError,
            onGoogleSignIn = {
                scope.launch {
                    isSigningIn = true
                    authError = null
                    GoogleAuthHelper.onGoogleSignInClicked(context)
                        .onSuccess { signedIn -> currentUser = signedIn }
                        .onFailure { err -> authError = err.message ?: "સાઇન-ઇન નિષ્ફળ ગયું." }
                    isSigningIn = false
                }
            }
        )
    } else {
        key(user.uid) {
            val app = context.applicationContext as Application
            val vm: MandirViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer { MandirViewModel(app = app, user = user) }
                }
            )
            MandirAppShell(
                viewModel = vm,
                onSignOut = {
                    scope.launch {
                        GoogleAuthHelper.signOut(context)
                        currentUser = null
                    }
                }
            )
        }
    }
}

private data class NavItem(val dest: AppDestination, val icon: ImageVector)

private val primaryNavItems = listOf(
    NavItem(AppDestination.HOME, Icons.Rounded.Home),
    NavItem(AppDestination.MEMBERS, Icons.Rounded.Badge),
    NavItem(AppDestination.ATTENDANCE, Icons.Rounded.HowToReg),
    NavItem(AppDestination.YAJMAN, Icons.Rounded.CurrencyRupee),
    NavItem(AppDestination.ADMIN, Icons.Rounded.AdminPanelSettings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MandirAppShell(
    viewModel: MandirViewModel,
    onSignOut: () -> Unit
) {
    var currentDest by remember { mutableStateOf(AppDestination.HOME) }
    var familyPreselected by remember { mutableStateOf<DisplayMember?>(null) }
    var memberToEditImmediately by remember { mutableStateOf<DisplayMember?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val members by viewModel.displayMembers.collectAsStateWithLifecycle()
    val stateLocations by viewModel.stateLocations.collectAsStateWithLifecycle()
    val family by viewModel.familyMembers.collectAsStateWithLifecycle()
    val resolvedFamily by viewModel.resolvedFamilyMembers.collectAsStateWithLifecycle()
    val niymos by viewModel.niymoConsents.collectAsStateWithLifecycle()
    val niymoCatalog by viewModel.niymoCatalog.collectAsStateWithLifecycle()
    val memberNiymos by viewModel.memberNiymos.collectAsStateWithLifecycle()
    val sevaks by viewModel.sevaks.collectAsStateWithLifecycle()
    val sevakAttendance by viewModel.sevakAttendance.collectAsStateWithLifecycle()
    val yajmans by viewModel.yajmans.collectAsStateWithLifecycle()
    val yajmanUtsavs by viewModel.yajmanUtsavs.collectAsStateWithLifecycle()
    val yajmanSevaTypes by viewModel.yajmanSevaTypes.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val attendanceEvents by viewModel.attendanceEvents.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val editors by viewModel.editors.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isEditorMode by viewModel.isEditorMode.collectAsStateWithLifecycle()
    val isSyncingSheet by viewModel.isSyncingSheet.collectAsStateWithLifecycle()
    val isPushingSheet by viewModel.isPushingSheet.collectAsStateWithLifecycle()
    val isBulkImportingFamily by viewModel.isBulkImportingFamily.collectAsStateWithLifecycle()
    val isMigratingOrLinking by viewModel.isMigratingOrLinking.collectAsStateWithLifecycle()
    val drivePhotoItems by viewModel.drivePhotoItems.collectAsStateWithLifecycle()
    val unmatchedDrivePhotos by viewModel.unmatchedDrivePhotos.collectAsStateWithLifecycle()
    val lastPhotoLinkSummary by viewModel.lastPhotoLinkSummary.collectAsStateWithLifecycle()
    val showDriveLinkerDialog by viewModel.showDriveLinkerDialog.collectAsStateWithLifecycle()
    val familyImportProgress by viewModel.familyImportProgress.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    LaunchedEffect(showDriveLinkerDialog) {
        if (showDriveLinkerDialog && currentDest != AppDestination.MEMBERS) {
            currentDest = AppDestination.MEMBERS
        }
    }

    val today = remember { IntentUtils.todayDate() }
    val todayAttCount = remember(attendance, today) { attendance.count { it.date == today } }
    val yajmanPaidTotal = remember(yajmans) { yajmans.sumOf { it.paidAmount } }
    val niymoCompletedCount = remember(memberNiymos) { memberNiymos.count { it.completed } }

    var dismissedUpdateCode by remember { mutableIntStateOf(0) }
    val latestUpdateCode = settings.latestVersionCode ?: 0
    val latestUpdateUrl = settings.updateApkUrl.orEmpty()
    val hasApkUpdate = latestUpdateCode > BuildConfig.VERSION_CODE && latestUpdateUrl.startsWith("https://", ignoreCase = true)

    if (hasApkUpdate && (settings.forceUpdate == true || dismissedUpdateCode != latestUpdateCode)) {
        AppUpdateDialog(
            latestVersionCode = latestUpdateCode,
            latestVersionName = settings.latestVersionName.orEmpty(),
            apkUrl = latestUpdateUrl,
            releaseNotes = settings.updateNotes.orEmpty(),
            forceUpdate = settings.forceUpdate == true,
            onDismiss = { dismissedUpdateCode = latestUpdateCode }
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentDest != AppDestination.HOME) {
        BackHandler {
            familyPreselected = null
            currentDest = AppDestination.HOME
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(snackbarData = data)
                }
            },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                shadowElevation = 1.dp,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.sgv_logo),
                                    contentDescription = "SGV Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.padding(2.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (currentDest == AppDestination.HOME) settings.mandirName.ifBlank { "SGV Mandir" }
                                else currentDest.labelGu,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    navigationIcon = {
                        if (currentDest != AppDestination.HOME) {
                            IconButton(onClick = {
                                familyPreselected = null
                                currentDest = AppDestination.HOME
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "પાછા જાઓ")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        primaryNavItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentDest == item.dest,
                                onClick = {
                                    familyPreselected = null
                                    currentDest = item.dest
                                },
                                icon = { Icon(item.icon, contentDescription = item.dest.labelGu) },
                                label = { Text(item.dest.labelGu, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        primaryNavItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentDest == item.dest,
                                onClick = {
                                    familyPreselected = null
                                    currentDest = item.dest
                                },
                                icon = { Icon(item.icon, contentDescription = item.dest.labelGu) },
                                label = { Text(item.dest.labelGu, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)

                    Box(modifier = contentModifier) {
                        CompositionLocalProvider(
                            LocalFaceSearchMembers provides members,
                            LocalSheetWebhookUrl provides settings.googleSheetWebhookUrl.orEmpty()
                        ) {
                        when (currentDest) {
                            AppDestination.HOME -> HomeDashboardScreen(
                                totalMembers = members.size,
                                familyCount = family.size,
                                niymoCount = memberNiymos.size,
                                niymoCompletedCount = niymoCompletedCount,
                                sevakCount = sevaks.size,
                                yajmanPaidTotal = yajmanPaidTotal,
                                todayAttendanceCount = todayAttCount,
                                settings = settings,
                                isEditorMode = isEditorMode,
                                isSyncingSheet = isSyncingSheet,
                                onNavigate = { dest ->
                                    familyPreselected = null
                                    currentDest = dest
                                },
                                onQuickSync = {
                                    val url = settings.googleSheetUrl.orEmpty()
                                    if (url.isNotBlank()) viewModel.syncFromGoogleSheet(url)
                                }
                            )

                            AppDestination.MEMBERS -> MembersScreen(
                                members = members,
                                stateLocations = stateLocations,
                                mandirName = settings.mandirName,
                                isEditorMode = isEditorMode,
                                isBusyTool = isMigratingOrLinking,
                                initialEditMember = memberToEditImmediately,
                                drivePhotoItems = drivePhotoItems,
                                unmatchedDrivePhotos = unmatchedDrivePhotos,
                                lastPhotoLinkSummary = lastPhotoLinkSummary,
                                showDriveLinkerDialog = showDriveLinkerDialog,
                                onOpenDriveLinker = { viewModel.openDriveLinkerDialog() },
                                onDismissDriveLinker = { viewModel.dismissDriveLinkerDialog() },
                                onLinkSingleDrivePhoto = { photo, member ->
                                    viewModel.linkSingleDrivePhotoToMember(photo, member)
                                },
                                onClearInitialEdit = { memberToEditImmediately = null },
                                onSaveMember = { viewModel.saveMember(it) },
                                onUpdatePhoto = { member, newPath, oldUrlToDelete ->
                                    viewModel.updateMemberPhotoOnly(member, newPath, oldUrlToDelete)
                                },
                                onSyncStateTab = { viewModel.syncStateLocationsFromSheet() },
                                onLinkPhotosTab = { openOnComplete ->
                                    viewModel.linkPhotosFromDriveSheet(openLinkerOnComplete = openOnComplete)
                                },
                                onMigrateFamilyToMembers = { viewModel.migrateFamilyMembersToMembers() },
                                onAddLocationOption = { level, country, state, district, taluka, village ->
                                    viewModel.addLocationOption(level, country, state, district, taluka, village)
                                },
                                onRenameLocationOption = { level, oldVal, newVal, pCountry, pState, pDistrict, pTaluka ->
                                    viewModel.renameLocationOption(level, oldVal, newVal, pCountry, pState, pDistrict, pTaluka)
                                },
                                onDeleteLocationOption = { level, value, pCountry, pState, pDistrict, pTaluka ->
                                    viewModel.deleteLocationOption(level, value, pCountry, pState, pDistrict, pTaluka)
                                },
                                onOpenFamilyForMember = { member ->
                                    familyPreselected = member
                                    currentDest = AppDestination.FAMILY
                                }
                            )

                            AppDestination.FAMILY -> FamilyMembersScreen(
                                resolvedFamily = resolvedFamily,
                                familyMembers = family,
                                allRegMembers = members,
                                hasWebhook = !settings.googleSheetWebhookUrl.isNullOrBlank(),
                                isBulkImporting = isBulkImportingFamily || isMigratingOrLinking,
                                importProgress = familyImportProgress,
                                preselectedMember = familyPreselected,
                                isEditorMode = isEditorMode,
                                searchMembers = { viewModel.searchRegisteredMembers(it) },
                                findMemberExact = { viewModel.findMemberExact(it) },
                                onSave = { viewModel.saveFamilyMember(it) },
                                onSaveMember = { viewModel.saveMember(it) },
                                onDelete = { viewModel.deleteFamilyMember(it) },
                                onEditRegMember = { regMember ->
                                    memberToEditImmediately = regMember
                                    currentDest = AppDestination.MEMBERS
                                },
                                onMigrateFamilyToMembers = { viewModel.migrateFamilyMembersToMembers() },
                                onBulkImport = { list, rel, gender, edu, occ, alumni, skip, push, onDone ->
                                    viewModel.bulkImportRegMembersToFamily(
                                        membersToImport = list,
                                        defaultRelation = rel,
                                        defaultGender = gender,
                                        defaultEducation = edu,
                                        defaultOccupation = occ,
                                        defaultVanthaliAlumni = alumni,
                                        skipExisting = skip,
                                        pushToSheet = push,
                                        onComplete = onDone
                                    )
                                },
                                onPushSheet = { viewModel.pushFamilyMembersToSheet() },
                                onPullSheet = { viewModel.pullFamilyMembersFromSheet() }
                            )

                            AppDestination.NIYMO -> NiymoScreen(
                                settings = settings,
                                catalogItems = niymoCatalog,
                                memberNiymos = memberNiymos,
                                isEditorMode = isEditorMode,
                                searchMembers = { viewModel.searchRegisteredMembers(it) },
                                findMemberExact = { viewModel.findMemberExact(it) },
                                onSaveCatalogItem = { item, cb -> viewModel.saveNiymoCatalogItem(item, cb) },
                                onDeleteCatalogItem = { viewModel.deleteNiymoCatalogItem(it) },
                                onSeedStarterCatalog = { viewModel.seedStarterNiymoCatalog() },
                                onAddMemberNiymos = { member, items, startDate, notes, cb ->
                                    viewModel.addMemberNiymos(member, items, startDate, notes, cb)
                                },
                                onToggleCompleted = { rec, done, date ->
                                    viewModel.toggleMemberNiymoCompleted(rec, done, date)
                                },
                                onMarkReminderSent = { recs, stamp ->
                                    viewModel.markMemberNiymosReminderSent(recs, stamp)
                                },
                                onDeleteMemberNiymo = { viewModel.deleteMemberNiymo(it) },
                                onSaveSmsSettings = { template, freq ->
                                    viewModel.updateSettings(
                                        settings.copy(
                                            niymoSmsTemplate = template,
                                            niymoReminderFrequency = freq
                                        ),
                                        "SMS રીમાઇન્ડર સેટિંગ્સ સેવ થઈ ગયા!"
                                    )
                                }
                            )

                            AppDestination.SEVAK -> SevakScreen(
                                sevaks = sevaks,
                                sevakAttendance = sevakAttendance,
                                defaultUtsav = settings.activeUtsavName,
                                isEditorMode = isEditorMode,
                                searchMembers = { viewModel.searchRegisteredMembers(it) },
                                findMemberExact = { viewModel.findMemberExact(it) },
                                onSaveSevak = { viewModel.saveSevak(it) },
                                onDeleteSevak = { viewModel.deleteSevak(it) },
                                onMarkAttendance = { viewModel.markSevakAttendance(it) }
                            )

                            AppDestination.YAJMAN -> YajmanScreen(
                                yajmans = yajmans,
                                utsavs = yajmanUtsavs,
                                sevaTypes = yajmanSevaTypes,
                                settings = settings,
                                isEditorMode = isEditorMode,
                                searchMembers = { viewModel.searchRegisteredMembers(it) },
                                findMemberExact = { viewModel.findMemberExact(it) },
                                onSaveYajman = { rec, cb -> viewModel.saveYajman(rec, cb) },
                                onDeleteYajman = { viewModel.deleteYajman(it) },
                                onSaveUtsav = { item, cb -> viewModel.saveYajmanUtsav(item, cb) },
                                onDeleteUtsav = { viewModel.deleteYajmanUtsav(it) },
                                onSaveSevaType = { item, cb -> viewModel.saveYajmanSevaType(item, cb) },
                                onDeleteSevaType = { viewModel.deleteYajmanSevaType(it) },
                                onSaveYajmanSettings = { utsav, acceptSms, reminderSms ->
                                    viewModel.updateSettings(
                                        settings.copy(
                                            yajmanUtsavName = utsav,
                                            yajmanAcceptSmsTemplate = acceptSms,
                                            yajmanReminderSmsTemplate = reminderSms
                                        ),
                                        "યજમાન SMS સેટિંગ્સ સેવ થઈ ગયા!"
                                    )
                                }
                            )

                            AppDestination.ATTENDANCE -> AttendanceScreen(
                                records = attendance,
                                events = attendanceEvents,
                                settings = settings,
                                isEditorMode = isEditorMode,
                                searchMembers = { viewModel.searchRegisteredMembers(it) },
                                findMemberExact = { viewModel.findMemberExact(it) },
                                onSaveAttendance = { rec, cb -> viewModel.saveAttendance(rec, cb) },
                                onDeleteAttendance = { viewModel.deleteAttendance(it) },
                                onSaveEvent = { ev, cb -> viewModel.saveAttendanceEvent(ev, cb) },
                                onDeleteEvent = { viewModel.deleteAttendanceEvent(it) },
                                onSaveSmsTemplate = { template ->
                                    viewModel.updateSettings(
                                        settings.copy(attendanceSmsTemplate = template),
                                        "હાજરી SMS મેસેજ સેવ થઈ ગયો!"
                                    )
                                }
                            )

                            AppDestination.ADMIN -> AdminSettingsScreen(
                                userProfile = profile,
                                settings = settings,
                                editors = editors,
                                isEditorMode = isEditorMode,
                                isSyncingSheet = isSyncingSheet,
                                isPushingSheet = isPushingSheet,
                                isBusyTool = isMigratingOrLinking,
                                stateLocationCount = stateLocations.size,
                                totalMembers = members.size,
                                familyCount = resolvedFamily.size,
                                niymoCount = memberNiymos.size,
                                sevakCount = sevaks.size,
                                yajmanCount = yajmans.size,
                                yajmanPaidTotal = yajmanPaidTotal,
                                attendanceCount = attendance.size,
                                onSaveSettings = { s, msg -> viewModel.updateSettings(s, msg) },
                                onSyncFromSheet = { viewModel.syncFromGoogleSheet(it) },
                                onPushAllToSheet = { viewModel.pushAllToGoogleSheet(it) },
                                onSyncStateTab = { viewModel.syncStateLocationsFromSheet() },
                                onLinkPhotosTab = { url -> viewModel.linkPhotosFromDriveSheet(overrideWebhookUrl = url) },
                                onMigrateFamilyToMembers = { viewModel.migrateFamilyMembersToMembers() },
                                onSaveEditor = { viewModel.saveEditor(it) },
                                onDeleteEditor = { viewModel.deleteEditor(it) },
                                onSignOut = onSignOut
                            )
                        }
                        }

                        if (!errorBanner.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = errorBanner.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.dismissError() }) {
                                        Text("બંધ")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
