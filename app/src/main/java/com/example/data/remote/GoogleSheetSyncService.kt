package com.example.data.remote

import com.example.data.local.CsvDirectoryLoader
import com.example.data.local.DirectoryMemberEntity
import com.example.data.model.AttendanceRecord
import com.example.data.model.FamilyMemberRecord
import com.example.data.model.MemberNiymoRecord
import com.example.data.model.MemberRecord
import com.example.data.model.NiymoCatalogItem
import com.example.data.model.NiymoConsentRecord
import com.example.data.model.SevakAttendanceRecord
import com.example.data.model.SevakRecord
import com.example.data.model.YajmanRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DrivePhotoUploadResult(
    val fileId: String,
    val viewUrl: String,
    val directUrl: String
)

data class DrivePhotoLinkItem(
    val rmId: String,
    val memberName: String,
    val fileName: String,
    val fileId: String,
    val directUrl: String,
    val memberRmId: String = "",
    val oldPath: String = ""
)

data class DrivePhotoLinkResponse(
    val items: List<DrivePhotoLinkItem>,
    val scriptVersion: Int,
    val diagnosticMessage: String
)

data class StateLocationRow(
    val country: String,
    val state: String,
    val district: String,
    val taluka: String,
    val village: String
)

object GoogleSheetSyncService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun nowTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    }

    const val DEFAULT_PHOTO_ROOT_FOLDER_ID = "1AmyllAlWAkQCLE2CfmjCZT8BBZLqfA3b"

    /**
     * Cleans pasted Apps Script Web App URLs (removes whitespace/invisible chars,
     * strips accidental query params/trailing slash, and appends /exec when omitted).
     */
    fun normalizeWebhookUrl(rawUrl: String): String {
        var cleaned = rawUrl
            .replace(Regex("[\\s\\u200B-\\u200D\\uFEFF]+"), "")
            .trim()
        if (cleaned.isEmpty()) return ""
        if (cleaned.startsWith("https://script.google.com/macros/", ignoreCase = true)) {
            cleaned = cleaned.substringBefore('#').substringBefore('?')
        }
        cleaned = cleaned.trimEnd('/')
        if (Regex("^https://script\\.google\\.com/macros/s/[A-Za-z0-9_\\-]+$", RegexOption.IGNORE_CASE)
                .matches(cleaned)
        ) {
            cleaned = "$cleaned/exec"
        }
        return cleaned
    }

    fun webhookUrlWarning(rawUrl: String): String? {
        val raw = rawUrl.trim()
        if (raw.isEmpty()) return null
        val normalized = normalizeWebhookUrl(raw)
        return when {
            normalized.contains("docs.google.com/spreadsheets", ignoreCase = true) ||
                normalized.contains("drive.google.com", ignoreCase = true) ->
                "આ Google Sheet / Drive ની લિંક છે. અહીં Apps Script ની Web App URL (.../exec) પેસ્ટ કરો."
            normalized.endsWith("/dev", ignoreCase = true) ->
                "આ '/dev' ટેસ્ટ URL છે (HTTP 404/લોગિન એરર આપશે). Manage deployments માંથી '/exec' URL કોપી કરો."
            !normalized.startsWith("https://script.google.com/macros/s/", ignoreCase = true) ->
                "માન્ય Apps Script Web App URL 'https://script.google.com/macros/s/.../exec' થી શરૂ થાય છે."
            !normalized.endsWith("/exec", ignoreCase = true) ->
                "URL ના અંતે '/exec' હોવું જરૂરી છે."
            else -> null
        }
    }

    private fun webhookHttpError(code: Int, prefix: String = "Webhook"): String = when (code) {
        404 -> "$prefix HTTP 404: આ Web App URL ખોટી, અધૂરી અથવા જૂની/Delete થયેલ છે. Apps Script → Deploy → Manage deployments માંથી ચાલુ 'Web app URL' (.../exec) કોપી કરીને Admin માં સેવ કરો."
        401, 403 -> "$prefix HTTP $code: Apps Script → Deploy → Manage deployments → Edit માં 'Execute as: Me' અને 'Who has access: Anyone' રાખો."
        else -> "$prefix HTTP $code"
    }

    /**
     * Converts any Google Sheets URL (/edit, /view, /pub) into a direct CSV download URL.
     */
    fun toCsvExportUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("output=csv", ignoreCase = true) ||
            trimmed.contains("format=csv", ignoreCase = true)
        ) {
            return trimmed
        }
        val docIdRegex = Regex("/spreadsheets/d/([a-zA-Z0-9\\-_]+)")
        val match = docIdRegex.find(trimmed)
        if (match != null) {
            val docId = match.groupValues[1]
            val gidRegex = Regex("[?&#]gid=([0-9]+)")
            val gid = gidRegex.find(trimmed)?.groupValues?.get(1) ?: "0"
            return "https://docs.google.com/spreadsheets/d/$docId/export?format=csv&gid=$gid"
        }
        return trimmed
    }

    suspend fun fetchMembersFromSheet(rawUrl: String): Result<List<DirectoryMemberEntity>> =
        withContext(Dispatchers.IO) {
            val exportUrl = toCsvExportUrl(rawUrl)
            if (exportUrl.isBlank() || !(exportUrl.startsWith("https://") || exportUrl.startsWith("http://"))) {
                return@withContext Result.failure(IllegalArgumentException("માન્ય Google Sheet લિંક દાખલ કરો."))
            }
            try {
                val request = Request.Builder()
                    .url(exportUrl)
                    .get()
                    .header("Accept", "text/csv,text/plain,*/*")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Google Sheet ખુલી શકી નથી (HTTP ${response.code}). શીટને 'Anyone with the link can view' અથવા 'Publish to web (CSV)' કરો.")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || body.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true)) {
                        return@withContext Result.failure(
                            IllegalStateException("શીટનો CSV ડેટા મળ્યો નથી. કૃપા કરીને શીટ પબ્લિક / Publish to Web (CSV) કરીને ફરી પ્રયત્ન કરો.")
                        )
                    }
                    val parsed = CsvDirectoryLoader.parseCsvText(body, source = "SHEET")
                    if (parsed.isEmpty()) {
                        return@withContext Result.failure(
                            IllegalStateException("શીટમાં માન્ય RM_ID અને Member Name કોલમ મળ્યા નથી.")
                        )
                    }
                    Result.success(parsed)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun pushRowToWebhook(
        webhookUrl: String,
        sheetName: String,
        action: String,
        recordJson: JSONObject
    ): Result<String> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val payload = JSONObject().apply {
                put("sheetName", sheetName)
                put("action", action)
                put("timestamp", nowTimestamp())
                put("record", recordJson)
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success("લાઇવ અપડેટ સફળ ($sheetName)")
                } else {
                    Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val uploadClient = client.newBuilder()
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val photoLinkClient = client.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun uploadPhotoToDrive(
        webhookUrl: String,
        imageFile: File,
        fileName: String,
        subFolder: String = "Members"
    ): Result<DrivePhotoUploadResult> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        if (!imageFile.exists() || imageFile.length() == 0L) {
            return@withContext Result.failure(IllegalArgumentException("ફોટો ફાઇલ મળી નથી."))
        }
        try {
            val base64 = Base64.encodeToString(imageFile.readBytes(), Base64.NO_WRAP)
            val payload = JSONObject().apply {
                put("action", "UPLOAD_PHOTO")
                put("folderName", "SGV_Mandir_Photos")
                put("subFolder", subFolder)
                put("fileName", fileName)
                put("mimeType", "image/jpeg")
                put("base64", base64)
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            uploadClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(webhookHttpError(response.code, "Drive અપલોડ")))
                }
                val trimmed = body.trimStart()
                if (trimmed.isBlank() ||
                    trimmed.startsWith("<") ||
                    trimmed.contains("<html", ignoreCase = true)
                ) {
                    return@withContext Result.failure(
                        IllegalStateException("Drive પરવાનગી અથવા Deploy બાકી છે. Apps Script માં 'Deploy → Manage deployments → Edit → New version → Deploy' કરો.")
                    )
                }
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@withContext Result.failure(
                        IllegalStateException("Apps Script માંથી અમાન્ય જવાબ મળ્યો. નવી Script પેસ્ટ કરી New version Deploy કરો.")
                    )
                if (!json.optBoolean("ok", false)) {
                    val errText = json.optString("error").trim()
                    val friendly = if (errText.contains("DriveApp", ignoreCase = true) ||
                        errText.contains("permission", ignoreCase = true)
                    ) {
                        "Google Drive પરવાનગી બાકી છે. Apps Script માં 'showPhotoFolderUrl' એકવાર Run કરી Allow કરો અને New version Deploy કરો."
                    } else {
                        errText.ifBlank { "Google Drive અપલોડ નિષ્ફળ." }
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
                val fileId = json.optString("fileId").trim()
                val viewUrl = json.optString("viewUrl")
                    .ifBlank { json.optString("fileUrl") }
                    .ifBlank { json.optString("url") }
                    .trim()
                val directUrl = json.optString("directUrl").trim()
                    .ifBlank { if (fileId.isNotBlank()) "https://lh3.googleusercontent.com/d/$fileId=w800" else viewUrl }
                if (directUrl.isBlank()) {
                    val status = json.optString("status").trim()
                    val msg = if (status.equals("ROW_SYNC", ignoreCase = true) || status.isNotBlank()) {
                        "જૂની Apps Script ચાલુ છે! Admin માંથી નવી Script કોપી કરી Apps Script માં પેસ્ટ કરો, પછી 'Deploy → Manage deployments → Edit → Version: New version → Deploy' કરો."
                    } else {
                        "Drive લિંક મળી નથી. Apps Script માં નવી Script પેસ્ટ કરી New version Deploy કરો અને Drive પરવાનગી Allow કરો."
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                Result.success(
                    DrivePhotoUploadResult(
                        fileId = fileId,
                        viewUrl = viewUrl.ifBlank { directUrl },
                        directUrl = directUrl
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushFullSnapshotToWebhook(
        webhookUrl: String,
        members: List<MemberRecord>,
        families: List<FamilyMemberRecord>,
        niymos: List<NiymoConsentRecord>,
        niymoCatalog: List<NiymoCatalogItem> = emptyList(),
        memberNiymos: List<MemberNiymoRecord> = emptyList(),
        sevaks: List<SevakRecord>,
        sevakAttendance: List<SevakAttendanceRecord>,
        yajmans: List<YajmanRecord>,
        attendance: List<AttendanceRecord>
    ): Result<String> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val payload = JSONObject().apply {
                put("action", "FULL_SYNC")
                put("timestamp", nowTimestamp())
                put("sheets", JSONObject().apply {
                    put("Members", JSONArray().apply { members.forEach { put(it.toSheetJson()) } })
                    put("FamilyMembers", JSONArray().apply { families.forEach { put(it.toSheetJson()) } })
                    put("NiymoConsents", JSONArray().apply { niymos.forEach { put(it.toSheetJson()) } })
                    put("NiymoCatalog", JSONArray().apply { niymoCatalog.forEach { put(it.toSheetJson()) } })
                    put("MemberNiymos", JSONArray().apply { memberNiymos.forEach { put(it.toSheetJson()) } })
                    put("Sevaks", JSONArray().apply { sevaks.forEach { put(it.toSheetJson()) } })
                    put("SevakAttendance", JSONArray().apply { sevakAttendance.forEach { put(it.toSheetJson()) } })
                    put("Yajmans", JSONArray().apply { yajmans.forEach { put(it.toSheetJson()) } })
                    put("Attendance", JSONArray().apply { attendance.forEach { put(it.toSheetJson()) } })
                })
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val total = members.size + families.size + niymos.size + niymoCatalog.size +
                        memberNiymos.size + sevaks.size + sevakAttendance.size + yajmans.size + attendance.size
                    Result.success("કુલ $total રેકોર્ડ Google Sheet માં લાઇવ અપડેટ થયા!")
                } else {
                    Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushFamilyMembersSheetToWebhook(
        webhookUrl: String,
        families: List<FamilyMemberRecord>
    ): Result<String> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val payload = JSONObject().apply {
                put("action", "REPLACE_SHEET")
                put("sheetName", "FamilyMembers")
                put("timestamp", nowTimestamp())
                put("rows", JSONArray().apply { families.forEach { put(it.toSheetJson()) } })
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success("FamilyMembers માં ${families.size} સભ્યો Google Sheet માં અપડેટ થયા!")
                } else {
                    Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchFamilyMembersFromWebhook(
        webhookUrl: String
    ): Result<List<FamilyMemberRecord>> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val sep = if (url.contains("?")) "&" else "?"
            val request = Request.Builder()
                .url("${url}${sep}action=GET_SHEET&sheetName=FamilyMembers")
                .get()
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true)) {
                    return@withContext Result.failure(
                        IllegalStateException("નવી Apps Script કોપી કરી Deploy (Web App → Anyone) કરો.")
                    )
                }
                val json = JSONObject(body)
                val rows = json.optJSONArray("rows") ?: JSONArray()
                val result = ArrayList<FamilyMemberRecord>(rows.length())
                for (i in 0 until rows.length()) {
                    val obj = rows.optJSONObject(i) ?: continue
                    val rmId = obj.optString("RM_ID").ifBlank { obj.optString("rmId") }.trim()
                    val name = obj.optString("Name").ifBlank { obj.optString("Member Name") }.trim()
                    if (rmId.isEmpty() || name.isEmpty()) continue
                    val edu = obj.optString("Education").trim().ifBlank { null }
                    val occ = obj.optString("Occupation").trim().ifBlank { null }
                    val eduWork = obj.optString("EducationOrWork").trim().ifBlank {
                        listOfNotNull(edu, occ).joinToString(" / ").ifBlank { null }
                    }
                    val alumni = obj.optString("VanthaliAlumni").trim().takeIf { it == "હા" || it == "ના" }
                    val rawAge = obj.optInt("Age", obj.optString("Age").toIntOrNull() ?: 0).coerceIn(0, 130)
                    result.add(
                        FamilyMemberRecord(
                            id = obj.optString("id").trim(),
                            rmId = rmId,
                            memberRmId = obj.optString("MemberRM_ID").ifBlank { obj.optString("memberRmId") }.trim().ifBlank { null },
                            headMemberName = obj.optString("HeadMember").ifBlank { name }.trim(),
                            name = name,
                            photoPath = obj.optString("Photo").trim().ifBlank { null },
                            relation = obj.optString("Relation").trim().ifBlank { "પોતે" },
                            birthDate = obj.optString("BirthDate").trim().ifBlank { null },
                            mobile = obj.optString("Mobile").trim(),
                            age = rawAge,
                            gender = obj.optString("Gender").trim().ifBlank { null },
                            education = edu,
                            occupation = occ,
                            educationOrWork = eduWork,
                            city = obj.optString("City").trim().ifBlank { null },
                            vanthaliAlumni = alumni,
                            satsangi = obj.optString("Satsangi").trim().takeIf { it == "હા" || it == "ના" }
                        )
                    )
                }
                Result.success(result)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchStateLocationsFromWebhook(
        webhookUrl: String
    ): Result<List<StateLocationRow>> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val sep = if (url.contains("?")) "&" else "?"
            val request = Request.Builder()
                .url("${url}${sep}action=GET_SHEET&sheetName=State")
                .get()
                .header("Accept", "application/json")
                .build()
            uploadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.trimStart().startsWith("<")) {
                    return@withContext Result.failure(
                        IllegalStateException("નવી Apps Script પેસ્ટ કરી Deploy → New version કરો.")
                    )
                }
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@withContext Result.failure(IllegalStateException("State ટેબનો જવાબ અમાન્ય છે."))
                val rows = json.optJSONArray("rows") ?: JSONArray()
                val out = ArrayList<StateLocationRow>(rows.length())
                fun findVal(obj: JSONObject, keys: List<String>): String {
                    val iter = obj.keys()
                    while (iter.hasNext()) {
                        val k = iter.next()
                        val kl = k.trim().lowercase()
                        if (keys.any { kl == it || kl.contains(it) }) {
                            val v = obj.optString(k).trim()
                            if (v.isNotEmpty()) return v
                        }
                    }
                    return ""
                }
                for (i in 0 until rows.length()) {
                    val obj = rows.optJSONObject(i) ?: continue
                    val country = findVal(obj, listOf("country", "દેશ")).ifBlank { "ભારત" }
                    val state = findVal(obj, listOf("state", "રાજ્ય", "રાજય"))
                    val district = findVal(obj, listOf("district", "જિલ્લો", "જીલ્લો", "jillo"))
                    val taluka = findVal(obj, listOf("taluka", "તાલુકો", "taluko"))
                    val village = findVal(obj, listOf("village", "city", "ગામ", "શહેર", "gam"))
                    if (state.isBlank() && district.isBlank() && taluka.isBlank() && village.isBlank()) continue
                    out.add(
                        StateLocationRow(
                            country = country,
                            state = state,
                            district = district,
                            taluka = taluka,
                            village = village
                        )
                    )
                }
                Result.success(out)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePhotoFromDrive(
        webhookUrl: String,
        photoUrl: String,
        subFolder: String = "Members"
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://") || photoUrl.isBlank()) {
            return@withContext Result.success(false)
        }
        val fileIdRegex = Regex("/d/([a-zA-Z0-9\\-_]+)")
        val fileId = fileIdRegex.find(photoUrl)?.groupValues?.get(1).orEmpty()
        if (fileId.isBlank()) return@withContext Result.success(false)
        try {
            val payload = JSONObject().apply {
                put("action", "DELETE_PHOTO")
                put("folderName", "SGV_Mandir_Photos")
                put("subFolder", subFolder)
                put("fileId", fileId)
            }
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            uploadClient.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun linkPhotosFromDriveSheet(
        webhookUrl: String
    ): Result<DrivePhotoLinkResponse> = withContext(Dispatchers.IO) {
        val url = normalizeWebhookUrl(webhookUrl)
        if (url.isEmpty() || !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("માન્ય Apps Script Webhook URL દાખલ કરો."))
        }
        try {
            val sep = if (url.contains("?")) "&" else "?"
            val request = Request.Builder()
                .url("${url}${sep}action=LINK_PHOTOS&subFolder=Members&_t=${System.currentTimeMillis()}")
                .get()
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build()
            photoLinkClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(webhookHttpError(response.code)))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.trimStart().startsWith("<")) {
                    return@withContext Result.failure(
                        IllegalStateException("નવી Apps Script (v8) પેસ્ટ કરી Deploy → Manage deployments → Edit → New version → Deploy કરો.")
                    )
                }
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@withContext Result.failure(IllegalStateException("Photo લિંક જવાબ અમાન્ય છે."))
                if (!json.optBoolean("ok", false)) {
                    return@withContext Result.failure(
                        IllegalStateException(json.optString("error").ifBlank { "Photo લિંક કરવામાં ભૂલ આવી." })
                    )
                }
                val scriptVer = json.optInt("scriptVersion", 0)
                    .takeIf { it > 0 }
                    ?: json.optString("scriptVersion").trim().toIntOrNull()
                    ?: 0
                val urlTail = if (url.length > 34) "...${url.takeLast(30)}" else url
                val diagObj = json.optJSONObject("diag")
                val diagMsg = if (diagObj != null) {
                    buildString {
                        val sgv = diagObj.optInt("sgvFolders", 0)
                        val mem = diagObj.optInt("membersFolders", 0)
                        val files = diagObj.optInt("filesScanned", 0)
                        val elapsed = diagObj.optLong("elapsedMs", 0L)
                        val budgetHit = diagObj.optBoolean("budgetHit", false)
                        val email = diagObj.optString("userEmail").trim()
                        val folders = diagObj.optJSONArray("folderPaths")?.let { arr ->
                            (0 until arr.length()).joinToString(" | ") { arr.optString(it) }
                        }.orEmpty()
                        val tabs = diagObj.optJSONArray("sheetNames")?.let { arr ->
                            (0 until arr.length()).joinToString(", ") { arr.optString(it) }
                        }.orEmpty()
                        val sample = diagObj.optString("missingSample").trim()
                        val photoSample = diagObj.optJSONArray("photoColSamples")?.let { arr ->
                            (0 until arr.length()).joinToString(" | ") { arr.optString(it) }
                        }.orEmpty()
                        append("URL: $urlTail\n")
                        if (email.isNotBlank()) append("Account: $email • ")
                        append("Folders: SGV=$sgv, Members=$mem, Files=$files")
                        if (elapsed > 0L) append(" (${elapsed}ms${if (budgetHit) ", partial" else ""})")
                        if (folders.isNotBlank()) append("\nScanned: $folders")
                        if (tabs.isNotBlank()) append("\nTabs: $tabs")
                        if (photoSample.isNotBlank()) append("\nSheet sample: $photoSample")
                        if (sample.isNotBlank()) append("\nMissing: $sample")
                    }
                } else {
                    val keys = buildList {
                        val iter = json.keys()
                        while (iter.hasNext()) add(iter.next())
                    }.joinToString(", ")
                    val rawPreview = body.replace(Regex("\\s+"), " ").trim().take(180)
                    "URL: $urlTail\nKeys: ${keys.ifBlank { "none" }}\nજવાબ: $rawPreview"
                }
                val itemsArr = json.optJSONArray("items") ?: JSONArray()
                val out = ArrayList<DrivePhotoLinkItem>(itemsArr.length())
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.optJSONObject(i) ?: continue
                    val fileId = obj.optString("fileId").trim()
                    val rawDirectUrl = obj.optString("directUrl").trim()
                    val normalizedUrl = com.example.util.FaceRecognitionHelper.normalizeDriveImageUrl(
                        rawDirectUrl.ifBlank {
                            if (fileId.isNotBlank()) "https://lh3.googleusercontent.com/d/$fileId=w800" else ""
                        }
                    )
                    if (normalizedUrl.isBlank()) continue
                    out.add(
                        DrivePhotoLinkItem(
                            rmId = obj.optString("rmId").trim(),
                            memberName = obj.optString("memberName").trim(),
                            fileName = obj.optString("fileName").trim(),
                            fileId = fileId,
                            directUrl = normalizedUrl,
                            memberRmId = obj.optString("memberRmId").trim(),
                            oldPath = obj.optString("oldPath").trim()
                        )
                    )
                }
                Result.success(
                    DrivePhotoLinkResponse(
                        items = out,
                        scriptVersion = scriptVer,
                        diagnosticMessage = diagMsg
                    )
                )
            }
        } catch (e: java.net.SocketTimeoutException) {
            Result.failure(
                IllegalStateException("ટાઇમ આઉટ: Script v7 ફોટા સ્કેન/શેર કરવામાં ધીમી છે. ઝડપી Script v8 પેસ્ટ કરી New version Deploy કરો.")
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun MemberRecord.toSheetJson() = JSONObject().apply {
        put("id", rmId)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Photo", photoPath.orEmpty())
        put("BirthDate", birthDate.orEmpty())
        put("Gender", gender.orEmpty())
        put("Mobile", mobile)
        put("Address", addressLine.orEmpty())
        put("Village", village.orEmpty().ifBlank { city })
        put("City", city.ifBlank { village.orEmpty() })
        put("Taluka", taluka.orEmpty())
        put("District", district.orEmpty())
        put("State", state.orEmpty())
        put("Country", country.orEmpty())
        put("Area", area.orEmpty())
        put("Pincode", pincode.orEmpty())
        put("Education", education.orEmpty())
        put("Occupation", occupation.orEmpty())
        put("NativeVillage", nativeVillage.orEmpty())
        put("VanthaliAlumni", vanthaliAlumni.orEmpty())
        put("Satsangi", satsangi.orEmpty())
        put("Email", email.orEmpty())
        put("Notes", notes.orEmpty())
        put("Source", source)
        put("Deleted", deletedFlag == true)
        put("UpdatedAt", nowTimestamp())
    }

    fun FamilyMemberRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("MemberRM_ID", memberRmId.orEmpty())
        put("HeadMember", headMemberName)
        put("Name", name)
        put("Photo", photoPath.orEmpty())
        put("Relation", relation)
        put("BirthDate", birthDate.orEmpty())
        put("Age", age)
        put("Gender", gender.orEmpty())
        put("Mobile", mobile)
        put("Education", education.orEmpty())
        put("Occupation", occupation.orEmpty())
        put("City", city.orEmpty())
        put("VanthaliAlumni", vanthaliAlumni.orEmpty())
        put("Satsangi", satsangi.orEmpty())
        put("EducationOrWork", educationOrWork.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    fun NiymoConsentRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile)
        put("City", city.orEmpty())
        put("Version", niymoVersion)
        put("Accepted", if (accepted) "હા" else "ના")
        put("ConfirmationCode", confirmationCode)
        put("Notes", notes.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    fun NiymoCatalogItem.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("Title", title)
        put("Category", category)
        put("Description", description.orEmpty())
        put("DefaultTarget", defaultTarget.orEmpty())
        put("Active", if (active) "હા" else "ના")
        put("UpdatedAt", nowTimestamp())
    }

    fun MemberNiymoRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile)
        put("City", city.orEmpty())
        put("RuleTitle", ruleTitle)
        put("Category", category)
        put("TargetNote", targetNote.orEmpty())
        put("StartDate", startDate)
        put("Status", if (completed) "પૂર્ણ" else "ચાલુ")
        put("CompletedDate", completedDate.orEmpty())
        put("LastReminderSentAt", lastReminderSentAt.orEmpty())
        put("Notes", notes.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    fun SevakRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile)
        put("City", city.orEmpty())
        put("UtsavName", utsavName)
        put("Department", department)
        put("Shift", shift)
        put("RoleNote", roleNote.orEmpty())
        put("Status", status)
        put("UpdatedAt", nowTimestamp())
    }

    fun SevakAttendanceRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("SevakId", sevakId)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile.orEmpty())
        put("UtsavName", utsavName)
        put("Department", department.orEmpty())
        put("Date", date)
        put("Time", presentTime)
        put("Status", status)
        put("Notes", notes.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    fun YajmanRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile)
        put("City", city.orEmpty())
        put("UtsavName", utsavName)
        put("SevaType", sevaType)
        put("PledgedAmount", pledgedAmount)
        put("PaidAmount", paidAmount)
        put("PaymentStatus", paymentStatus)
        put("PaymentMode", paymentMode)
        put("ReceiptNo", receiptNumber)
        put("TxnRef", transactionRef.orEmpty())
        put("Notes", notes.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    fun AttendanceRecord.toSheetJson() = JSONObject().apply {
        put("id", id)
        put("RM_ID", rmId)
        put("Member Name", memberName)
        put("Mobile", mobile)
        put("City", city.orEmpty())
        put("EventName", eventName)
        put("Date", date)
        put("Time", presentTime)
        put("DressCodeWorn", if (dressCodeWorn) "હા" else "ના")
        put("SmsNotified", if (smsNotified) "હા" else "ના")
        put("Notes", notes.orEmpty())
        put("UpdatedAt", nowTimestamp())
    }

    const val APPS_SCRIPT_TEMPLATE = """function onOpen(){
SpreadsheetApp.getUi().createMenu('SGV Mandir')
.addItem('Reg.Member → FamilyMembers ઉમેરો','syncRegMembersToFamilyMembers')
.addItem('FamilyMembers → Reg.Member મર્જ કરો','mergeFamilyIntoRegMembers')
.addItem('Photo ટેબને Google Drive સાથે લિંક કરો','linkPhotoTabToDriveMenu')
.addItem('Drive ફોટો તપાસ (Diagnose)','diagnoseDrivePhotosMenu')
.addItem('ફોટો ફોલ્ડર લિંક જુઓ (Google Drive)','showPhotoFolderUrl')
.addToUi();
}
function j_(o){return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);}
function ok(m){return j_({ok:true,status:m});}
function fc_(p,n){var i=p.getFoldersByName(n);return i.hasNext()?i.next():p.createFolder(n);}
var ROOT_ID='1AmyllAlWAkQCLE2CfmjCZT8BBZLqfA3b';
function gr_(){try{return DriveApp.getFolderById(ROOT_ID);}catch(e){return fc_(DriveApp.getRootFolder(),'SGV_Mandir_Photos');}}
function showPhotoFolderUrl(){SpreadsheetApp.getUi().alert('SGV_Mandir_Photos:\n'+gr_().getUrl());}
function fcol_(l,ks,fb){for(var k=0;k<ks.length;k++){var i=l.indexOf(ks[k]);if(i>=0)return i;}for(var j=0;j<l.length;j++)for(var k2=0;k2<ks.length;k2++)if(l[j].indexOf(ks[k2])>=0)return j;return fb!==undefined?fb:-1;}
function nt_(s){return String(s||'').toLowerCase().replace(/[^a-z0-9]/g,'');}
function fsh_(ss,ks){var o=[];ss.getSheets().forEach(function(s){if(ks.indexOf(nt_(s.getName()))>=0)o.push(s);});return o;}
function rm_(fn){var m=String(fn||'').trim().match(/^(?:RM|fam)[_\-]([A-Za-z0-9\-]+?)(?:_\d{10,}|[_\-\s\.]|$)/i)||String(fn||'').trim().match(/^([0-9]{1,8})(?:[_\-\s\.]|$)/)||String(fn||'').trim().match(/^(RM[_\-]?[A-Za-z0-9]+)(?:[_\-\s\.]|$)/i);return m&&m[1]?m[1]:'';}
function fid_(r){var s=String(r||'').trim(),m=s.match(/\/d\/([a-zA-Z0-9_\-]{10,})/)||s.match(/[?&]id=([a-zA-Z0-9_\-]{10,})/);return m?m[1]:'';}
function bn_(r){return String(r||'').trim().split('/').pop().split('\\').pop().trim();}
function img_(f){var n=String(f.getName()||'');return /\.(jpg|jpeg|png|webp|gif|bmp|heic|heif)$/i.test(n)||String(f.getMimeType()||'').toLowerCase().indexOf('image/')===0;}
function deletePhotoFromDrive_(d){try{var id=String(d.fileId||'').trim();if(!id)return ok('NO_FILE_ID');DriveApp.getFileById(id).setTrashed(true);return j_({ok:true,deleted:true,fileId:id});}catch(e){return j_({ok:false,error:String(e)});}}
function linkPhotoTabWithDrive_(sub,doShare){
var t0=Date.now(),bgt=doShare?150000:24000,ss=SpreadsheetApp.getActiveSpreadsheet(),tgt=String(sub||'Members').trim();
var fs=[],bx={},bb={},bi={},sn={},sf={},rawF=[];
var dg={userEmail:'',sgvFolders:0,membersFolders:0,filesScanned:0,sheetNames:ss.getSheets().map(function(s){return s.getName();}),photoColSamples:[],missingSample:'',folderPaths:[],rootErr:'',elapsedMs:0,budgetHit:false};
try{dg.userEmail=Session.getActiveUser().getEmail()||Session.getEffectiveUser().getEmail()||'';}catch(e){}
var add=function(f){
if(!f||!img_(f))return null;
var id=f.getId();if(sn[id])return bi[id];sn[id]=true;
var fn=String(f.getName()||'').trim(),en={fileName:fn,fileId:id,directUrl:'https://lh3.googleusercontent.com/d/'+id+'=w800',used:false};
fs.push(en);rawF.push(f);bi[id]=en;bx[fn.toLowerCase()]=en;bb[fn.replace(/\.[^.]+$/,'').toLowerCase().trim()]=en;return en;};
var scan=function(fd,dp,lb){
if(!fd||sf[fd.getId()]||Date.now()-t0>bgt-6000){if(Date.now()-t0>bgt-6000)dg.budgetHit=true;return;}
sf[fd.getId()]=true;var b=fs.length,it;
try{it=fd.searchFiles('trashed = false');}catch(e){it=fd.getFiles();}
while(it.hasNext()){if(Date.now()-t0>bgt-6000){dg.budgetHit=true;break;}add(it.next());}
if(dg.folderPaths.length<10)dg.folderPaths.push((lb||fd.getName())+' ('+(fs.length-b)+')');
if(dp>0&&!dg.budgetHit)try{var si=fd.getFolders();while(si.hasNext()){if(Date.now()-t0>bgt-6000){dg.budgetHit=true;break;}var c=si.next();scan(c,dp-1,(lb||fd.getName())+'/'+c.getName());}}catch(e2){}};
try{var rf=DriveApp.getFolderById(ROOT_ID);dg.sgvFolders++;scan(rf,2,rf.getName());}catch(e){dg.rootErr=String(e);}
if(!fs.length){
try{var gi=DriveApp.searchFolders("title contains 'SGV' and trashed = false");while(gi.hasNext()){dg.sgvFolders++;var g=gi.next();scan(g,2,g.getName());}}catch(e){}
try{var mi=DriveApp.searchFolders("title contains '"+tgt.replace(/'/g,'')+"' and trashed = false");while(mi.hasNext()){dg.membersFolders++;var mf=mi.next();scan(mf,1,mf.getName());}}catch(e){}}
var lkp=function(h0){
var h=String(h0||'').trim();if(!h)return null;var id=fid_(h);
if(id){if(bi[id])return bi[id];if(Date.now()-t0<bgt-7000)try{var f0=DriveApp.getFileById(id);if(!f0.isTrashed())return add(f0);}catch(e){}}
var fn=bn_(h);if(!fn)return null;var fl=fn.toLowerCase(),fb=fl.replace(/\.[^.]+$/,'').trim();
if(bx[fl])return bx[fl];if(bb[fb])return bb[fb];
if(Date.now()-t0<bgt-7000)try{var ni=DriveApp.getFilesByName(fn);while(ni.hasNext()){var f1=ni.next();if(!f1.isTrashed()){var x=add(f1);if(x)return x;}}}catch(e){}
if(!dg.missingSample&&!/^https?:\/\//i.test(h))dg.missingSample=fn;return null;};
var items=[],byRm={},pk={};
var psh=function(rm,mrm,nm,e,op){
var k=e.fileId+'|'+(rm||'')+'|'+(mrm||'')+'|'+(nm||'');if(pk[k])return;pk[k]=true;e.used=true;
items.push({rmId:rm||rm_(e.fileName),memberRmId:mrm||'',memberName:nm||'',fileName:e.fileName,fileId:e.fileId,directUrl:e.directUrl,oldPath:op||''});
if(mrm)byRm[mrm.toLowerCase()]=e.directUrl;else if(rm&&!byRm[rm.toLowerCase()])byRm[rm.toLowerCase()]=e.directUrl;};
var proc=function(sh,isPh){
if(!sh||sh.getLastRow()<2)return;
var vs=sh.getDataRange().getValues(),hd=vs[0].map(function(h){return String(h).trim();}),lw=hd.map(function(h){return h.toLowerCase();});
var rC=fcol_(lw,['rm_id','rm id','id']),mC=fcol_(lw,['memberrm_id','memberrmid','member_rm_id']),nC=fcol_(lw,['member name','name','નામ']);
var pC=fcol_(lw,['photo','photopath','image','ફોટો','filename','file']),lC=isPh?fcol_(lw,['drive link','drivelink','directurl','url','link','લિંક']):pC;
if(pC===-1&&lC===-1)return;if(isPh&&lC===-1){lC=hd.length;sh.getRange(1,lC+1).setValue('DriveLink');}
var col=vs.slice(1).map(function(rw){return[lC>=0&&rw[lC]!==undefined?rw[lC]:''];});var chg=false;
for(var r=1,ms=0;r<vs.length;r++){
var rv=rC>=0?String(vs[r][rC]||'').trim():'',mv=mC>=0?String(vs[r][mC]||'').trim():'',nv=nC>=0?String(vs[r][nC]||'').trim():'';
var pv=pC>=0?String(vs[r][pC]||'').trim():'',lv=lC>=0?String(vs[r][lC]||'').trim():'';
if(pv&&dg.photoColSamples.length<3)dg.photoColSamples.push(sh.getName()+': '+pv.slice(0,70));
var m=null;
if(pv||lv){var f2=bn_(pv||lv).toLowerCase();m=bx[f2]||bb[f2.replace(/\.[^.]+$/,'').trim()]||bi[fid_(pv||lv)]||null;if(!m&&ms<10&&Date.now()-t0<bgt-7000){m=lkp(pv)||lkp(lv);if(!m)ms++;}}
if(!m&&rv&&isPh){var rl=rv.toLowerCase();for(var d=0;d<fs.length;d++)if(rm_(fs[d].fileName).toLowerCase()===rl){m=fs[d];break;}}
if(!m&&nv&&isPh){var nl=nv.toLowerCase();for(var d2=0;d2<fs.length;d2++)if(fs[d2].fileName.replace(/\.[^.]+$/,'').toLowerCase().replace(/[_\-]+/g,' ').trim()===nl){m=fs[d2];break;}}
if(m){if(lC>=0&&lv!==m.directUrl){col[r-1][0]=m.directUrl;chg=true;}psh(rv,mv,nv,m,pv);}}
if(chg&&lC>=0)sh.getRange(2,lC+1,col.length,1).setValues(col);};
fsh_(ss,['photo','photos']).forEach(function(s){proc(s,true);});
fsh_(ss,['familymembers','familymember','family']).forEach(function(s){proc(s,false);});
var regs=fsh_(ss,['members','member','regmember','regmembers']);regs.forEach(function(s){proc(s,false);});
fs.forEach(function(d){if(!d.used)psh(rm_(d.fileName),'','',d,'');});
dg.filesScanned=fs.length;
regs.forEach(function(sh){
if(!sh||sh.getLastRow()<2||!Object.keys(byRm).length)return;
var rv=sh.getDataRange().getValues(),rh=rv[0].map(function(h){return String(h).trim();}),rl=rh.map(function(h){return h.toLowerCase();});
var ic=fcol_(rl,['rm_id','rm id','id']),pc=fcol_(rl,['photo','photopath','image','ફોટો']);
if(pc===-1){pc=rh.length;sh.getRange(1,pc+1).setValue('Photo');}
if(ic>=0){var col=rv.slice(1).map(function(rw){return[rw[pc]!==undefined?rw[pc]:''];});var chg=false;
for(var i=1;i<rv.length;i++){var k=String(rv[i][ic]||'').trim().toLowerCase(),cp=String(rv[i][pc]||'').trim();if(k&&byRm[k]&&cp!==byRm[k]){col[i-1][0]=byRm[k];chg=true;}}
if(chg)sh.getRange(2,pc+1,col.length,1).setValues(col);}});
if(doShare)for(var si=0;si<rawF.length;si++){if(Date.now()-t0>bgt-5000){dg.budgetHit=true;break;}try{if(rawF[si].getSharingAccess()!==DriveApp.Access.ANYONE_WITH_LINK)rawF[si].setSharing(DriveApp.Access.ANYONE_WITH_LINK,DriveApp.Permission.VIEW);}catch(e){}}
dg.elapsedMs=Date.now()-t0;return{items:items,diag:dg};}
function linkPhotoTabToDriveMenu(){var r=linkPhotoTabWithDrive_('Members',true),lc=r.items.filter(function(i){return!!i.rmId||!!i.memberRmId||!!i.memberName;}).length;SpreadsheetApp.getUi().alert('Photo લિંક પૂર્ણ (v8)!\nકુલ: '+r.items.length+'\nઓટો-મેચ: '+lc+'\nસમય: '+r.diag.elapsedMs+'ms\nફોલ્ડર: '+r.diag.folderPaths.join(', '));}
function diagnoseDrivePhotosMenu(){var d=linkPhotoTabWithDrive_('Members',false).diag;SpreadsheetApp.getUi().alert('Script v8:\nEmail: '+d.userEmail+'\nSGV: '+d.sgvFolders+', Members: '+d.membersFolders+'\nFiles: '+d.filesScanned+' ('+d.elapsedMs+'ms)\nFolders: '+d.folderPaths.join(' | ')+(d.rootErr?'\nRootErr: '+d.rootErr:'')+'\nTabs: '+d.sheetNames.join(', ')+'\nSample: '+d.photoColSamples.join('\n')+'\nMissing: '+d.missingSample);}
function mergeFamilyIntoRegMembers(){
var ss=SpreadsheetApp.getActiveSpreadsheet(),fam=fsh_(ss,['familymembers','familymember'])[0],reg=fsh_(ss,['members','regmember'])[0];
if(!fam||!reg){SpreadsheetApp.getUi().alert('FamilyMembers/Members ટેબ મળી નથી.');return;}
var fv=fam.getDataRange().getValues();if(fv.length<2)return;
var fh=fv[0].map(function(h){return String(h).trim();}),rv=reg.getDataRange().getValues(),rh=rv[0].map(function(h){return String(h).trim();});
['RM_ID','Member Name','Photo','BirthDate','Gender','Mobile','Education','Occupation','Village','City','VanthaliAlumni','Satsangi'].forEach(function(n){if(rh.indexOf(n)===-1){rh.push(n);reg.getRange(1,rh.length).setValue(n);}});
var ic=rh.indexOf('RM_ID'),byRm={};for(var ri=1;ri<rv.length;ri++){var id=String(rv[ri][ic]||'').trim();if(id)byRm[id]=ri+1;}
var fg=function(r,c){var i=fh.indexOf(c);return i>=0?String(r[i]||'').trim():'';},n=0;
for(var i=1;i<fv.length;i++){var fr=fv[i],rm=fg(fr,'MemberRM_ID')||fg(fr,'RM_ID'),tr=(fg(fr,'Relation')==='પોતે'||fg(fr,'MemberRM_ID'))?byRm[rm]:null;if(tr&&fg(fr,'Name')){['Photo','BirthDate','Gender','Education','Occupation','VanthaliAlumni','Satsangi'].forEach(function(k){var v=fg(fr,k),c=rh.indexOf(k);if(v&&c>=0&&!String(reg.getRange(tr,c+1).getValue()||'').trim())reg.getRange(tr,c+1).setValue(v);});n++;}}
SpreadsheetApp.getUi().alert('મર્જ પૂર્ણ! '+n+' રેકોર્ડ અપડેટ થયા.');}
function uploadPhotoToDrive_(d){try{
if(!d.base64)return j_({ok:false,error:'ફોટો ડેટા મળ્યો નથી.'});
var root=gr_(),sub=fc_(root,String(d.subFolder||'Members').replace(/[\\/]/g,'_'));
var f=sub.createFile(Utilities.newBlob(Utilities.base64Decode(String(d.base64)),String(d.mimeType||'image/jpeg'),String(d.fileName||('photo_'+Date.now()+'.jpg')).replace(/[\\/]/g,'_')));
try{f.setSharing(DriveApp.Access.ANYONE_WITH_LINK,DriveApp.Permission.VIEW);}catch(e){}
var id=f.getId();return j_({ok:true,scriptVersion:8,fileId:id,viewUrl:f.getUrl(),directUrl:'https://lh3.googleusercontent.com/d/'+id+'=w800',folderUrl:sub.getUrl()});
}catch(e){return j_({ok:false,error:String(e&&e.message?e.message:e)});}}
function doGet(e){try{
var a=(e&&e.parameter&&e.parameter.action)?String(e.parameter.action).trim():'GET_SHEET';
if(a==='LINK_PHOTOS'){var r=linkPhotoTabWithDrive_((e.parameter&&e.parameter.subFolder)||'Members',false);return j_({ok:true,scriptVersion:8,items:r.items,diag:r.diag});}
var ss=SpreadsheetApp.getActiveSpreadsheet(),nm=(e&&e.parameter&&e.parameter.sheetName)?e.parameter.sheetName:'FamilyMembers',sh=ss.getSheetByName(nm);
if(!sh||sh.getLastRow()<2)return j_({ok:true,sheetName:nm,rows:[]});
var vs=sh.getDataRange().getValues(),hd=vs[0],rows=[];
for(var i=1;i<vs.length;i++){var o={};hd.forEach(function(h,x){o[String(h).trim()]=vs[i][x]!==undefined?String(vs[i][x]):'';});rows.push(o);}
return j_({ok:true,sheetName:nm,rows:rows});}catch(err){return j_({ok:false,error:String(err)});}}
function doPost(e){try{
var d=JSON.parse((e&&e.postData&&e.postData.contents)?e.postData.contents:'{}');
if(d.action==='UPLOAD_PHOTO')return uploadPhotoToDrive_(d);
if(d.action==='DELETE_PHOTO')return deletePhotoFromDrive_(d);
var ss=SpreadsheetApp.getActiveSpreadsheet();
if(d.action==='FULL_SYNC'&&d.sheets){Object.keys(d.sheets).forEach(function(n){replaceSheet(ss,n,d.sheets[n]);});return ok('FULL_SYNC');}
if(d.action==='REPLACE_SHEET'&&d.sheetName&&d.rows){replaceSheet(ss,d.sheetName,d.rows);return ok('REPLACE_SHEET');}
upsertRow(ss,d.sheetName||'Attendance',d.action||'UPSERT',d.record||{});return ok('ROW_SYNC');
}catch(err){return j_({ok:false,error:String(err&&err.message?err.message:err)});}}
function syncRegMembersToFamilyMembers(){
var ss=SpreadsheetApp.getActiveSpreadsheet(),src=ss.getSheetByName('Reg.Member')||ss.getSheetByName('Members');
if(!src){SpreadsheetApp.getUi().alert('Reg.Member/Members ટેબ મળી નથી.');return;}
var sv=src.getDataRange().getValues();if(sv.length<2)return;
var sh=sv[0].map(function(h){return String(h).trim().toLowerCase();});
var rc=fcol_(sh,['rm_id','rm id','id'],0),nc=fcol_(sh,['member name','name','નામ'],1),mc=fcol_(sh,['mobile','phone','મોબા'],2),cc=fcol_(sh,['city','gam','શહેર','ગામ'],3),pc=fcol_(sh,['photo','image','ફોટો'],4);
var fh=['id','RM_ID','HeadMember','Name','Photo','Relation','BirthDate','Age','Gender','Mobile','Education','Occupation','City','VanthaliAlumni','EducationOrWork','UpdatedAt'];
var dst=ss.getSheetByName('FamilyMembers')||ss.insertSheet('FamilyMembers');if(dst.getLastRow()===0)dst.appendRow(fh);
var dh=dst.getRange(1,1,1,dst.getLastColumn()).getValues()[0].map(function(h){return String(h).trim();});
fh.forEach(function(h){if(dh.indexOf(h)===-1){dh.push(h);dst.getRange(1,dh.length).setValue(h);}});
var dv=dst.getDataRange().getValues(),idI=dh.indexOf('id'),em={};for(var r=1;r<dv.length;r++){var rid=String(dv[r][idI]||'').trim();if(rid)em[rid]=r+1;}
var now=Utilities.formatDate(new Date(),Session.getScriptTimeZone(),'yyyy-MM-dd HH:mm:ss'),add=[],upd=0;
for(var i=1;i<sv.length;i++){
var rm=String(sv[i][rc]||'').trim(),nm=String(sv[i][nc]||'').trim();if(!rm||!nm)continue;
var sid='fam_self_'+rm.replace(/[^a-zA-Z0-9_-]/g,'_'),mb=mc>=0?String(sv[i][mc]||'').trim():'',ct=cc>=0?String(sv[i][cc]||'').trim():'',ph=pc>=0?String(sv[i][pc]||'').trim():'';
if(em[sid]){var rn=em[sid],cr=dv[rn-1];[['HeadMember',nm],['Name',nm],['Relation','પોતે'],['Mobile',mb],['City',ct],['Photo',ph]].forEach(function(p){var c=dh.indexOf(p[0]);if(c>=0&&p[1]&&!String(cr[c]||'').trim())dst.getRange(rn,c+1).setValue(p[1]);});upd++;}
else{var o={id:sid,RM_ID:rm,HeadMember:nm,Name:nm,Photo:ph,Relation:'પોતે',BirthDate:'',Age:0,Gender:'',Mobile:mb,Education:'',Occupation:'',City:ct,VanthaliAlumni:'',EducationOrWork:'',UpdatedAt:now};add.push(dh.map(function(h){return o[h]!==undefined?o[h]:'';}));}}
if(add.length)dst.getRange(dst.getLastRow()+1,1,add.length,dh.length).setValues(add);
SpreadsheetApp.getUi().alert('પૂર્ણ! નવા: '+add.length+', અપડેટ: '+upd);}
function upsertRow(ss,nm,ac,rec){
var sh=ss.getSheetByName(nm)||ss.insertSheet(nm),ks=Object.keys(rec);if(!ks.length)return;
if(sh.getLastRow()===0)sh.appendRow(ks);
var hd=sh.getRange(1,1,1,sh.getLastColumn()).getValues()[0];ks.forEach(function(k){if(hd.indexOf(k)===-1){hd.push(k);sh.getRange(1,hd.length).setValue(k);}});
var vs=sh.getDataRange().getValues(),ic=hd.indexOf('id'),ri=-1;
if(ic>=0&&rec.id)for(var i=1;i<vs.length;i++)if(String(vs[i][ic])===String(rec.id)){ri=i+1;break;}
if(ac==='DELETE'&&ri>0){sh.deleteRow(ri);return;}
var row=hd.map(function(h){return rec[h]!==undefined?rec[h]:'';});
if(ri>0)sh.getRange(ri,1,1,hd.length).setValues([row]);else sh.appendRow(row);}
function replaceSheet(ss,nm,rows){
var sh=ss.getSheetByName(nm)||ss.insertSheet(nm);sh.clearContents();if(!rows||!rows.length)return;
var hs={},hd=[];rows.forEach(function(r){Object.keys(r).forEach(function(k){if(!hs[k]){hs[k]=true;hd.push(k);}});});
var out=[hd];rows.forEach(function(r){out.push(hd.map(function(h){return r[h]!==undefined?r[h]:'';}));});
sh.getRange(1,1,out.length,hd.length).setValues(out);}"""
}
