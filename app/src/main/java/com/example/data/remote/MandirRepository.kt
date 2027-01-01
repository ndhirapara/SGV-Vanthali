package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AttendanceEventItem
import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.DEFAULT_ATTENDANCE_SMS_TEMPLATE
import com.example.data.model.DEFAULT_NIYMO_RULES
import com.example.data.model.DEFAULT_NIYMO_SMS_TEMPLATE
import com.example.data.model.DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE
import com.example.data.model.DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE
import com.example.data.model.EditorEntry
import com.example.data.model.FamilyMemberRecord
import com.example.data.model.MandirSettings
import com.example.data.model.MemberNiymoRecord
import com.example.data.model.MemberRecord
import com.example.data.model.NiymoCatalogItem
import com.example.data.model.NiymoConsentRecord
import com.example.data.model.SevakAttendanceRecord
import com.example.data.model.SevakRecord
import com.example.data.model.UserProfile
import com.example.data.model.YajmanRecord
import com.example.data.model.YajmanSevaType
import com.example.data.model.YajmanUtsavItem
import com.example.data.model.normalizeGenderValue
import com.example.data.model.normalizeYesNoValue
import com.example.data.model.sanitizeFirestoreDocId
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MandirRepository(context: Context) {

    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun membersCol(uid: String) = userDoc(uid).collection("members")
    private fun familyCol(uid: String) = userDoc(uid).collection("familyMembers")
    private fun niymoCol(uid: String) = userDoc(uid).collection("niymoConsents")
    private fun niymoCatalogCol(uid: String) = userDoc(uid).collection("niymoCatalog")
    private fun memberNiymosCol(uid: String) = userDoc(uid).collection("memberNiymos")
    private fun sevaksCol(uid: String) = userDoc(uid).collection("sevaks")
    private fun sevakAttendanceCol(uid: String) = userDoc(uid).collection("sevakAttendance")
    private fun yajmansCol(uid: String) = userDoc(uid).collection("yajmans")
    private fun yajmanSevaTypesCol(uid: String) = userDoc(uid).collection("yajmanSevaTypes")
    private fun yajmanUtsavsCol(uid: String) = userDoc(uid).collection("yajmanUtsavs")
    private fun attendanceCol(uid: String) = userDoc(uid).collection("attendance")
    private fun attendanceEventsCol(uid: String) = userDoc(uid).collection("attendanceEvents")
    private fun settingsDoc(uid: String) = userDoc(uid).collection("settings").document("main")
    private fun editorsCol(uid: String) = userDoc(uid).collection("editors")

    suspend fun ensureUserInitialized(user: FirebaseUser): Result<UserProfile> = runCatching {
        val uid = user.uid
        val isBootstrapped = user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

        if (isBootstrapped) {
            val adminRef = db.collection("admins").document(uid)
            val adminSnap = adminRef.get().await()
            if (!adminSnap.exists()) {
                val adminMap = mapOf(
                    "userId" to uid,
                    "email" to (user.email.orEmpty().take(150)),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                adminRef.set(adminMap).await()
            }
        }

        val profileRef = userDoc(uid)
        val profileSnap = profileRef.get().await()
        val displayName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "SGV Member").take(120)
        val email = user.email.orEmpty().take(150)

        val profile = if (!profileSnap.exists()) {
            val role = if (isBootstrapped) "ADMIN" else "EDITOR"
            val map = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "role" to role,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            profileRef.set(map).await()
            UserProfile(id = uid, userId = uid, displayName = displayName, email = email, role = role)
        } else {
            profileSnap.toObject(UserProfile::class.java, estimate)
                ?: UserProfile(id = uid, userId = uid, displayName = displayName, email = email, role = if (isBootstrapped) "ADMIN" else "EDITOR")
        }

        // Ensure settings doc exists
        val setRef = settingsDoc(uid)
        if (!setRef.get().await().exists()) {
            val settingsMap = mapOf(
                "userId" to uid,
                "mandirName" to "SGV Mandir",
                "activeUtsavName" to "નૂતન મંદિર ઉત્સવ 2026",
                "googleSheetUrl" to "",
                "googleSheetWebhookUrl" to "",
                "autoSheetSyncEnabled" to true,
                "lastSheetSyncAt" to "",
                "lastSheetSyncCount" to 0,
                "lastSheetPushAt" to "",
                "lastSheetPushStatus" to "",
                "upiId" to "sgvmandir@upi",
                "upiPayeeName" to "SGV Mandir Trust",
                "niymoRulesText" to DEFAULT_NIYMO_RULES,
                "niymoSmsTemplate" to DEFAULT_NIYMO_SMS_TEMPLATE,
                "niymoReminderFrequency" to "દર અઠવાડિયે",
                "attendanceSmsTemplate" to DEFAULT_ATTENDANCE_SMS_TEMPLATE,
                "yajmanUtsavName" to "નૂતન મંદિર ઉત્સવ 2026",
                "yajmanAcceptSmsTemplate" to DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE,
                "yajmanReminderSmsTemplate" to DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE,
                "editorPin" to "1234",
                "editorModeActive" to !isBootstrapped,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            setRef.set(settingsMap).await()
        }
        profile
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/${user.uid}")
    }

    fun observeMembers(uid: String): Flow<List<MemberRecord>> =
        membersCol(uid).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(MemberRecord::class.java, estimate) }
        }

    fun observeFamilyMembers(uid: String): Flow<List<FamilyMemberRecord>> =
        familyCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(FamilyMemberRecord::class.java, estimate) }
        }

    fun observeNiymoConsents(uid: String): Flow<List<NiymoConsentRecord>> =
        niymoCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(NiymoConsentRecord::class.java, estimate) }
        }

    fun observeNiymoCatalog(uid: String): Flow<List<NiymoCatalogItem>> =
        niymoCatalogCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(NiymoCatalogItem::class.java, estimate) }
        }

    fun observeMemberNiymos(uid: String): Flow<List<MemberNiymoRecord>> =
        memberNiymosCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(MemberNiymoRecord::class.java, estimate) }
        }

    fun observeSevaks(uid: String): Flow<List<SevakRecord>> =
        sevaksCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(SevakRecord::class.java, estimate) }
        }

    fun observeSevakAttendance(uid: String): Flow<List<SevakAttendanceRecord>> =
        sevakAttendanceCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(SevakAttendanceRecord::class.java, estimate) }
        }

    fun observeYajmans(uid: String): Flow<List<YajmanRecord>> =
        yajmansCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(YajmanRecord::class.java, estimate) }
        }

    fun observeYajmanSevaTypes(uid: String): Flow<List<YajmanSevaType>> =
        yajmanSevaTypesCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(YajmanSevaType::class.java, estimate) }
        }

    fun observeYajmanUtsavs(uid: String): Flow<List<YajmanUtsavItem>> =
        yajmanUtsavsCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(YajmanUtsavItem::class.java, estimate) }
        }

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> =
        attendanceCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(AttendanceRecord::class.java, estimate) }
        }

    fun observeAttendanceEvents(uid: String): Flow<List<AttendanceEventItem>> =
        attendanceEventsCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(AttendanceEventItem::class.java, estimate) }
        }

    fun observeSettings(uid: String): Flow<MandirSettings> =
        settingsDoc(uid).snapshots().map { snap ->
            snap.toObject(MandirSettings::class.java, estimate) ?: MandirSettings(userId = uid)
        }

    fun observeEditors(uid: String): Flow<List<EditorEntry>> =
        editorsCol(uid).snapshots().map { snap ->
            snap.documents.mapNotNull { it.toObject(EditorEntry::class.java, estimate) }
        }

    suspend fun saveMember(uid: String, member: MemberRecord): Result<MemberRecord> = runCatching {
        val docId = sanitizeFirestoreDocId(member.rmId, "rm")
        val ref = membersCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val safeSource = if (member.source in listOf("CSV", "APP", "SHEET")) member.source else "APP"
        val safeGender = normalizeGenderValue(member.gender)
        val safeAlumni = normalizeYesNoValue(member.vanthaliAlumni)
        val safeSatsangi = normalizeYesNoValue(member.satsangi)
        val safeVillage = member.village?.trim()?.take(100).orEmpty()
        val safeCity = member.city.trim().ifBlank { safeVillage }.take(100)
        val finalPhoto = member.photoPath?.trim()?.take(500) ?: ""
        val savedRecord = member.copy(
            id = docId,
            userId = uid,
            city = safeCity,
            village = safeVillage.ifBlank { safeCity }.ifBlank { null },
            gender = safeGender.ifBlank { null },
            vanthaliAlumni = safeAlumni.ifBlank { null },
            satsangi = safeSatsangi.ifBlank { null },
            photoPath = finalPhoto,
            source = safeSource
        )
        val fields = mutableMapOf<String, Any>(
            "rmId" to member.rmId.trim().take(64),
            "memberName" to member.memberName.trim().take(160),
            "mobile" to member.mobile.trim().take(32),
            "city" to safeCity,
            "birthDate" to member.birthDate?.trim()?.take(32).orEmpty(),
            "gender" to safeGender,
            "addressLine" to member.addressLine?.trim()?.take(250).orEmpty(),
            "village" to safeVillage.ifBlank { safeCity },
            "taluka" to member.taluka?.trim()?.take(100).orEmpty(),
            "district" to member.district?.trim()?.take(100).orEmpty(),
            "state" to member.state?.trim()?.take(100).orEmpty(),
            "country" to member.country?.trim()?.take(100).orEmpty(),
            "area" to member.area?.trim()?.take(120).orEmpty(),
            "pincode" to member.pincode?.trim()?.take(16).orEmpty(),
            "education" to member.education?.trim()?.take(160).orEmpty(),
            "occupation" to member.occupation?.trim()?.take(160).orEmpty(),
            "nativeVillage" to member.nativeVillage?.trim()?.take(100).orEmpty(),
            "vanthaliAlumni" to safeAlumni,
            "satsangi" to safeSatsangi,
            "email" to member.email?.trim()?.take(150).orEmpty(),
            "photoPath" to finalPhoto,
            "notes" to member.notes?.trim()?.take(500).orEmpty(),
            "deletedFlag" to (member.deletedFlag ?: false),
            "source" to safeSource,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!exists) {
            fields["userId"] = uid
            fields["createdAt"] = FieldValue.serverTimestamp()
            ref.set(fields).await()
        } else {
            fields.remove("rmId")
            ref.update(fields).await()
        }
        savedRecord
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/members")
    }

    suspend fun bulkWriteMembers(
        uid: String,
        records: List<Pair<MemberRecord, Boolean>>, // (record, alreadyExists)
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Result<Int> = runCatching {
        val total = records.size
        if (total == 0) return@runCatching 0
        var done = 0
        records.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (member, exists) ->
                val docId = sanitizeFirestoreDocId(member.rmId, "rm")
                val ref = membersCol(uid).document(docId)
                val safeSource = if (member.source in listOf("CSV", "APP", "SHEET")) member.source else "APP"
                val safeGender = normalizeGenderValue(member.gender)
                val safeAlumni = normalizeYesNoValue(member.vanthaliAlumni)
                val safeSatsangi = normalizeYesNoValue(member.satsangi)
                val safeVillage = member.village?.trim()?.take(100).orEmpty()
                val safeCity = member.city.trim().ifBlank { safeVillage }.take(100)
                val fields = mutableMapOf<String, Any>(
                    "memberName" to member.memberName.trim().take(160),
                    "mobile" to member.mobile.trim().take(32),
                    "city" to safeCity,
                    "birthDate" to member.birthDate?.trim()?.take(32).orEmpty(),
                    "gender" to safeGender,
                    "addressLine" to member.addressLine?.trim()?.take(250).orEmpty(),
                    "village" to safeVillage.ifBlank { safeCity },
                    "taluka" to member.taluka?.trim()?.take(100).orEmpty(),
                    "district" to member.district?.trim()?.take(100).orEmpty(),
                    "state" to member.state?.trim()?.take(100).orEmpty(),
                    "country" to member.country?.trim()?.take(100).orEmpty(),
                    "area" to member.area?.trim()?.take(120).orEmpty(),
                    "pincode" to member.pincode?.trim()?.take(16).orEmpty(),
                    "education" to member.education?.trim()?.take(160).orEmpty(),
                    "occupation" to member.occupation?.trim()?.take(160).orEmpty(),
                    "nativeVillage" to member.nativeVillage?.trim()?.take(100).orEmpty(),
                    "vanthaliAlumni" to safeAlumni,
                    "satsangi" to safeSatsangi,
                    "email" to member.email?.trim()?.take(150).orEmpty(),
                    "photoPath" to member.photoPath?.trim()?.take(500).orEmpty(),
                    "notes" to member.notes?.trim()?.take(500).orEmpty(),
                    "deletedFlag" to (member.deletedFlag ?: false),
                    "source" to safeSource,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    fields["userId"] = uid
                    fields["rmId"] = member.rmId.trim().take(64)
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    batch.set(ref, fields)
                } else {
                    batch.update(ref, fields)
                }
            }
            batch.commit().await()
            done += chunk.size
            onProgress?.invoke(done, total)
        }
        done
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/members")
    }

    suspend fun saveFamilyMember(uid: String, record: FamilyMemberRecord): Result<FamilyMemberRecord> = runCatching {
        val docId = if (record.id.isNotBlank()) sanitizeFirestoreDocId(record.id, "fam")
        else "fam_${System.currentTimeMillis()}_${(10..99).random()}"
        val ref = familyCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val safeAlumni = normalizeYesNoValue(record.vanthaliAlumni).ifBlank { null }
        val safeSatsangi = normalizeYesNoValue(record.satsangi).ifBlank { null }
        val edu = record.education?.trim()?.take(160)
        val occ = record.occupation?.trim()?.take(160)
        val combinedEduWork = record.educationOrWork?.trim()?.takeIf { it.isNotBlank() }?.take(160)
            ?: listOfNotNull(edu?.takeIf { it.isNotBlank() }, occ?.takeIf { it.isNotBlank() })
                .joinToString(" / ")
                .take(160)
                .ifBlank { null }
        val linkedRm = record.memberRmId?.trim()?.take(64)?.ifBlank { null }
        val saved = record.copy(
            id = docId,
            userId = uid,
            memberRmId = linkedRm,
            education = edu,
            occupation = occ,
            educationOrWork = combinedEduWork,
            vanthaliAlumni = safeAlumni,
            satsangi = safeSatsangi
        )
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberRmId" to linkedRm,
                "headMemberName" to record.headMemberName.trim().take(160),
                "name" to record.name.trim().take(160),
                "photoPath" to record.photoPath?.trim()?.take(500),
                "relation" to record.relation.trim().take(60),
                "birthDate" to record.birthDate?.trim()?.take(32),
                "mobile" to record.mobile.trim().take(32),
                "age" to record.age.coerceIn(0, 130),
                "gender" to record.gender?.trim()?.take(32),
                "education" to edu,
                "occupation" to occ,
                "educationOrWork" to combinedEduWork,
                "city" to record.city?.trim()?.take(100),
                "vanthaliAlumni" to safeAlumni,
                "satsangi" to safeSatsangi,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "rmId" to record.rmId.trim().take(64),
                "memberRmId" to linkedRm,
                "headMemberName" to record.headMemberName.trim().take(160),
                "name" to record.name.trim().take(160),
                "photoPath" to record.photoPath?.trim()?.take(500),
                "relation" to record.relation.trim().take(60),
                "birthDate" to record.birthDate?.trim()?.take(32),
                "mobile" to record.mobile.trim().take(32),
                "age" to record.age.coerceIn(0, 130),
                "gender" to record.gender?.trim()?.take(32),
                "education" to edu,
                "occupation" to occ,
                "educationOrWork" to combinedEduWork,
                "city" to record.city?.trim()?.take(100),
                "vanthaliAlumni" to safeAlumni,
                "satsangi" to safeSatsangi,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/familyMembers")
    }

    suspend fun deleteFamilyMember(uid: String, id: String): Result<Unit> = runCatching {
        familyCol(uid).document(sanitizeFirestoreDocId(id, "fam")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/familyMembers/$id")
    }

    suspend fun deleteFamilyIdsBatch(uid: String, ids: List<String>): Result<Int> = runCatching {
        if (ids.isEmpty()) return@runCatching 0
        var deleted = 0
        ids.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rawId ->
                batch.delete(familyCol(uid).document(sanitizeFirestoreDocId(rawId, "fam")))
            }
            batch.commit().await()
            deleted += chunk.size
        }
        deleted
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/familyMembers")
    }

    suspend fun bulkWriteFamilyMembers(
        uid: String,
        records: List<Pair<FamilyMemberRecord, Boolean>>, // (record, alreadyExists)
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Result<Int> = runCatching {
        val total = records.size
        if (total == 0) return@runCatching 0
        var done = 0
        records.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (record, exists) ->
                val docId = sanitizeFirestoreDocId(
                    record.id.ifBlank { "fam_self_${record.rmId}" },
                    "fam"
                )
                val ref = familyCol(uid).document(docId)
                val safeAlumni = normalizeYesNoValue(record.vanthaliAlumni).ifBlank { null }
                val safeSatsangi = normalizeYesNoValue(record.satsangi).ifBlank { null }
                val edu = record.education?.trim()?.take(160)?.ifBlank { null }
                val occ = record.occupation?.trim()?.take(160)?.ifBlank { null }
                val combinedEduWork = record.educationOrWork?.trim()?.take(160)?.ifBlank { null }
                    ?: listOfNotNull(edu, occ).joinToString(" / ").take(160).ifBlank { null }
                val baseFields = mutableMapOf<String, Any>(
                    "rmId" to record.rmId.trim().take(64),
                    "headMemberName" to record.headMemberName.trim().take(160),
                    "name" to record.name.trim().take(160),
                    "relation" to record.relation.trim().ifBlank { "પોતે" }.take(60),
                    "mobile" to record.mobile.trim().take(32),
                    "age" to record.age.coerceIn(0, 130),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                record.memberRmId?.trim()?.take(64)?.ifBlank { null }?.let { baseFields["memberRmId"] = it }
                record.photoPath?.trim()?.take(500)?.ifBlank { null }?.let { baseFields["photoPath"] = it }
                record.birthDate?.trim()?.take(32)?.ifBlank { null }?.let { baseFields["birthDate"] = it }
                record.gender?.trim()?.take(32)?.ifBlank { null }?.let { baseFields["gender"] = it }
                edu?.let { baseFields["education"] = it }
                occ?.let { baseFields["occupation"] = it }
                combinedEduWork?.let { baseFields["educationOrWork"] = it }
                record.city?.trim()?.take(100)?.ifBlank { null }?.let { baseFields["city"] = it }
                safeAlumni?.let { baseFields["vanthaliAlumni"] = it }
                safeSatsangi?.let { baseFields["satsangi"] = it }

                if (!exists) {
                    baseFields["userId"] = uid
                    baseFields["createdAt"] = FieldValue.serverTimestamp()
                    batch.set(ref, baseFields)
                } else {
                    batch.update(ref, baseFields)
                }
            }
            batch.commit().await()
            done += chunk.size
            onProgress?.invoke(done, total)
        }
        done
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/familyMembers")
    }

    suspend fun saveNiymoConsent(uid: String, record: NiymoConsentRecord): Result<NiymoConsentRecord> = runCatching {
        require(record.accepted) { "નિયમો સ્વીકારવા જરૂરી છે." }
        val docId = sanitizeFirestoreDocId("nc_${record.rmId}", "nc")
        val ref = niymoCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = record.copy(id = docId, userId = uid)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "niymoVersion" to record.niymoVersion.trim().take(32),
                "accepted" to true,
                "confirmationCode" to record.confirmationCode.trim().take(64),
                "notes" to record.notes?.trim()?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "niymoVersion" to record.niymoVersion.trim().take(32),
                "accepted" to true,
                "confirmationCode" to record.confirmationCode.trim().take(64),
                "notes" to record.notes?.trim()?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/niymoConsents")
    }

    suspend fun deleteNiymoConsent(uid: String, id: String): Result<Unit> = runCatching {
        niymoCol(uid).document(sanitizeFirestoreDocId(id, "nc")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/niymoConsents/$id")
    }

    suspend fun saveNiymoCatalogItem(uid: String, item: NiymoCatalogItem): Result<NiymoCatalogItem> = runCatching {
        val docId = if (item.id.isNotBlank()) sanitizeFirestoreDocId(item.id, "cat")
        else "cat_${System.currentTimeMillis()}_${(10..99).random()}"
        val ref = niymoCatalogCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = item.copy(id = docId, userId = uid)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "title" to item.title.trim().take(160),
                "category" to item.category.trim().ifBlank { "ભજન" }.take(80),
                "description" to item.description?.trim()?.take(300),
                "defaultTarget" to item.defaultTarget?.trim()?.take(120),
                "active" to item.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "title" to item.title.trim().take(160),
                "category" to item.category.trim().ifBlank { "ભજન" }.take(80),
                "description" to item.description?.trim()?.take(300),
                "defaultTarget" to item.defaultTarget?.trim()?.take(120),
                "active" to item.active,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/niymoCatalog")
    }

    suspend fun deleteNiymoCatalogItem(uid: String, id: String): Result<Unit> = runCatching {
        niymoCatalogCol(uid).document(sanitizeFirestoreDocId(id, "cat")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/niymoCatalog/$id")
    }

    suspend fun saveMemberNiymo(uid: String, record: MemberNiymoRecord): Result<MemberNiymoRecord> = runCatching {
        val docId = if (record.id.isNotBlank()) sanitizeFirestoreDocId(record.id, "mn")
        else sanitizeFirestoreDocId("mn_${record.rmId}_${System.currentTimeMillis()}_${(10..99).random()}", "mn")
        val ref = memberNiymosCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = record.copy(id = docId, userId = uid)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "catalogId" to record.catalogId?.trim()?.take(128),
                "ruleTitle" to record.ruleTitle.trim().take(160),
                "category" to record.category.trim().ifBlank { "ભજન" }.take(80),
                "targetNote" to record.targetNote?.trim()?.take(200),
                "startDate" to record.startDate.trim().take(24),
                "completed" to record.completed,
                "completedDate" to record.completedDate?.trim()?.take(24),
                "lastReminderSentAt" to record.lastReminderSentAt?.trim()?.take(32),
                "notes" to record.notes?.trim()?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "ruleTitle" to record.ruleTitle.trim().take(160),
                "category" to record.category.trim().ifBlank { "ભજન" }.take(80),
                "targetNote" to record.targetNote?.trim()?.take(200),
                "startDate" to record.startDate.trim().take(24),
                "completed" to record.completed,
                "completedDate" to record.completedDate?.trim()?.take(24),
                "lastReminderSentAt" to record.lastReminderSentAt?.trim()?.take(32),
                "notes" to record.notes?.trim()?.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/memberNiymos")
    }

    suspend fun toggleMemberNiymoCompleted(
        uid: String,
        id: String,
        completed: Boolean,
        completedDate: String
    ): Result<Unit> = runCatching {
        val updates = mapOf(
            "completed" to completed,
            "completedDate" to (if (completed) completedDate.trim().take(24) else ""),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        memberNiymosCol(uid).document(sanitizeFirestoreDocId(id, "mn")).update(updates).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.UPDATE, "users/$uid/memberNiymos/$id")
    }

    suspend fun markMemberNiymosReminderSent(
        uid: String,
        ids: List<String>,
        sentStamp: String
    ): Result<Unit> = runCatching {
        val batch = db.batch()
        ids.forEach { rawId ->
            val ref = memberNiymosCol(uid).document(sanitizeFirestoreDocId(rawId, "mn"))
            batch.update(
                ref,
                mapOf(
                    "lastReminderSentAt" to sentStamp.trim().take(32),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.UPDATE, "users/$uid/memberNiymos")
    }

    suspend fun deleteMemberNiymo(uid: String, id: String): Result<Unit> = runCatching {
        memberNiymosCol(uid).document(sanitizeFirestoreDocId(id, "mn")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/memberNiymos/$id")
    }

    suspend fun saveSevak(uid: String, record: SevakRecord): Result<SevakRecord> = runCatching {
        val docId = if (record.id.isNotBlank()) sanitizeFirestoreDocId(record.id, "sv")
        else sanitizeFirestoreDocId("sv_${record.rmId}_${System.currentTimeMillis() % 100000}", "sv")
        val ref = sevaksCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val safeStatus = if (record.status == "INACTIVE") "INACTIVE" else "ACTIVE"
        val saved = record.copy(id = docId, userId = uid, status = safeStatus)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "utsavName" to record.utsavName.trim().take(160),
                "department" to record.department.trim().take(100),
                "shift" to record.shift.trim().take(80),
                "roleNote" to record.roleNote?.trim()?.take(300),
                "status" to safeStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "utsavName" to record.utsavName.trim().take(160),
                "department" to record.department.trim().take(100),
                "shift" to record.shift.trim().take(80),
                "roleNote" to record.roleNote?.trim()?.take(300),
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/sevaks")
    }

    suspend fun deleteSevak(uid: String, id: String): Result<Unit> = runCatching {
        sevaksCol(uid).document(sanitizeFirestoreDocId(id, "sv")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/sevaks/$id")
    }

    suspend fun markSevakAttendance(uid: String, record: SevakAttendanceRecord): Result<SevakAttendanceRecord> =
        runCatching {
            val docId = sanitizeFirestoreDocId("sa_${record.sevakId}_${record.date}", "sa")
            val ref = sevakAttendanceCol(uid).document(docId)
            val exists = ref.get().await().exists()
            val safeStatus = if (record.status in listOf("PRESENT", "ABSENT", "LEAVE")) record.status else "PRESENT"
            val saved = record.copy(id = docId, userId = uid, status = safeStatus)
            if (!exists) {
                val map = mapOf(
                    "userId" to uid,
                    "sevakId" to record.sevakId.trim().take(128),
                    "rmId" to record.rmId.trim().take(64),
                    "memberName" to record.memberName.trim().take(160),
                    "mobile" to record.mobile?.trim()?.take(32),
                    "utsavName" to record.utsavName.trim().take(160),
                    "department" to record.department?.trim()?.take(100),
                    "date" to record.date.trim().take(24),
                    "presentTime" to record.presentTime.trim().take(32),
                    "status" to safeStatus,
                    "notes" to record.notes?.trim()?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(map).await()
            } else {
                val updates = mapOf(
                    "status" to safeStatus,
                    "presentTime" to record.presentTime.trim().take(32),
                    "notes" to record.notes?.trim()?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
            saved
        }.onFailure { e ->
            if (e is CancellationException) throw e
            if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/sevakAttendance")
        }

    suspend fun saveYajman(uid: String, record: YajmanRecord): Result<YajmanRecord> = runCatching {
        val docId = if (record.id.isNotBlank()) sanitizeFirestoreDocId(record.id, "yj")
        else "yj_${System.currentTimeMillis()}"
        val ref = yajmansCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val pledged = record.pledgedAmount.coerceIn(0.0, 100_000_000.0)
        val paid = record.paidAmount.coerceIn(0.0, 100_000_000.0)
        val safeStatus = when {
            paid >= pledged && pledged > 0 -> "PAID"
            paid > 0 -> "PARTIAL"
            record.paymentStatus in listOf("PENDING", "PARTIAL", "PAID") -> record.paymentStatus
            else -> "PENDING"
        }
        val safeMode = if (record.paymentMode in listOf("UPI", "CASH", "BANK", "CHEQUE")) record.paymentMode else "UPI"
        val saved = record.copy(id = docId, userId = uid, pledgedAmount = pledged, paidAmount = paid, paymentStatus = safeStatus, paymentMode = safeMode)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "utsavName" to record.utsavName.trim().take(160),
                "sevaType" to record.sevaType.trim().take(120),
                "pledgedAmount" to pledged,
                "paidAmount" to paid,
                "paymentStatus" to safeStatus,
                "paymentMode" to safeMode,
                "receiptNumber" to record.receiptNumber.trim().take(64),
                "transactionRef" to record.transactionRef?.trim()?.take(120),
                "notes" to record.notes?.trim()?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "utsavName" to record.utsavName.trim().take(160),
                "sevaType" to record.sevaType.trim().take(120),
                "pledgedAmount" to pledged,
                "paidAmount" to paid,
                "paymentStatus" to safeStatus,
                "paymentMode" to safeMode,
                "receiptNumber" to record.receiptNumber.trim().take(64),
                "transactionRef" to record.transactionRef?.trim()?.take(120),
                "notes" to record.notes?.trim()?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/yajmans")
    }

    suspend fun deleteYajman(uid: String, id: String): Result<Unit> = runCatching {
        yajmansCol(uid).document(sanitizeFirestoreDocId(id, "yj")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/yajmans/$id")
    }

    suspend fun saveYajmanSevaType(uid: String, item: YajmanSevaType): Result<YajmanSevaType> = runCatching {
        val docId = if (item.id.isNotBlank()) sanitizeFirestoreDocId(item.id, "ys")
        else "ys_${System.currentTimeMillis()}_${(10..99).random()}"
        val ref = yajmanSevaTypesCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val safeAmt = item.defaultAmount.coerceIn(0.0, 100_000_000.0)
        val saved = item.copy(id = docId, userId = uid, defaultAmount = safeAmt)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "name" to item.name.trim().take(160),
                "defaultAmount" to safeAmt,
                "active" to item.active,
                "notes" to item.notes?.trim()?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "name" to item.name.trim().take(160),
                "defaultAmount" to safeAmt,
                "active" to item.active,
                "notes" to item.notes?.trim()?.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/yajmanSevaTypes")
    }

    suspend fun deleteYajmanSevaType(uid: String, id: String): Result<Unit> = runCatching {
        yajmanSevaTypesCol(uid).document(sanitizeFirestoreDocId(id, "ys")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/yajmanSevaTypes/$id")
    }

    suspend fun saveYajmanUtsav(
        uid: String,
        item: YajmanUtsavItem,
        existingItems: List<YajmanUtsavItem>
    ): Result<YajmanUtsavItem> = runCatching {
        val docId = if (item.id.isNotBlank()) sanitizeFirestoreDocId(item.id, "yu")
        else "yu_${System.currentTimeMillis()}_${(10..99).random()}"
        val ref = yajmanUtsavsCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = item.copy(id = docId, userId = uid)

        if (item.isDefault) {
            val batch = db.batch()
            existingItems.filter { it.id != docId && it.isDefault }.forEach { other ->
                val otherRef = yajmanUtsavsCol(uid).document(sanitizeFirestoreDocId(other.id, "yu"))
                batch.update(
                    otherRef,
                    mapOf("isDefault" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            if (!exists) {
                val map = mapOf(
                    "userId" to uid,
                    "name" to item.name.trim().take(160),
                    "isDefault" to true,
                    "active" to item.active,
                    "notes" to item.notes?.trim()?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(ref, map)
            } else {
                val updates = mapOf(
                    "name" to item.name.trim().take(160),
                    "isDefault" to true,
                    "active" to item.active,
                    "notes" to item.notes?.trim()?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.update(ref, updates)
            }
            batch.commit().await()
        } else {
            if (!exists) {
                val map = mapOf(
                    "userId" to uid,
                    "name" to item.name.trim().take(160),
                    "isDefault" to false,
                    "active" to item.active,
                    "notes" to item.notes?.trim()?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(map).await()
            } else {
                val updates = mapOf(
                    "name" to item.name.trim().take(160),
                    "isDefault" to false,
                    "active" to item.active,
                    "notes" to item.notes?.trim()?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/yajmanUtsavs")
    }

    suspend fun deleteYajmanUtsav(uid: String, id: String): Result<Unit> = runCatching {
        yajmanUtsavsCol(uid).document(sanitizeFirestoreDocId(id, "yu")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/yajmanUtsavs/$id")
    }

    suspend fun saveAttendance(uid: String, record: AttendanceRecord): Result<AttendanceRecord> = runCatching {
        val docId = if (record.id.isNotBlank()) sanitizeFirestoreDocId(record.id, "at")
        else "at_${System.currentTimeMillis()}"
        val ref = attendanceCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = record.copy(id = docId, userId = uid)
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "rmId" to record.rmId.trim().take(64),
                "memberName" to record.memberName.trim().take(160),
                "mobile" to record.mobile.trim().take(32),
                "city" to record.city?.trim()?.take(100),
                "eventName" to record.eventName.trim().take(160),
                "date" to record.date.trim().take(24),
                "presentTime" to record.presentTime.trim().take(32),
                "dressCodeWorn" to record.dressCodeWorn,
                "smsNotified" to record.smsNotified,
                "notes" to record.notes?.trim()?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "eventName" to record.eventName.trim().take(160),
                "date" to record.date.trim().take(24),
                "presentTime" to record.presentTime.trim().take(32),
                "dressCodeWorn" to record.dressCodeWorn,
                "smsNotified" to record.smsNotified,
                "notes" to record.notes?.trim()?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/attendance")
    }

    suspend fun deleteAttendance(uid: String, id: String): Result<Unit> = runCatching {
        attendanceCol(uid).document(sanitizeFirestoreDocId(id, "at")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/attendance/$id")
    }

    suspend fun saveAttendanceEvent(
        uid: String,
        event: AttendanceEventItem,
        existingEvents: List<AttendanceEventItem>
    ): Result<AttendanceEventItem> = runCatching {
        val docId = if (event.id.isNotBlank()) sanitizeFirestoreDocId(event.id, "ev")
        else "ev_${System.currentTimeMillis()}_${(10..99).random()}"
        val ref = attendanceEventsCol(uid).document(docId)
        val exists = ref.get().await().exists()
        val saved = event.copy(id = docId, userId = uid)

        // If marking as default, unset isDefault on other events atomically
        if (event.isDefault) {
            val batch = db.batch()
            existingEvents.filter { it.id != docId && it.isDefault }.forEach { other ->
                val otherRef = attendanceEventsCol(uid).document(sanitizeFirestoreDocId(other.id, "ev"))
                batch.update(
                    otherRef,
                    mapOf("isDefault" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            if (!exists) {
                val map = mapOf(
                    "userId" to uid,
                    "name" to event.name.trim().take(160),
                    "isDefault" to true,
                    "active" to event.active,
                    "notes" to event.notes?.trim()?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(ref, map)
            } else {
                val updates = mapOf(
                    "name" to event.name.trim().take(160),
                    "isDefault" to true,
                    "active" to event.active,
                    "notes" to event.notes?.trim()?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.update(ref, updates)
            }
            batch.commit().await()
        } else {
            if (!exists) {
                val map = mapOf(
                    "userId" to uid,
                    "name" to event.name.trim().take(160),
                    "isDefault" to false,
                    "active" to event.active,
                    "notes" to event.notes?.trim()?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(map).await()
            } else {
                val updates = mapOf(
                    "name" to event.name.trim().take(160),
                    "isDefault" to false,
                    "active" to event.active,
                    "notes" to event.notes?.trim()?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
        }
        saved
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/attendanceEvents")
    }

    suspend fun deleteAttendanceEvent(uid: String, id: String): Result<Unit> = runCatching {
        attendanceEventsCol(uid).document(sanitizeFirestoreDocId(id, "ev")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/attendanceEvents/$id")
    }

    suspend fun updateSettings(uid: String, settings: MandirSettings): Result<Unit> = runCatching {
        val ref = settingsDoc(uid)
        val exists = ref.get().await().exists()
        val updates = mapOf(
            "mandirName" to settings.mandirName.ifBlank { "SGV Mandir" }.take(160),
            "activeUtsavName" to settings.activeUtsavName.take(160),
            "googleSheetUrl" to settings.googleSheetUrl.orEmpty().take(500),
            "googleSheetWebhookUrl" to settings.googleSheetWebhookUrl.orEmpty().take(500),
            "autoSheetSyncEnabled" to (settings.autoSheetSyncEnabled ?: true),
            "lastSheetSyncAt" to settings.lastSheetSyncAt.orEmpty().take(64),
            "lastSheetSyncCount" to (settings.lastSheetSyncCount ?: 0).coerceIn(0, 50000),
            "lastSheetPushAt" to settings.lastSheetPushAt.orEmpty().take(64),
            "lastSheetPushStatus" to settings.lastSheetPushStatus.orEmpty().take(200),
            "upiId" to settings.upiId.take(120),
            "upiPayeeName" to settings.upiPayeeName.take(120),
            "niymoRulesText" to settings.niymoRulesText.take(5000),
            "niymoSmsTemplate" to settings.niymoSmsTemplate.orEmpty().take(1500),
            "niymoReminderFrequency" to settings.niymoReminderFrequency.orEmpty().take(64),
            "attendanceSmsTemplate" to settings.attendanceSmsTemplate.orEmpty().take(1500),
            "yajmanUtsavName" to settings.yajmanUtsavName.orEmpty().take(160),
            "yajmanAcceptSmsTemplate" to settings.yajmanAcceptSmsTemplate.orEmpty().take(1500),
            "yajmanReminderSmsTemplate" to settings.yajmanReminderSmsTemplate.orEmpty().take(1500),
            "latestVersionCode" to (settings.latestVersionCode ?: 0).coerceIn(0, 1_000_000),
            "latestVersionName" to settings.latestVersionName.orEmpty().trim().take(32),
            "updateApkUrl" to settings.updateApkUrl.orEmpty().trim().take(500),
            "updateNotes" to settings.updateNotes.orEmpty().trim().take(1000),
            "forceUpdate" to (settings.forceUpdate == true),
            "editorPin" to settings.editorPin.orEmpty().take(20),
            "editorModeActive" to settings.editorModeActive,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!exists) {
            ref.set(updates + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
        } else {
            ref.update(updates).await()
        }
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/settings/main")
    }

    suspend fun saveEditor(uid: String, entry: EditorEntry): Result<Unit> = runCatching {
        val docId = if (entry.id.isNotBlank()) sanitizeFirestoreDocId(entry.id, "ed")
        else sanitizeFirestoreDocId("ed_${entry.editorEmail.substringBefore("@")}_${System.currentTimeMillis() % 10000}", "ed")
        val ref = editorsCol(uid).document(docId)
        val exists = ref.get().await().exists()
        if (!exists) {
            val map = mapOf(
                "userId" to uid,
                "editorName" to entry.editorName.trim().take(120),
                "editorEmail" to entry.editorEmail.trim().take(150),
                "role" to "EDITOR",
                "accessEnabled" to entry.accessEnabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(map).await()
        } else {
            val updates = mapOf(
                "editorName" to entry.editorName.trim().take(120),
                "editorEmail" to entry.editorEmail.trim().take(150),
                "accessEnabled" to entry.accessEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
        }
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.WRITE, "users/$uid/editors")
    }

    suspend fun deleteEditor(uid: String, id: String): Result<Unit> = runCatching {
        editorsCol(uid).document(sanitizeFirestoreDocId(id, "ed")).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e is Exception) handleFirestoreError(e, OperationType.DELETE, "users/$uid/editors/$id")
    }
}
