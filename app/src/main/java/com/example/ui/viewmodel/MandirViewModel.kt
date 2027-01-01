package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CsvDirectoryLoader
import com.example.data.local.DirectoryDatabase
import com.example.data.local.DirectoryMemberEntity
import com.example.data.local.LocationLevel
import com.example.data.local.StateLocationEntity
import com.example.data.model.AttendanceEventItem
import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.DEFAULT_NIYMO_CATALOG_STARTERS
import com.example.data.model.DisplayMember
import com.example.data.model.EditorEntry
import com.example.data.model.FamilyMemberRecord
import com.example.data.model.MandirSettings
import com.example.data.model.MemberNiymoRecord
import com.example.data.model.MemberRecord
import com.example.data.model.NiymoCatalogItem
import com.example.data.model.NiymoConsentRecord
import com.example.data.model.ResolvedFamilyMember
import com.example.data.model.SevakAttendanceRecord
import com.example.data.model.SevakRecord
import com.example.data.model.UserProfile
import com.example.data.model.YajmanRecord
import com.example.data.model.YajmanSevaType
import com.example.data.model.YajmanUtsavItem
import com.example.data.model.normalizeGenderValue
import com.example.data.model.normalizeMobile
import com.example.data.model.normalizeYesNoValue
import com.example.data.model.sanitizeFirestoreDocId
import com.example.data.remote.DrivePhotoLinkItem
import com.example.data.remote.GoogleSheetSyncService
import com.example.data.remote.GoogleSheetSyncService.toSheetJson
import com.example.data.remote.MandirRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class MandirViewModel(
    private val app: Application,
    private val user: FirebaseUser,
    private val repository: MandirRepository = MandirRepository(app),
    private val directoryDb: DirectoryDatabase = DirectoryDatabase.getInstance(app)
) : ViewModel() {

    val uid: String = user.uid
    private val dao = directoryDb.directoryDao()
    private val stateLocationDao = directoryDb.stateLocationDao()

    private val _userProfile = MutableStateFlow(
        UserProfile(
            id = uid,
            userId = uid,
            displayName = user.displayName.orEmpty().ifBlank { "SGV User" },
            email = user.email.orEmpty(),
            role = if (user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) "ADMIN" else "EDITOR"
        )
    )
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _isSyncingSheet = MutableStateFlow(false)
    val isSyncingSheet: StateFlow<Boolean> = _isSyncingSheet.asStateFlow()

    private val _isPushingSheet = MutableStateFlow(false)
    val isPushingSheet: StateFlow<Boolean> = _isPushingSheet.asStateFlow()

    private val _isBulkImportingFamily = MutableStateFlow(false)
    val isBulkImportingFamily: StateFlow<Boolean> = _isBulkImportingFamily.asStateFlow()

    private val _isMigratingOrLinking = MutableStateFlow(false)
    val isMigratingOrLinking: StateFlow<Boolean> = _isMigratingOrLinking.asStateFlow()

    private val _drivePhotoItems = MutableStateFlow<List<DrivePhotoLinkItem>>(emptyList())
    val drivePhotoItems: StateFlow<List<DrivePhotoLinkItem>> = _drivePhotoItems.asStateFlow()

    private val _unmatchedDrivePhotos = MutableStateFlow<List<DrivePhotoLinkItem>>(emptyList())
    val unmatchedDrivePhotos: StateFlow<List<DrivePhotoLinkItem>> = _unmatchedDrivePhotos.asStateFlow()

    private val _lastPhotoLinkSummary = MutableStateFlow<String?>(null)
    val lastPhotoLinkSummary: StateFlow<String?> = _lastPhotoLinkSummary.asStateFlow()

    private val _showDriveLinkerDialog = MutableStateFlow(false)
    val showDriveLinkerDialog: StateFlow<Boolean> = _showDriveLinkerDialog.asStateFlow()

    private val _familyImportProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val familyImportProgress: StateFlow<Pair<Int, Int>?> = _familyImportProgress.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private fun <T> safeFlow(label: String, flow: kotlinx.coroutines.flow.Flow<T>, fallback: T): StateFlow<T> {
        return flow
            .catch { e ->
                if (e is CancellationException) throw e
                val msg = if (e is FirebaseFirestoreException) {
                    "Firestore ($label): ${e.code.name}"
                } else {
                    "$label લોડ કરવામાં ભૂલ."
                }
                Log.e("MandirViewModel", msg, e)
                _errorBanner.value = msg
                emit(fallback)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), fallback)
    }

    val roomMembers: StateFlow<List<DirectoryMemberEntity>> =
        safeFlow("directory", dao.observeAll(), emptyList())

    val stateLocations: StateFlow<List<StateLocationEntity>> =
        safeFlow("stateLocations", stateLocationDao.observeAll(), emptyList())

    val firestoreMembers: StateFlow<List<MemberRecord>> =
        safeFlow("members", repository.observeMembers(uid), emptyList())

    val familyMembers: StateFlow<List<FamilyMemberRecord>> =
        safeFlow("familyMembers", repository.observeFamilyMembers(uid), emptyList())

    val niymoConsents: StateFlow<List<NiymoConsentRecord>> =
        safeFlow("niymoConsents", repository.observeNiymoConsents(uid), emptyList())

    val niymoCatalog: StateFlow<List<NiymoCatalogItem>> =
        safeFlow("niymoCatalog", repository.observeNiymoCatalog(uid), emptyList())

    val memberNiymos: StateFlow<List<MemberNiymoRecord>> =
        safeFlow("memberNiymos", repository.observeMemberNiymos(uid), emptyList())

    val sevaks: StateFlow<List<SevakRecord>> =
        safeFlow("sevaks", repository.observeSevaks(uid), emptyList())

    val sevakAttendance: StateFlow<List<SevakAttendanceRecord>> =
        safeFlow("sevakAttendance", repository.observeSevakAttendance(uid), emptyList())

    val yajmans: StateFlow<List<YajmanRecord>> =
        safeFlow("yajmans", repository.observeYajmans(uid), emptyList())

    val yajmanSevaTypes: StateFlow<List<YajmanSevaType>> =
        safeFlow("yajmanSevaTypes", repository.observeYajmanSevaTypes(uid), emptyList())

    val yajmanUtsavs: StateFlow<List<YajmanUtsavItem>> =
        safeFlow("yajmanUtsavs", repository.observeYajmanUtsavs(uid), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceRecord>> =
        safeFlow("attendance", repository.observeAttendance(uid), emptyList())

    val attendanceEvents: StateFlow<List<AttendanceEventItem>> =
        safeFlow("attendanceEvents", repository.observeAttendanceEvents(uid), emptyList())

    val settings: StateFlow<MandirSettings> =
        safeFlow("settings", repository.observeSettings(uid), MandirSettings(userId = uid))

    val editors: StateFlow<List<EditorEntry>> =
        safeFlow("editors", repository.observeEditors(uid), emptyList())

    val displayMembers: StateFlow<List<DisplayMember>> = combine(
        roomMembers,
        firestoreMembers
    ) { baseRows, overrides ->
        val map = LinkedHashMap<String, DisplayMember>(baseRows.size + overrides.size)
        baseRows.forEach { row ->
            map[row.rmId] = DisplayMember(
                rmId = row.rmId,
                memberName = row.memberName,
                mobile = row.mobile,
                city = row.city,
                village = row.city,
                photoPath = row.photoPath,
                source = row.source,
                hasFirestoreOverride = false
            )
        }
        overrides.forEach { ov ->
            if (ov.deletedFlag == true) {
                map.remove(ov.rmId)
            } else {
                val prev = map[ov.rmId]
                val resolvedVillage = ov.village.orEmpty().ifBlank { ov.city.ifBlank { prev?.city.orEmpty() } }
                val resolvedCity = ov.city.ifBlank { resolvedVillage }
                map[ov.rmId] = DisplayMember(
                    rmId = ov.rmId,
                    memberName = ov.memberName.ifBlank { prev?.memberName.orEmpty() },
                    mobile = ov.mobile.ifBlank { prev?.mobile.orEmpty() },
                    city = resolvedCity,
                    birthDate = ov.birthDate.orEmpty(),
                    gender = normalizeGenderValue(ov.gender),
                    addressLine = ov.addressLine.orEmpty(),
                    village = resolvedVillage,
                    taluka = ov.taluka.orEmpty(),
                    district = ov.district.orEmpty(),
                    state = ov.state.orEmpty(),
                    country = ov.country.orEmpty(),
                    area = ov.area.orEmpty(),
                    pincode = ov.pincode.orEmpty(),
                    education = ov.education.orEmpty(),
                    occupation = ov.occupation.orEmpty(),
                    nativeVillage = ov.nativeVillage.orEmpty(),
                    vanthaliAlumni = normalizeYesNoValue(ov.vanthaliAlumni),
                    satsangi = normalizeYesNoValue(ov.satsangi),
                    email = ov.email.orEmpty(),
                    // Explicitly honor empty string "" when a user deletes a photo
                    photoPath = ov.photoPath ?: prev?.photoPath.orEmpty(),
                    notes = ov.notes.orEmpty(),
                    source = ov.source,
                    hasFirestoreOverride = true
                )
            }
        }
        map.values.sortedBy { it.memberName.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val resolvedFamilyMembers: StateFlow<List<ResolvedFamilyMember>> = combine(
        familyMembers,
        displayMembers,
        firestoreMembers
    ) { famList, regMembers, ovMembers ->
        val byRmId = regMembers.associateBy { it.rmId.trim() }
        val deletedRmIds = ovMembers.asSequence()
            .filter { it.deletedFlag == true }
            .map { it.rmId.trim() }
            .toSet()

        famList.mapNotNull { rec ->
            val headRm = rec.rmId.trim()
            val explicitLink = rec.memberRmId?.trim()?.takeIf { it.isNotBlank() }
            val inferredSelfLink = if (explicitLink == null && (rec.relation == "પોતે" || rec.id.startsWith("fam_self_"))) {
                headRm
            } else null
            val effectiveLink = explicitLink ?: inferredSelfLink

            // If the registered member (or head) was soft-deleted, hide the linked family entry
            if (headRm in deletedRmIds) return@mapNotNull null
            if (effectiveLink != null && effectiveLink in deletedRmIds) return@mapNotNull null

            val linked = effectiveLink?.let { byRmId[it] }
            val head = byRmId[headRm]
            val birthDate = linked?.birthDate?.takeIf { it.isNotBlank() } ?: rec.birthDate.orEmpty()
            val computedAge = computeAgeYears(birthDate) ?: rec.age
            ResolvedFamilyMember(
                record = rec,
                linkedMember = linked,
                displayName = linked?.memberName?.ifBlank { rec.name } ?: rec.name,
                displayHeadName = head?.memberName?.ifBlank { rec.headMemberName } ?: rec.headMemberName,
                displayPhotoPath = if (linked != null) linked.photoPath else rec.photoPath.orEmpty(),
                displayMobile = linked?.mobile?.ifBlank { rec.mobile } ?: rec.mobile,
                displayBirthDate = birthDate,
                displayGender = linked?.gender?.ifBlank { normalizeGenderValue(rec.gender) } ?: normalizeGenderValue(rec.gender),
                displayAge = computedAge,
                displayEducation = linked?.education?.ifBlank { rec.education.orEmpty() }
                    ?: rec.education.orEmpty().ifBlank { rec.educationOrWork.orEmpty() },
                displayOccupation = linked?.occupation?.ifBlank { rec.occupation.orEmpty() } ?: rec.occupation.orEmpty(),
                displayVillageOrCity = linked?.village?.ifBlank { linked.city }
                    ?.ifBlank { rec.city.orEmpty() } ?: rec.city.orEmpty(),
                displayTaluka = linked?.taluka.orEmpty(),
                displayDistrict = linked?.district.orEmpty(),
                displayState = linked?.state.orEmpty(),
                displayCountry = linked?.country.orEmpty(),
                displayNativeVillage = linked?.nativeVillage.orEmpty(),
                displayVanthaliAlumni = linked?.vanthaliAlumni?.ifBlank { normalizeYesNoValue(rec.vanthaliAlumni) }
                    ?: normalizeYesNoValue(rec.vanthaliAlumni),
                displaySatsangi = linked?.satsangi?.ifBlank { normalizeYesNoValue(rec.satsangi) }
                    ?: normalizeYesNoValue(rec.satsangi),
                isLinkedToRegMember = linked != null
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isEditorMode: StateFlow<Boolean> = combine(userProfile, settings) { profile, s ->
        profile.role != "ADMIN" || s.editorModeActive
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(user).onSuccess { profile ->
                _userProfile.value = profile
            }.onFailure { e ->
                _errorBanner.value = e.message ?: "ખાતું શરૂ કરવામાં ભૂલ આવી."
            }
        }
        viewModelScope.launch {
            val count = CsvDirectoryLoader.ensureSeeded(app, dao)
            Log.i("MandirViewModel", "Directory seeded with $count rows")
        }
        // Automatic live pull sync loop when Google Sheet URL is configured & auto-sync enabled
        viewModelScope.launch {
            delay(8_000)
            while (isActive) {
                val s = settings.value
                val url = s.googleSheetUrl.orEmpty().trim()
                val webhook = s.googleSheetWebhookUrl.orEmpty().trim()
                val autoEnabled = s.autoSheetSyncEnabled != false
                if (autoEnabled && url.isNotEmpty() && !_isSyncingSheet.value) {
                    syncFromGoogleSheet(url, silent = true)
                }
                if (autoEnabled && webhook.isNotEmpty() && stateLocationDao.count() == 0) {
                    syncStateLocationsFromSheet(silent = true)
                }
                delay(180_000) // Every 3 minutes while app is open
            }
        }
    }

    fun dismissError() {
        _errorBanner.value = null
    }

    fun searchRegisteredMembers(query: String, limit: Int = 25): List<DisplayMember> {
        val q = query.trim()
        val list = displayMembers.value
        if (q.isEmpty()) return list.take(limit)
        val qLower = q.lowercase()
        val qDigits = normalizeMobile(q)
        return list.asSequence().filter { m ->
            m.rmId.equals(q, ignoreCase = true) ||
                m.rmId.lowercase().contains(qLower) ||
                m.memberName.lowercase().contains(qLower) ||
                m.city.lowercase().contains(qLower) ||
                m.village.lowercase().contains(qLower) ||
                m.taluka.lowercase().contains(qLower) ||
                m.district.lowercase().contains(qLower) ||
                m.state.lowercase().contains(qLower) ||
                m.nativeVillage.lowercase().contains(qLower) ||
                (qDigits.isNotEmpty() && normalizeMobile(m.mobile).contains(qDigits))
        }.take(limit).toList()
    }

    fun findMemberExact(queryOrRmId: String): DisplayMember? {
        val q = queryOrRmId.trim()
        if (q.isEmpty()) return null
        val qDigits = normalizeMobile(q)
        return displayMembers.value.firstOrNull { m ->
            m.rmId.equals(q, ignoreCase = true) ||
                (qDigits.length >= 6 && normalizeMobile(m.mobile).endsWith(qDigits.takeLast(10)))
        }
    }

    private fun autoPushRow(sheetName: String, action: String, recordJson: JSONObject) {
        val s = settings.value
        val webhook = s.googleSheetWebhookUrl.orEmpty().trim()
        if (webhook.isEmpty() || s.autoSheetSyncEnabled == false) return
        viewModelScope.launch {
            val res = GoogleSheetSyncService.pushRowToWebhook(webhook, sheetName, action, recordJson)
            val stamp = GoogleSheetSyncService.nowTimestamp()
            val statusText = res.getOrElse { "ભૂલ: ${it.message?.take(120).orEmpty()}" }
            repository.updateSettings(
                uid,
                settings.value.copy(
                    lastSheetPushAt = stamp,
                    lastSheetPushStatus = statusText.take(180)
                )
            )
        }
    }

    fun saveMember(record: MemberRecord, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveMember(uid, record)
            res.onSuccess { saved ->
                dao.upsertAll(
                    listOf(
                        DirectoryMemberEntity(
                            rmId = saved.rmId,
                            memberName = saved.memberName,
                            mobile = saved.mobile,
                            mobileDigits = normalizeMobile(saved.mobile),
                            city = saved.city.ifBlank { saved.village.orEmpty() },
                            photoPath = saved.photoPath.orEmpty(),
                            source = saved.source
                        )
                    )
                )
                autoPushRow("Members", if (saved.deletedFlag == true) "DELETE" else "UPSERT", saved.toSheetJson())

                // If a registered member is deleted, cascade-delete linked FamilyMembers entries
                if (saved.deletedFlag == true) {
                    val linkedFamilyRows = familyMembers.value.filter { fam ->
                        fam.memberRmId.equals(saved.rmId, ignoreCase = true) ||
                            fam.rmId.equals(saved.rmId, ignoreCase = true)
                    }
                    if (linkedFamilyRows.isNotEmpty()) {
                        repository.deleteFamilyIdsBatch(uid, linkedFamilyRows.map { it.id })
                        linkedFamilyRows.forEach { fam ->
                            autoPushRow("FamilyMembers", "DELETE", fam.toSheetJson())
                        }
                    }
                }
                _messages.tryEmit(
                    if (saved.deletedFlag == true) "સભ્ય અને જોડાયેલ પરિવાર એન્ટ્રી દૂર થઈ."
                    else "સભ્યની વિગત સેવ થઈ ગઈ!"
                )
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "સભ્ય સેવ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun updateMemberPhotoOnly(
        member: DisplayMember,
        newPhotoPath: String,
        deleteOldFromDriveUrl: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val updated = MemberRecord(
            rmId = member.rmId,
            memberName = member.memberName,
            mobile = member.mobile,
            city = member.city.ifBlank { member.village },
            birthDate = member.birthDate.ifBlank { null },
            gender = member.gender.ifBlank { null },
            addressLine = member.addressLine.ifBlank { null },
            village = member.village.ifBlank { member.city }.ifBlank { null },
            taluka = member.taluka.ifBlank { null },
            district = member.district.ifBlank { null },
            state = member.state.ifBlank { null },
            country = member.country.ifBlank { null },
            area = member.area.ifBlank { null },
            pincode = member.pincode.ifBlank { null },
            education = member.education.ifBlank { null },
            occupation = member.occupation.ifBlank { null },
            nativeVillage = member.nativeVillage.ifBlank { null },
            vanthaliAlumni = member.vanthaliAlumni.ifBlank { null },
            satsangi = member.satsangi.ifBlank { null },
            email = member.email.ifBlank { null },
            photoPath = newPhotoPath.trim(),
            notes = member.notes.ifBlank { null },
            deletedFlag = false,
            source = "APP"
        )
        viewModelScope.launch {
            val webhook = settings.value.googleSheetWebhookUrl.orEmpty().trim()
            if (!deleteOldFromDriveUrl.isNullOrBlank() && webhook.isNotBlank() && newPhotoPath.isBlank()) {
                GoogleSheetSyncService.deletePhotoFromDrive(webhook, deleteOldFromDriveUrl, "Members")
            }
            saveMember(updated, onComplete)
        }
    }

    fun syncStateLocationsFromSheet(silent: Boolean = false) {
        val webhook = settings.value.googleSheetWebhookUrl.orEmpty().trim()
        if (webhook.isEmpty()) {
            if (!silent) _messages.tryEmit("પહેલા Admin માં Apps Script Webhook URL ઉમેરો.")
            return
        }
        if (_isMigratingOrLinking.value && !silent) return
        viewModelScope.launch {
            if (!silent) _isMigratingOrLinking.value = true
            val res = GoogleSheetSyncService.fetchStateLocationsFromWebhook(webhook)
            res.onSuccess { rows ->
                if (rows.isEmpty()) {
                    if (!silent) _messages.tryEmit("Google Sheet ની 'State' ટેબમાં કોઈ ડેટા મળ્યો નથી.")
                } else {
                    stateLocationDao.clearAll()
                    rows.chunked(500).forEach { chunk ->
                        stateLocationDao.insertAll(
                            chunk.map { r ->
                                StateLocationEntity(
                                    country = r.country,
                                    state = r.state,
                                    district = r.district,
                                    taluka = r.taluka,
                                    village = r.village
                                )
                            }
                        )
                    }
                    if (!silent) _messages.tryEmit("State ટેબમાંથી ${rows.size} ગામ/તાલુકા/જીલ્લા સિંક થયા!")
                }
            }.onFailure { e ->
                if (!silent) _messages.tryEmit(e.message ?: "State ટેબ સિંક કરવામાં ભૂલ આવી.")
            }
            if (!silent) _isMigratingOrLinking.value = false
        }
    }

    fun migrateFamilyMembersToMembers() {
        val famRows = familyMembers.value
        if (famRows.isEmpty()) {
            _messages.tryEmit("FamilyMembers માં કોઈ ડેટા મળ્યો નથી.")
            return
        }
        if (_isMigratingOrLinking.value) return
        viewModelScope.launch {
            _isMigratingOrLinking.value = true
            try {
                val existingByRm = displayMembers.value.associateBy { it.rmId.trim() }
                val overrideIds = firestoreMembers.value.map { sanitizeFirestoreDocId(it.rmId, "rm") }.toSet()
                val memberBatch = LinkedHashMap<String, Pair<MemberRecord, Boolean>>()
                val famUpdates = mutableListOf<Pair<FamilyMemberRecord, Boolean>>()
                var seq = (System.currentTimeMillis() % 100000).toInt()

                famRows.forEach { fam ->
                    val name = fam.name.trim()
                    if (name.isEmpty()) return@forEach
                    val headRm = fam.rmId.trim()
                    val isSelf = fam.relation == "પોતે" || fam.id.startsWith("fam_self_") ||
                        existingByRm[headRm]?.memberName.equals(name, ignoreCase = true)

                    val targetRmId = when {
                        !fam.memberRmId.isNullOrBlank() -> fam.memberRmId.trim()
                        isSelf && headRm.isNotBlank() -> headRm
                        else -> {
                            seq++
                            "${headRm.ifBlank { "RM" }}-F$seq"
                        }
                    }
                    val existing = existingByRm[targetRmId]
                    val docExists = sanitizeFirestoreDocId(targetRmId, "rm") in overrideIds
                    val mergedCity = existing?.city?.ifBlank { fam.city.orEmpty() } ?: fam.city.orEmpty()
                    val merged = MemberRecord(
                        rmId = targetRmId,
                        memberName = existing?.memberName?.ifBlank { name } ?: name,
                        mobile = existing?.mobile?.ifBlank { fam.mobile } ?: fam.mobile,
                        city = mergedCity,
                        birthDate = existing?.birthDate?.ifBlank { fam.birthDate.orEmpty() } ?: fam.birthDate,
                        gender = existing?.gender?.ifBlank { normalizeGenderValue(fam.gender) } ?: normalizeGenderValue(fam.gender),
                        addressLine = existing?.addressLine?.ifBlank { null },
                        village = existing?.village?.ifBlank { mergedCity } ?: mergedCity.ifBlank { null },
                        taluka = existing?.taluka?.ifBlank { null },
                        district = existing?.district?.ifBlank { null },
                        state = existing?.state?.ifBlank { null },
                        country = existing?.country?.ifBlank { null },
                        area = existing?.area?.ifBlank { null },
                        pincode = existing?.pincode?.ifBlank { null },
                        education = existing?.education?.ifBlank { fam.education.orEmpty() } ?: fam.education?.ifBlank { fam.educationOrWork },
                        occupation = existing?.occupation?.ifBlank { fam.occupation.orEmpty() } ?: fam.occupation,
                        nativeVillage = existing?.nativeVillage?.ifBlank { null },
                        vanthaliAlumni = existing?.vanthaliAlumni?.ifBlank { normalizeYesNoValue(fam.vanthaliAlumni) }
                            ?: normalizeYesNoValue(fam.vanthaliAlumni).ifBlank { null },
                        satsangi = existing?.satsangi?.ifBlank { normalizeYesNoValue(fam.satsangi) }
                            ?: normalizeYesNoValue(fam.satsangi).ifBlank { null },
                        email = existing?.email?.ifBlank { null },
                        photoPath = existing?.photoPath?.ifBlank { fam.photoPath.orEmpty() } ?: fam.photoPath.orEmpty(),
                        notes = existing?.notes?.ifBlank { null },
                        deletedFlag = false,
                        source = "APP"
                    )
                    memberBatch[targetRmId] = merged to docExists
                    if (fam.memberRmId != targetRmId) {
                        famUpdates.add(fam.copy(memberRmId = targetRmId) to true)
                    }
                }

                val writeRes = repository.bulkWriteMembers(uid, memberBatch.values.toList())
                writeRes.onSuccess { count ->
                    dao.upsertAll(
                        memberBatch.values.map { (m, _) ->
                            DirectoryMemberEntity(
                                rmId = m.rmId,
                                memberName = m.memberName,
                                mobile = m.mobile,
                                mobileDigits = normalizeMobile(m.mobile),
                                city = m.city,
                                photoPath = m.photoPath.orEmpty(),
                                source = m.source
                            )
                        }
                    )
                    if (famUpdates.isNotEmpty()) {
                        repository.bulkWriteFamilyMembers(uid, famUpdates)
                    }
                    _messages.tryEmit("$count FamilyMembers ડેટા રજીસ્ટર સભ્ય ટેબલમાં મર્જ થયા ✓")
                }.onFailure { e ->
                    _messages.tryEmit(e.message ?: "મર્જ કરવામાં ભૂલ આવી.")
                }
            } finally {
                _isMigratingOrLinking.value = false
            }
        }
    }

    fun openDriveLinkerDialog() {
        _showDriveLinkerDialog.value = true
    }

    fun dismissDriveLinkerDialog() {
        _showDriveLinkerDialog.value = false
    }

    private fun extractRmIdCandidatesFromToken(raw: String): List<String> {
        val t = raw.trim()
        if (t.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        out.add(t.lowercase())
        val strippedPrefix = t.replace(Regex("^(?:rm|fam)[_\\-\\s]+", RegexOption.IGNORE_CASE), "").trim()
        if (strippedPrefix.isNotEmpty()) out.add(strippedPrefix.lowercase())
        return out.toList()
    }

    private fun extractRmIdTokensFromFileName(fileName: String): List<String> {
        val base = fileName.trim().substringBeforeLast('.')
        if (base.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        // Patterns like RM_101_1735700000, RM-101, fam_101_123, 101_photo, 101-abc, 101
        val rmPrefixed = Regex("^(?:rm|fam)[_\\-\\s]+([A-Za-z0-9\\-]+?)(?:_\\d{9,}|[_\\-\\s]|$)", RegexOption.IGNORE_CASE)
        rmPrefixed.find(base)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { id ->
            out.add(id.lowercase())
            out.add("rm-$id".lowercase())
            out.add("rm_$id".lowercase())
        }
        val leadingDigits = Regex("^([0-9]{1,8})(?:[_\\-\\s]|$)").find(base)?.groupValues?.getOrNull(1)?.trim()
        if (!leadingDigits.isNullOrEmpty()) {
            out.add(leadingDigits.lowercase())
            out.add("rm-$leadingDigits".lowercase())
            out.add("rm_$leadingDigits".lowercase())
        }
        val fullToken = Regex("^(RM[_\\-]?[A-Za-z0-9]+)", RegexOption.IGNORE_CASE).find(base)?.groupValues?.getOrNull(1)?.trim()
        if (!fullToken.isNullOrEmpty()) {
            out.add(fullToken.lowercase())
        }
        return out.toList()
    }

    private fun extractMobileTokensFromFileName(fileName: String): List<String> {
        val base = fileName.trim().substringBeforeLast('.')
        return Regex("(?<!\\d)([6-9]\\d{9})(?!\\d)")
            .findAll(base)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    private fun normalizeNameForMatch(raw: String): String {
        return raw.trim()
            .substringBeforeLast('.')
            .replace(Regex("[_\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    private fun buildMemberRecordWithPhoto(match: DisplayMember, photoUrl: String): MemberRecord {
        return MemberRecord(
            rmId = match.rmId,
            memberName = match.memberName,
            mobile = match.mobile,
            city = match.city,
            birthDate = match.birthDate.ifBlank { null },
            gender = match.gender.ifBlank { null },
            addressLine = match.addressLine.ifBlank { null },
            village = match.village.ifBlank { match.city }.ifBlank { null },
            taluka = match.taluka.ifBlank { null },
            district = match.district.ifBlank { null },
            state = match.state.ifBlank { null },
            country = match.country.ifBlank { null },
            area = match.area.ifBlank { null },
            pincode = match.pincode.ifBlank { null },
            education = match.education.ifBlank { null },
            occupation = match.occupation.ifBlank { null },
            nativeVillage = match.nativeVillage.ifBlank { null },
            vanthaliAlumni = match.vanthaliAlumni.ifBlank { null },
            satsangi = match.satsangi.ifBlank { null },
            email = match.email.ifBlank { null },
            photoPath = photoUrl,
            notes = match.notes.ifBlank { null },
            deletedFlag = false,
            source = "APP"
        )
    }

    fun linkSingleDrivePhotoToMember(
        photo: DrivePhotoLinkItem,
        member: DisplayMember,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        updateMemberPhotoOnly(
            member = member,
            newPhotoPath = photo.directUrl,
            deleteOldFromDriveUrl = null
        ) { ok ->
            if (ok) {
                val updatedUnmatched = _unmatchedDrivePhotos.value.filterNot { item ->
                    (photo.fileId.isNotBlank() && item.fileId == photo.fileId) ||
                        item.directUrl == photo.directUrl
                }
                _unmatchedDrivePhotos.value = updatedUnmatched
                val total = _drivePhotoItems.value.size
                if (total > 0) {
                    val linked = (total - updatedUnmatched.size).coerceAtLeast(0)
                    _lastPhotoLinkSummary.value = "કુલ: $total • લિંક થયેલ: $linked • બાકી: ${updatedUnmatched.size}"
                }
                _messages.tryEmit("${member.memberName} સાથે Drive ફોટો લિંક થઈ ગયો ✓")
            }
            onComplete?.invoke(ok)
        }
    }

    private fun extractLegacyFileName(rawPath: String): String {
        val p = rawPath.trim()
        if (p.isEmpty() || p.startsWith("http://") || p.startsWith("https://") ||
            p.startsWith("content://") || p.startsWith("file://")
        ) return ""
        return p.substringAfterLast('/').substringAfterLast('\\').trim().lowercase()
    }

    fun linkPhotosFromDriveSheet(
        openLinkerOnComplete: Boolean = false,
        overrideWebhookUrl: String? = null
    ) {
        val rawWebhook = overrideWebhookUrl?.takeIf { it.isNotBlank() }
            ?: settings.value.googleSheetWebhookUrl.orEmpty()
        val webhook = GoogleSheetSyncService.normalizeWebhookUrl(rawWebhook)
        if (webhook.isEmpty()) {
            _messages.tryEmit("પહેલા Admin માં Apps Script Webhook URL ઉમેરો.")
            return
        }
        if (_isMigratingOrLinking.value) return
        viewModelScope.launch {
            _isMigratingOrLinking.value = true
            try {
                if (webhook != settings.value.googleSheetWebhookUrl.orEmpty().trim()) {
                    repository.updateSettings(
                        uid,
                        settings.value.copy(googleSheetWebhookUrl = webhook)
                    )
                }
                val res = GoogleSheetSyncService.linkPhotosFromDriveSheet(webhook)
                res.onSuccess { response ->
                    val items = response.items
                    _drivePhotoItems.value = items
                    if (items.isEmpty()) {
                        _unmatchedDrivePhotos.value = emptyList()
                        if (response.scriptVersion < 6) {
                            val verLabel = if (response.scriptVersion == 0) "જૂનું (v3/v4/v5)" else "v${response.scriptVersion}"
                            val extra = response.diagnosticMessage.takeIf { it.isNotBlank() }?.let { "\n\n$it" }.orEmpty()
                            _lastPhotoLinkSummary.value = "જૂની Script $verLabel Deploy છે! Admin માંથી Script v7 પેસ્ટ કરી → Save → Manage deployments → Edit → Version: New version → Deploy કરો.$extra"
                            _messages.tryEmit("જૂની Script ($verLabel) ચાલુ છે! Script v7 ને New version તરીકે Deploy કરો.")
                        } else {
                            _lastPhotoLinkSummary.value = response.diagnosticMessage.ifBlank {
                                "Script v${response.scriptVersion} ચાલુ છે, પણ ફોલ્ડરમાં 0 ફોટા મળ્યા."
                            }
                            _messages.tryEmit("Script v${response.scriptVersion} માં 0 ફોટા મળ્યા — તપાસ વિગત નીચે ખુલી છે.")
                        }
                        _showDriveLinkerDialog.value = true
                        return@onSuccess
                    }
                    val regList = displayMembers.value
                    val famList = familyMembers.value
                    val byRm = HashMap<String, DisplayMember>(regList.size * 2)
                    val byMobileLast10 = HashMap<String, DisplayMember>(regList.size)
                    val byNormalizedName = HashMap<String, DisplayMember>(regList.size)
                    val byMemberLegacyFile = HashMap<String, MutableList<DisplayMember>>()
                    val byFamilyLegacyFile = HashMap<String, MutableList<FamilyMemberRecord>>()

                    regList.forEach { m ->
                        extractRmIdCandidatesFromToken(m.rmId).forEach { key ->
                            byRm.putIfAbsent(key, m)
                        }
                        val digits = normalizeMobile(m.mobile)
                        if (digits.length >= 10) {
                            byMobileLast10.putIfAbsent(digits.takeLast(10), m)
                        }
                        val normName = normalizeNameForMatch(m.memberName)
                        if (normName.isNotEmpty()) {
                            byNormalizedName.putIfAbsent(normName, m)
                        }
                        val legacyFile = extractLegacyFileName(m.photoPath)
                        if (legacyFile.isNotEmpty()) {
                            byMemberLegacyFile.getOrPut(legacyFile) { mutableListOf() }.add(m)
                        }
                    }

                    famList.forEach { f ->
                        val legacyFile = extractLegacyFileName(f.photoPath.orEmpty())
                        if (legacyFile.isNotEmpty()) {
                            byFamilyLegacyFile.getOrPut(legacyFile) { mutableListOf() }.add(f)
                        }
                    }

                    val overrideIds = firestoreMembers.value.map { sanitizeFirestoreDocId(it.rmId, "rm") }.toSet()
                    val updates = LinkedHashMap<String, Pair<MemberRecord, Boolean>>()
                    val famUpdates = LinkedHashMap<String, Pair<FamilyMemberRecord, Boolean>>()
                    val unmatched = ArrayList<DrivePhotoLinkItem>()
                    var alreadyLinkedCount = 0

                    items.forEach { item ->
                        val fileKey = item.fileName.trim().lowercase()
                        val oldPathKey = extractLegacyFileName(item.oldPath)

                        // 1. Update any FamilyMemberRecord referencing this legacy filename (e.g. SGV_Mandir_Photos/Members/360824da.Photo.025923.jpg)
                        val matchedFamRows = LinkedHashSet<FamilyMemberRecord>()
                        byFamilyLegacyFile[fileKey]?.let { matchedFamRows.addAll(it) }
                        if (oldPathKey.isNotEmpty()) {
                            byFamilyLegacyFile[oldPathKey]?.let { matchedFamRows.addAll(it) }
                        }
                        matchedFamRows.forEach { f ->
                            if (f.photoPath != item.directUrl) {
                                famUpdates[f.id] = f.copy(photoPath = item.directUrl) to true
                            }
                        }

                        // 2. Check if already linked to a registered member by Drive fileId or exact URL
                        val alreadyMember = regList.firstOrNull { m ->
                            m.photoPath.isNotBlank() && (
                                (item.fileId.isNotBlank() && m.photoPath.contains(item.fileId)) ||
                                    m.photoPath == item.directUrl
                                )
                        }

                        // 3. Check if a registered member has this legacy relative path
                        val legacyRegMember = byMemberLegacyFile[fileKey]?.firstOrNull()
                            ?: oldPathKey.takeIf { it.isNotEmpty() }?.let { byMemberLegacyFile[it]?.firstOrNull() }

                        // 4. Resolve linked registered member from matched FamilyMembers row
                        val famLinkedMember = matchedFamRows.firstNotNullOfOrNull { f ->
                            val explicit = f.memberRmId?.trim().orEmpty()
                            when {
                                explicit.isNotEmpty() -> extractRmIdCandidatesFromToken(explicit).firstNotNullOfOrNull { byRm[it] }
                                f.relation == "પોતે" || f.id.startsWith("fam_self_") ->
                                    extractRmIdCandidatesFromToken(f.rmId).firstNotNullOfOrNull { byRm[it] }
                                else -> null
                            }
                        }

                        // Exact safe matching priority (never naive substring rmId.contains!)
                        val match = alreadyMember
                            ?: legacyRegMember
                            ?: famLinkedMember
                            ?: item.memberRmId.takeIf { it.isNotBlank() }?.let { mrm ->
                                extractRmIdCandidatesFromToken(mrm).firstNotNullOfOrNull { byRm[it] }
                            }
                            ?: extractRmIdCandidatesFromToken(item.rmId).firstNotNullOfOrNull { byRm[it] }
                            ?: extractRmIdTokensFromFileName(item.fileName).firstNotNullOfOrNull { byRm[it] }
                            ?: extractMobileTokensFromFileName(item.fileName).firstNotNullOfOrNull { byMobileLast10[it] }
                            ?: item.memberName.takeIf { it.isNotBlank() }?.let { byNormalizedName[normalizeNameForMatch(it)] }
                            ?: byNormalizedName[normalizeNameForMatch(item.fileName)]

                        if (match == null && matchedFamRows.isEmpty()) {
                            unmatched.add(item)
                            return@forEach
                        }

                        if (match != null) {
                            if (alreadyMember != null &&
                                alreadyMember.photoPath.startsWith("https://lh3.googleusercontent.com/d/") &&
                                matchedFamRows.isEmpty()
                            ) {
                                alreadyLinkedCount++
                                return@forEach
                            }
                            val exists = sanitizeFirestoreDocId(match.rmId, "rm") in overrideIds
                            if (match.photoPath != item.directUrl) {
                                updates[match.rmId] = buildMemberRecordWithPhoto(match, item.directUrl) to exists
                            } else {
                                alreadyLinkedCount++
                            }
                        }
                    }

                    _unmatchedDrivePhotos.value = unmatched
                    val totalMatchedNow = updates.size + famUpdates.size + alreadyLinkedCount
                    _lastPhotoLinkSummary.value = buildString {
                        append("કુલ: ${items.size}")
                        append(" • સભ્ય અપડેટ: ${updates.size}")
                        if (famUpdates.isNotEmpty()) append(" • પરિવાર અપડેટ: ${famUpdates.size}")
                        append(" • બાકી: ${unmatched.size}")
                    }

                    var memberSaved = 0
                    var famSaved = 0
                    if (updates.isNotEmpty()) {
                        repository.bulkWriteMembers(uid, updates.values.toList()).onSuccess { count ->
                            memberSaved = count
                            dao.upsertAll(
                                updates.values.map { (m, _) ->
                                    DirectoryMemberEntity(
                                        rmId = m.rmId,
                                        memberName = m.memberName,
                                        mobile = m.mobile,
                                        mobileDigits = normalizeMobile(m.mobile),
                                        city = m.city,
                                        photoPath = m.photoPath.orEmpty(),
                                        source = m.source
                                    )
                                }
                            )
                        }.onFailure { e ->
                            _messages.tryEmit(e.message ?: "સભ્ય ફોટા સેવ કરવામાં ભૂલ આવી.")
                        }
                    }
                    if (famUpdates.isNotEmpty()) {
                        repository.bulkWriteFamilyMembers(uid, famUpdates.values.toList()).onSuccess { count ->
                            famSaved = count
                        }.onFailure { e ->
                            _messages.tryEmit(e.message ?: "પરિવાર ફોટા સેવ કરવામાં ભૂલ આવી.")
                        }
                    }

                    val summaryMsg = when {
                        memberSaved > 0 || famSaved > 0 -> buildString {
                            append("લિંક પૂર્ણ: ")
                            val parts = mutableListOf<String>()
                            if (memberSaved > 0) parts.add("$memberSaved સભ્ય")
                            if (famSaved > 0) parts.add("$famSaved પરિવાર")
                            append(parts.joinToString(" + "))
                            if (unmatched.isNotEmpty()) append(" • ${unmatched.size} બાકી ફોટા લિંક કરો")
                            else append(" ✓")
                        }
                        alreadyLinkedCount > 0 && unmatched.isEmpty() ->
                            "બધા $alreadyLinkedCount Drive ફોટા પહેલેથી લિંક થયેલા છે ✓"
                        totalMatchedNow == 0 ->
                            "Drive ના ${items.size} ફોટા મળ્યા • ${unmatched.size} ફોટા મેચ ન થયા (નીચેથી 1-ટેપ લિંક કરો)."
                        else ->
                            "Drive ના ${items.size} ફોટા સ્કેન થયા • બાકી: ${unmatched.size}"
                    }
                    _messages.tryEmit(summaryMsg)

                    if (openLinkerOnComplete || unmatched.isNotEmpty()) {
                        _showDriveLinkerDialog.value = true
                    }
                }.onFailure { e ->
                    _messages.tryEmit(e.message ?: "Drive ફોટા લિંક કરવામાં ભૂલ આવી.")
                }
            } finally {
                _isMigratingOrLinking.value = false
            }
        }
    }

    private fun computeAgeYears(birthDate: String): Int? {
        val trimmed = birthDate.trim()
        if (trimmed.isEmpty()) return null
        val millis = runCatching {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.isLenient = false
            sdf.parse(trimmed)?.time
        }.getOrNull() ?: return null
        val dob = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        val today = Calendar.getInstance()
        var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
        val tm = today.get(Calendar.MONTH)
        val dm = dob.get(Calendar.MONTH)
        if (tm < dm || (tm == dm && today.get(Calendar.DAY_OF_MONTH) < dob.get(Calendar.DAY_OF_MONTH))) {
            age--
        }
        return age.coerceIn(0, 130)
    }

    fun saveFamilyMember(record: FamilyMemberRecord, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveFamilyMember(uid, record).onSuccess { saved ->
                autoPushRow("FamilyMembers", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("પરિવારના સભ્યની વિગત સેવ થઈ!")
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteFamilyMember(record: FamilyMemberRecord) {
        viewModelScope.launch {
            repository.deleteFamilyMember(uid, record.id).onSuccess {
                autoPushRow("FamilyMembers", "DELETE", record.toSheetJson())
                _messages.tryEmit("સભ્ય આ પરિવારમાંથી દૂર થયો (મુખ્ય સભ્ય યાદીમાં સુરક્ષિત છે).")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun bulkImportRegMembersToFamily(
        membersToImport: List<DisplayMember>,
        defaultRelation: String,
        defaultGender: String?,
        defaultEducation: String?,
        defaultOccupation: String?,
        defaultVanthaliAlumni: String?,
        skipExisting: Boolean,
        pushToSheet: Boolean,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (_isBulkImportingFamily.value) return
        if (membersToImport.isEmpty()) {
            _messages.tryEmit("ઉમેરવા માટે કોઈ Reg.Member મળ્યા નથી.")
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _isBulkImportingFamily.value = true
            _familyImportProgress.value = 0 to membersToImport.size
            try {
                val existingById = familyMembers.value.associateBy { it.id }
                val existingSelfByRmId = familyMembers.value
                    .filter { it.relation == "પોતે" || it.id.startsWith("fam_self_") }
                    .associateBy { it.rmId.trim() }

                val rel = defaultRelation.trim().ifBlank { "પોતે" }
                val defEdu = defaultEducation?.trim()?.ifBlank { null }
                val defOcc = defaultOccupation?.trim()?.ifBlank { null }
                val defGender = defaultGender?.trim()?.ifBlank { null }
                val defAlumni = defaultVanthaliAlumni?.trim()?.takeIf { it == "હા" || it == "ના" }

                val batchItems = mutableListOf<Pair<FamilyMemberRecord, Boolean>>()
                val sheetSnapshotMap = LinkedHashMap<String, FamilyMemberRecord>()
                familyMembers.value.forEach { sheetSnapshotMap[it.id] = it }

                membersToImport.forEach { m ->
                    val safeRmId = m.rmId.trim()
                    if (safeRmId.isEmpty() || m.memberName.isBlank()) return@forEach
                    val selfId = sanitizeFirestoreDocId("fam_self_$safeRmId", "fam")
                    val existing = existingById[selfId] ?: existingSelfByRmId[safeRmId]
                    if (existing != null && skipExisting) return@forEach

                    val targetId = existing?.id?.ifBlank { selfId } ?: selfId
                    val edu = existing?.education?.takeIf { it.isNotBlank() } ?: defEdu
                    val occ = existing?.occupation?.takeIf { it.isNotBlank() } ?: defOcc
                    val combined = listOfNotNull(edu, occ).joinToString(" / ").take(160).ifBlank { null }
                        ?: existing?.educationOrWork
                    val rec = FamilyMemberRecord(
                        id = targetId,
                        userId = uid,
                        rmId = safeRmId,
                        headMemberName = m.memberName.trim(),
                        name = existing?.name?.takeIf { it.isNotBlank() } ?: m.memberName.trim(),
                        photoPath = existing?.photoPath?.takeIf { it.isNotBlank() } ?: m.photoPath.ifBlank { null },
                        relation = existing?.relation?.takeIf { it.isNotBlank() } ?: rel,
                        birthDate = existing?.birthDate?.takeIf { it.isNotBlank() },
                        mobile = m.mobile.ifBlank { existing?.mobile.orEmpty() },
                        age = existing?.age ?: 0,
                        gender = existing?.gender?.takeIf { it.isNotBlank() } ?: defGender,
                        education = edu,
                        occupation = occ,
                        educationOrWork = combined,
                        city = m.city.ifBlank { existing?.city.orEmpty() }.ifBlank { null },
                        vanthaliAlumni = existing?.vanthaliAlumni?.takeIf { it == "હા" || it == "ના" } ?: defAlumni
                    )
                    batchItems.add(rec to (existing != null))
                    sheetSnapshotMap[targetId] = rec
                }

                if (batchItems.isEmpty()) {
                    _messages.tryEmit("બધા પસંદ કરેલા સભ્યો પહેલેથી FamilyMembers માં ઉમેરાયેલા છે ✓")
                    onComplete?.invoke(true)
                    return@launch
                }

                _familyImportProgress.value = 0 to batchItems.size
                val writeRes = repository.bulkWriteFamilyMembers(uid, batchItems) { done, total ->
                    _familyImportProgress.value = done to total
                }
                writeRes.onSuccess { count ->
                    var msg = "$count સભ્યો FamilyMembers માં ઉમેરાયા / અપડેટ થયા!"
                    val webhook = settings.value.googleSheetWebhookUrl.orEmpty().trim()
                    if (pushToSheet && webhook.isNotEmpty()) {
                        val pushRes = GoogleSheetSyncService.pushFamilyMembersSheetToWebhook(
                            webhookUrl = webhook,
                            families = sheetSnapshotMap.values.toList()
                        )
                        val stamp = GoogleSheetSyncService.nowTimestamp()
                        val pushStatus = pushRes.getOrElse { "ભૂલ: ${it.message?.take(100).orEmpty()}" }
                        repository.updateSettings(
                            uid,
                            settings.value.copy(
                                lastSheetPushAt = stamp,
                                lastSheetPushStatus = pushStatus.take(180)
                            )
                        )
                        if (pushRes.isSuccess) msg += " Google Sheet પણ અપડેટ થઈ ✓"
                        else msg += " (Sheet ભૂલ: ${pushRes.exceptionOrNull()?.message.orEmpty()})"
                    }
                    _messages.tryEmit(msg)
                    onComplete?.invoke(true)
                }.onFailure { e ->
                    _messages.tryEmit(e.message ?: "FamilyMembers ઉમેરવામાં ભૂલ આવી.")
                    onComplete?.invoke(false)
                }
            } finally {
                _isBulkImportingFamily.value = false
                _familyImportProgress.value = null
            }
        }
    }

    fun pushFamilyMembersToSheet() {
        val webhook = settings.value.googleSheetWebhookUrl.orEmpty().trim()
        if (webhook.isEmpty()) {
            _messages.tryEmit("પહેલા Admin માં Apps Script Webhook URL ઉમેરો.")
            return
        }
        if (_isPushingSheet.value) return
        viewModelScope.launch {
            _isPushingSheet.value = true
            val res = GoogleSheetSyncService.pushFamilyMembersSheetToWebhook(webhook, familyMembers.value)
            val stamp = GoogleSheetSyncService.nowTimestamp()
            val status = res.getOrElse { "ભૂલ: ${it.message?.take(120).orEmpty()}" }
            repository.updateSettings(
                uid,
                settings.value.copy(lastSheetPushAt = stamp, lastSheetPushStatus = status.take(180))
            )
            _messages.tryEmit(status)
            _isPushingSheet.value = false
        }
    }

    fun pullFamilyMembersFromSheet() {
        val webhook = settings.value.googleSheetWebhookUrl.orEmpty().trim()
        if (webhook.isEmpty()) {
            _messages.tryEmit("પહેલા Admin માં Apps Script Webhook URL ઉમેરો.")
            return
        }
        if (_isBulkImportingFamily.value) return
        viewModelScope.launch {
            _isBulkImportingFamily.value = true
            _familyImportProgress.value = null
            val res = GoogleSheetSyncService.fetchFamilyMembersFromWebhook(webhook)
            res.onSuccess { rows ->
                if (rows.isEmpty()) {
                    _messages.tryEmit("Google Sheet ની FamilyMembers ટેબમાં કોઈ ડેટા મળ્યો નથી.")
                    return@onSuccess
                }
                val existingIds = familyMembers.value.map { it.id }.toSet()
                val batchItems = rows.map { r ->
                    val resolvedId = sanitizeFirestoreDocId(
                        r.id.ifBlank { "fam_self_${r.rmId}" },
                        "fam"
                    )
                    r.copy(id = resolvedId) to (resolvedId in existingIds)
                }
                _familyImportProgress.value = 0 to batchItems.size
                repository.bulkWriteFamilyMembers(uid, batchItems) { done, total ->
                    _familyImportProgress.value = done to total
                }.onSuccess { count ->
                    _messages.tryEmit("Google Sheet માંથી $count FamilyMembers એપમાં લાઇવ અપડેટ થયા!")
                }.onFailure { e ->
                    _messages.tryEmit(e.message ?: "Sheet ડેટા સેવ કરવામાં ભૂલ આવી.")
                }
            }.onFailure { e ->
                _messages.tryEmit(e.message ?: "Google Sheet માંથી FamilyMembers લાવવામાં ભૂલ આવી.")
            }
            _isBulkImportingFamily.value = false
            _familyImportProgress.value = null
        }
    }

    fun saveNiymoConsent(record: NiymoConsentRecord, onComplete: ((NiymoConsentRecord?) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveNiymoConsent(uid, record).onSuccess { saved ->
                autoPushRow("NiymoConsents", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("નિયમો સંમતિ સફળતાપૂર્વક નોંધાઈ!")
                onComplete?.invoke(saved)
            }.onFailure {
                _messages.tryEmit(it.message ?: "સંમતિ નોંધવામાં ભૂલ આવી.")
                onComplete?.invoke(null)
            }
        }
    }

    fun saveNiymoCatalogItem(item: NiymoCatalogItem, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveNiymoCatalogItem(uid, item).onSuccess { saved ->
                autoPushRow("NiymoCatalog", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("નિયમ યાદીમાં સેવ થયો!")
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "નિયમ સેવ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteNiymoCatalogItem(item: NiymoCatalogItem) {
        viewModelScope.launch {
            repository.deleteNiymoCatalogItem(uid, item.id).onSuccess {
                autoPushRow("NiymoCatalog", "DELETE", item.toSheetJson())
                _messages.tryEmit("નિયમ મુખ્ય યાદીમાંથી દૂર થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun seedStarterNiymoCatalog() {
        viewModelScope.launch {
            var added = 0
            DEFAULT_NIYMO_CATALOG_STARTERS.forEach { starter ->
                repository.saveNiymoCatalogItem(uid, starter).onSuccess {
                    added++
                    autoPushRow("NiymoCatalog", "UPSERT", it.toSheetJson())
                }
            }
            _messages.tryEmit("$added ભજન-ભક્તિ નિયમો યાદીમાં ઉમેરાયા!")
        }
    }

    fun addMemberNiymos(
        member: DisplayMember,
        selectedItems: List<NiymoCatalogItem>,
        startDate: String,
        notes: String?,
        onComplete: ((Int) -> Unit)? = null
    ) {
        if (selectedItems.isEmpty()) {
            onComplete?.invoke(0)
            return
        }
        viewModelScope.launch {
            var savedCount = 0
            selectedItems.forEach { item ->
                val rec = MemberNiymoRecord(
                    rmId = member.rmId,
                    memberName = member.memberName,
                    mobile = member.mobile,
                    city = member.city.ifBlank { null },
                    catalogId = item.id.ifBlank { null },
                    ruleTitle = item.title,
                    category = item.category,
                    targetNote = item.defaultTarget?.takeIf { it.isNotBlank() },
                    startDate = startDate,
                    completed = false,
                    notes = notes?.trim()?.ifBlank { null }
                )
                repository.saveMemberNiymo(uid, rec).onSuccess { saved ->
                    savedCount++
                    autoPushRow("MemberNiymos", "UPSERT", saved.toSheetJson())
                }
            }
            if (savedCount > 0) {
                _messages.tryEmit("${member.memberName} ની યાદીમાં $savedCount નિયમો ઉમેરાયા!")
            } else {
                _messages.tryEmit("નિયમો ઉમેરવામાં ભૂલ આવી.")
            }
            onComplete?.invoke(savedCount)
        }
    }

    fun toggleMemberNiymoCompleted(record: MemberNiymoRecord, completed: Boolean, todayDate: String) {
        viewModelScope.launch {
            repository.toggleMemberNiymoCompleted(uid, record.id, completed, todayDate).onSuccess {
                val updated = record.copy(
                    completed = completed,
                    completedDate = if (completed) todayDate else ""
                )
                autoPushRow("MemberNiymos", "UPSERT", updated.toSheetJson())
                _messages.tryEmit(if (completed) "નિયમ પૂર્ણ થયેલ તરીકે નોંધાયો! ✓" else "નિયમ ફરી ચાલુ સ્થિતિમાં મુકાયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "સ્થિતિ બદલવામાં ભૂલ આવી.")
            }
        }
    }

    fun markMemberNiymosReminderSent(records: List<MemberNiymoRecord>, sentStamp: String) {
        val ids = records.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.markMemberNiymosReminderSent(uid, ids, sentStamp).onSuccess {
                records.forEach { rec ->
                    autoPushRow(
                        "MemberNiymos",
                        "UPSERT",
                        rec.copy(lastReminderSentAt = sentStamp).toSheetJson()
                    )
                }
                _messages.tryEmit("SMS રીમાઇન્ડરની નોંધ અપડેટ થઈ!")
            }.onFailure {
                _messages.tryEmit(it.message ?: "રીમાઇન્ડર નોંધવામાં ભૂલ આવી.")
            }
        }
    }

    fun deleteMemberNiymo(record: MemberNiymoRecord) {
        viewModelScope.launch {
            repository.deleteMemberNiymo(uid, record.id).onSuccess {
                autoPushRow("MemberNiymos", "DELETE", record.toSheetJson())
                _messages.tryEmit("સભ્યની યાદીમાંથી નિયમ દૂર થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun saveSevak(record: SevakRecord, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveSevak(uid, record).onSuccess { saved ->
                autoPushRow("Sevaks", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("સ્વયંસેવક નોંધણી સેવ થઈ!")
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteSevak(record: SevakRecord) {
        viewModelScope.launch {
            repository.deleteSevak(uid, record.id).onSuccess {
                autoPushRow("Sevaks", "DELETE", record.toSheetJson())
                _messages.tryEmit("સ્વયંસેવક રેકોર્ડ ડિલીટ થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
            }
        }
    }

    fun markSevakAttendance(record: SevakAttendanceRecord) {
        viewModelScope.launch {
            repository.markSevakAttendance(uid, record).onSuccess { saved ->
                autoPushRow("SevakAttendance", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("${saved.memberName} ની સ્વયંસેવક હાજરી નોંધાઈ!")
            }.onFailure {
                _messages.tryEmit(it.message ?: "હાજરી નોંધવામાં ભૂલ આવી.")
            }
        }
    }

    fun saveYajman(record: YajmanRecord, onComplete: ((YajmanRecord?) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveYajman(uid, record).onSuccess { saved ->
                autoPushRow("Yajmans", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("યજમાન વિગત અને પેમેન્ટ સ્ટેટસ સેવ થયું!")
                onComplete?.invoke(saved)
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
                onComplete?.invoke(null)
            }
        }
    }

    fun deleteYajman(record: YajmanRecord) {
        viewModelScope.launch {
            repository.deleteYajman(uid, record.id).onSuccess {
                autoPushRow("Yajmans", "DELETE", record.toSheetJson())
                _messages.tryEmit("યજમાન રેકોર્ડ ડિલીટ થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
            }
        }
    }

    fun saveYajmanSevaType(item: YajmanSevaType, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveYajmanSevaType(uid, item).onSuccess { saved ->
                _messages.tryEmit("'${saved.name}' સેવા પ્રકાર સેવ થયો!")
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "સેવા પ્રકાર સેવ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteYajmanSevaType(item: YajmanSevaType) {
        viewModelScope.launch {
            repository.deleteYajmanSevaType(uid, item.id).onSuccess {
                _messages.tryEmit("'${item.name}' સેવા પ્રકાર દૂર થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun saveYajmanUtsav(item: YajmanUtsavItem, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveYajmanUtsav(uid, item, yajmanUtsavs.value).onSuccess { saved ->
                if (saved.isDefault) {
                    repository.updateSettings(uid, settings.value.copy(yajmanUtsavName = saved.name))
                }
                _messages.tryEmit(
                    if (saved.isDefault) "'${saved.name}' ડિફોલ્ટ ઉત્સવ તરીકે સેવ થયું!"
                    else "'${saved.name}' ઉત્સવ યાદીમાં સેવ થયું!"
                )
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "ઉત્સવ સેવ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteYajmanUtsav(item: YajmanUtsavItem) {
        viewModelScope.launch {
            repository.deleteYajmanUtsav(uid, item.id).onSuccess {
                _messages.tryEmit("'${item.name}' ઉત્સવ યાદીમાંથી દૂર થયું.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun saveAttendance(record: AttendanceRecord, onComplete: ((AttendanceRecord?) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveAttendance(uid, record).onSuccess { saved ->
                autoPushRow("Attendance", "UPSERT", saved.toSheetJson())
                _messages.tryEmit("હાજરી નોંધાઈ ગઈ!")
                onComplete?.invoke(saved)
            }.onFailure {
                _messages.tryEmit(it.message ?: "હાજરી નોંધવામાં ભૂલ આવી.")
                onComplete?.invoke(null)
            }
        }
    }

    fun deleteAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            repository.deleteAttendance(uid, record.id).onSuccess {
                autoPushRow("Attendance", "DELETE", record.toSheetJson())
                _messages.tryEmit("હાજરી રેકોર્ડ ડિલીટ થયો.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
            }
        }
    }

    fun saveAttendanceEvent(event: AttendanceEventItem, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveAttendanceEvent(uid, event, attendanceEvents.value).onSuccess { saved ->
                if (saved.isDefault) {
                    repository.updateSettings(uid, settings.value.copy(activeUtsavName = saved.name))
                }
                _messages.tryEmit(
                    if (saved.isDefault) "'${saved.name}' ડિફોલ્ટ સભા તરીકે સેવ થયું!"
                    else "'${saved.name}' સભા યાદીમાં સેવ થયું!"
                )
                onComplete?.invoke(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "સભા સેવ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteAttendanceEvent(event: AttendanceEventItem) {
        viewModelScope.launch {
            repository.deleteAttendanceEvent(uid, event.id).onSuccess {
                _messages.tryEmit("'${event.name}' સભા યાદીમાંથી દૂર થયું.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ડિલીટ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun updateSettings(newSettings: MandirSettings, toastMsg: String? = "સેટિંગ્સ સેવ થઈ ગયા!") {
        viewModelScope.launch {
            repository.updateSettings(uid, newSettings).onSuccess {
                if (toastMsg != null) _messages.tryEmit(toastMsg)
            }.onFailure {
                _messages.tryEmit(it.message ?: "સેટિંગ્સ સેવ કરવામાં ભૂલ આવી.")
            }
        }
    }

    fun saveEditor(entry: EditorEntry) {
        viewModelScope.launch {
            repository.saveEditor(uid, entry).onSuccess {
                _messages.tryEmit("એડિટર વિગત સેવ થઈ!")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
            }
        }
    }

    fun deleteEditor(id: String) {
        viewModelScope.launch {
            repository.deleteEditor(uid, id).onSuccess {
                _messages.tryEmit("એડિટર દૂર કરવામાં આવ્યા.")
            }.onFailure {
                _messages.tryEmit(it.message ?: "ભૂલ આવી.")
            }
        }
    }

    fun syncFromGoogleSheet(sheetUrl: String, silent: Boolean = false) {
        val trimmed = sheetUrl.trim()
        if (trimmed.isEmpty()) {
            if (!silent) _messages.tryEmit("પહેલા Google Sheet લિંક દાખલ કરો.")
            return
        }
        if (_isSyncingSheet.value) return
        viewModelScope.launch {
            _isSyncingSheet.value = true
            val result = GoogleSheetSyncService.fetchMembersFromSheet(trimmed)
            result.onSuccess { rows ->
                dao.clearSheetRows()
                rows.chunked(400).forEach { chunk -> dao.upsertAll(chunk) }
                val stamp = GoogleSheetSyncService.nowTimestamp()
                repository.updateSettings(
                    uid,
                    settings.value.copy(
                        googleSheetUrl = trimmed,
                        lastSheetSyncAt = stamp,
                        lastSheetSyncCount = rows.size
                    )
                )
                if (!silent) _messages.tryEmit("Google Sheet માંથી ${rows.size} સભ્યો લાઇવ સિંક થયા!")
            }.onFailure { e ->
                if (!silent) _messages.tryEmit(e.message ?: "Google Sheet સિંક નિષ્ફળ ગયું.")
            }
            _isSyncingSheet.value = false
        }
    }

    fun pushAllToGoogleSheet(webhookUrl: String) {
        val trimmed = webhookUrl.trim()
        if (trimmed.isEmpty()) {
            _messages.tryEmit("પહેલા Apps Script Webhook URL દાખલ કરો.")
            return
        }
        if (_isPushingSheet.value) return
        viewModelScope.launch {
            _isPushingSheet.value = true
            val res = GoogleSheetSyncService.pushFullSnapshotToWebhook(
                webhookUrl = trimmed,
                members = firestoreMembers.value,
                families = familyMembers.value,
                niymos = niymoConsents.value,
                niymoCatalog = niymoCatalog.value,
                memberNiymos = memberNiymos.value,
                sevaks = sevaks.value,
                sevakAttendance = sevakAttendance.value,
                yajmans = yajmans.value,
                attendance = attendanceRecords.value
            )
            val stamp = GoogleSheetSyncService.nowTimestamp()
            val status = res.getOrElse { "ભૂલ: ${it.message?.take(120).orEmpty()}" }
            repository.updateSettings(
                uid,
                settings.value.copy(
                    googleSheetWebhookUrl = trimmed,
                    lastSheetPushAt = stamp,
                    lastSheetPushStatus = status.take(180)
                )
            )
            _messages.tryEmit(status)
            _isPushingSheet.value = false
        }
    }

    fun addLocationOption(
        level: LocationLevel,
        country: String,
        state: String,
        district: String,
        taluka: String,
        village: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val c = country.trim()
        val s = state.trim()
        val d = district.trim()
        val t = taluka.trim()
        val v = village.trim()
        val targetValue = when (level) {
            LocationLevel.COUNTRY -> c
            LocationLevel.STATE -> s
            LocationLevel.DISTRICT -> d
            LocationLevel.TALUKA -> t
            LocationLevel.VILLAGE -> v
        }
        if (targetValue.isEmpty()) {
            _messages.tryEmit("કૃપા કરીને ${level.labelGu} નું નામ લખો.")
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            val alreadyExists = stateLocations.value.any { row ->
                when (level) {
                    LocationLevel.COUNTRY -> row.country.trim().equals(c, ignoreCase = true)
                    LocationLevel.STATE -> (c.isEmpty() || row.country.trim().equals(c, ignoreCase = true)) &&
                        row.state.trim().equals(s, ignoreCase = true)
                    LocationLevel.DISTRICT -> (s.isEmpty() || row.state.trim().equals(s, ignoreCase = true)) &&
                        row.district.trim().equals(d, ignoreCase = true)
                    LocationLevel.TALUKA -> (d.isEmpty() || row.district.trim().equals(d, ignoreCase = true)) &&
                        row.taluka.trim().equals(t, ignoreCase = true)
                    LocationLevel.VILLAGE -> (t.isEmpty() || row.taluka.trim().equals(t, ignoreCase = true)) &&
                        row.village.trim().equals(v, ignoreCase = true)
                }
            }
            if (alreadyExists) {
                _messages.tryEmit("${level.labelGu} '$targetValue' પહેલેથી યાદીમાં છે.")
                onComplete?.invoke(true)
                return@launch
            }
            val entity = when (level) {
                LocationLevel.COUNTRY -> StateLocationEntity(country = c, state = "", district = "", taluka = "", village = "")
                LocationLevel.STATE -> StateLocationEntity(country = c.ifBlank { "ભારત" }, state = s, district = "", taluka = "", village = "")
                LocationLevel.DISTRICT -> StateLocationEntity(country = c.ifBlank { "ભારત" }, state = s, district = d, taluka = "", village = "")
                LocationLevel.TALUKA -> StateLocationEntity(country = c.ifBlank { "ભારત" }, state = s, district = d, taluka = t, village = "")
                LocationLevel.VILLAGE -> StateLocationEntity(country = c.ifBlank { "ભારત" }, state = s, district = d, taluka = t, village = v)
            }
            runCatching { stateLocationDao.insertOne(entity) }.onSuccess {
                _messages.tryEmit("${level.labelGu} '$targetValue' ઉમેરાયું!")
                onComplete?.invoke(true)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "${level.labelGu} ઉમેરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            }
        }
    }

    fun renameLocationOption(
        level: LocationLevel,
        oldValue: String,
        newValue: String,
        parentCountry: String = "",
        parentState: String = "",
        parentDistrict: String = "",
        parentTaluka: String = "",
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val oldNorm = oldValue.trim()
        val newNorm = newValue.trim()
        if (oldNorm.isEmpty() || newNorm.isEmpty()) {
            _messages.tryEmit("કૃપા કરીને માન્ય ${level.labelGu} નામ લખો.")
            onComplete?.invoke(false)
            return
        }
        if (oldNorm == newNorm) {
            onComplete?.invoke(true)
            return
        }
        if (_isMigratingOrLinking.value) {
            _messages.tryEmit("હાલ બીજી પ્રક્રિયા ચાલી રહી છે, કૃપા કરીને થોડી રાહ જુઓ.")
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _isMigratingOrLinking.value = true
            try {
                val pCountry = parentCountry.trim()
                val pState = parentState.trim()
                val pDistrict = parentDistrict.trim()
                val pTaluka = parentTaluka.trim()
                when (level) {
                    LocationLevel.COUNTRY -> stateLocationDao.renameCountry(oldNorm, newNorm)
                    LocationLevel.STATE -> stateLocationDao.renameState(pCountry, oldNorm, newNorm)
                    LocationLevel.DISTRICT -> stateLocationDao.renameDistrict(pState, oldNorm, newNorm)
                    LocationLevel.TALUKA -> stateLocationDao.renameTaluka(pDistrict, oldNorm, newNorm)
                    LocationLevel.VILLAGE -> stateLocationDao.renameVillage(pTaluka, oldNorm, newNorm)
                }
                val updatedMembers = applyLocationChangeToMembers(
                    level = level,
                    oldNorm = oldNorm,
                    replacement = newNorm,
                    parentCountry = pCountry,
                    parentState = pState,
                    parentDistrict = pDistrict,
                    parentTaluka = pTaluka
                )
                _messages.tryEmit("${level.labelGu} '$oldNorm' → '$newNorm' અપડેટ થયું ($updatedMembers સભ્યો ઓટો-અપડેટ).")
                onComplete?.invoke(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.message ?: "${level.labelGu} અપડેટ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            } finally {
                _isMigratingOrLinking.value = false
            }
        }
    }

    fun deleteLocationOption(
        level: LocationLevel,
        value: String,
        parentCountry: String = "",
        parentState: String = "",
        parentDistrict: String = "",
        parentTaluka: String = "",
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val oldNorm = value.trim()
        if (oldNorm.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        if (_isMigratingOrLinking.value) {
            _messages.tryEmit("હાલ બીજી પ્રક્રિયા ચાલી રહી છે, કૃપા કરીને થોડી રાહ જુઓ.")
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _isMigratingOrLinking.value = true
            try {
                val pCountry = parentCountry.trim()
                val pState = parentState.trim()
                val pDistrict = parentDistrict.trim()
                val pTaluka = parentTaluka.trim()
                when (level) {
                    LocationLevel.COUNTRY -> stateLocationDao.deleteByCountry(oldNorm)
                    LocationLevel.STATE -> stateLocationDao.deleteByState(pCountry, oldNorm)
                    LocationLevel.DISTRICT -> stateLocationDao.deleteByDistrict(pState, oldNorm)
                    LocationLevel.TALUKA -> stateLocationDao.deleteByTaluka(pDistrict, oldNorm)
                    LocationLevel.VILLAGE -> stateLocationDao.deleteByVillage(pTaluka, oldNorm)
                }
                val updatedMembers = applyLocationChangeToMembers(
                    level = level,
                    oldNorm = oldNorm,
                    replacement = "",
                    parentCountry = pCountry,
                    parentState = pState,
                    parentDistrict = pDistrict,
                    parentTaluka = pTaluka
                )
                _messages.tryEmit("${level.labelGu} '$oldNorm' ડિલીટ થયું ($updatedMembers સભ્યોમાંથી ઓટો-અપડેટ).")
                onComplete?.invoke(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.message ?: "${level.labelGu} ડિલીટ કરવામાં ભૂલ આવી.")
                onComplete?.invoke(false)
            } finally {
                _isMigratingOrLinking.value = false
            }
        }
    }

    private suspend fun applyLocationChangeToMembers(
        level: LocationLevel,
        oldNorm: String,
        replacement: String,
        parentCountry: String,
        parentState: String,
        parentDistrict: String,
        parentTaluka: String
    ): Int {
        val currentOverrides = firestoreMembers.value.associateBy { it.rmId.trim() }
        val matchingMembers = displayMembers.value.filter { m ->
            when (level) {
                LocationLevel.COUNTRY -> m.country.trim().equals(oldNorm, ignoreCase = true)
                LocationLevel.STATE -> (parentCountry.isEmpty() || m.country.trim().equals(parentCountry, ignoreCase = true)) &&
                    m.state.trim().equals(oldNorm, ignoreCase = true)
                LocationLevel.DISTRICT -> (parentState.isEmpty() || m.state.trim().equals(parentState, ignoreCase = true)) &&
                    m.district.trim().equals(oldNorm, ignoreCase = true)
                LocationLevel.TALUKA -> (parentDistrict.isEmpty() || m.district.trim().equals(parentDistrict, ignoreCase = true)) &&
                    m.taluka.trim().equals(oldNorm, ignoreCase = true)
                LocationLevel.VILLAGE -> {
                    val talukaOk = parentTaluka.isEmpty() || m.taluka.trim().equals(parentTaluka, ignoreCase = true)
                    val place = m.village.ifBlank { m.city }.trim()
                    talukaOk && (place.equals(oldNorm, ignoreCase = true) || m.city.trim().equals(oldNorm, ignoreCase = true))
                }
            }
        }

        var updatedCount = 0
        for (m in matchingMembers) {
            val ov = currentOverrides[m.rmId.trim()]
            val newCountry = if (level == LocationLevel.COUNTRY) replacement else m.country
            val newState = if (level == LocationLevel.STATE) replacement else m.state
            val newDistrict = if (level == LocationLevel.DISTRICT) replacement else m.district
            val newTaluka = if (level == LocationLevel.TALUKA) replacement else m.taluka
            val newVillage = if (level == LocationLevel.VILLAGE) replacement else m.village.ifBlank { m.city }
            val newCity = if (level == LocationLevel.VILLAGE) replacement else m.city

            val record = MemberRecord(
                id = ov?.id.orEmpty(),
                userId = uid,
                rmId = m.rmId,
                memberName = m.memberName,
                mobile = m.mobile,
                city = newCity.trim(),
                birthDate = m.birthDate.ifBlank { null },
                gender = m.gender.ifBlank { null },
                addressLine = m.addressLine.ifBlank { null },
                village = newVillage.trim().ifBlank { null },
                taluka = newTaluka.trim().ifBlank { null },
                district = newDistrict.trim().ifBlank { null },
                state = newState.trim().ifBlank { null },
                country = newCountry.trim().ifBlank { null },
                area = m.area.ifBlank { null },
                pincode = m.pincode.ifBlank { null },
                education = m.education.ifBlank { null },
                occupation = m.occupation.ifBlank { null },
                nativeVillage = m.nativeVillage.ifBlank { null },
                vanthaliAlumni = m.vanthaliAlumni.takeIf { it == "હા" || it == "ના" },
                satsangi = m.satsangi.takeIf { it == "હા" || it == "ના" },
                email = m.email.ifBlank { null },
                photoPath = ov?.photoPath ?: m.photoPath,
                notes = m.notes.ifBlank { null },
                deletedFlag = false,
                source = ov?.source ?: m.source
            )
            repository.saveMember(uid, record).onSuccess { updatedCount++ }
        }

        if (level == LocationLevel.VILLAGE) {
            val matchingRoomRows = roomMembers.value
                .filter { it.city.trim().equals(oldNorm, ignoreCase = true) }
                .map { it.copy(city = replacement) }
            if (matchingRoomRows.isNotEmpty()) {
                matchingRoomRows.chunked(400).forEach { chunk -> dao.upsertAll(chunk) }
            }
            val matchingFamily = familyMembers.value
                .filter { it.city?.trim().equals(oldNorm, ignoreCase = true) }
            for (fam in matchingFamily) {
                repository.saveFamilyMember(uid, fam.copy(city = replacement.ifBlank { null }))
            }
        }
        return updatedCount
    }
}
