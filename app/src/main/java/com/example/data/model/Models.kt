package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "EDITOR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String = "",
    val birthDate: String? = null,
    val gender: String? = null,
    val addressLine: String? = null,
    val village: String? = null,
    val taluka: String? = null,
    val district: String? = null,
    val state: String? = null,
    val country: String? = null,
    val area: String? = null,
    val pincode: String? = null,
    val education: String? = null,
    val occupation: String? = null,
    val nativeVillage: String? = null,
    val vanthaliAlumni: String? = null,
    val satsangi: String? = null,
    val email: String? = null,
    val photoPath: String? = null,
    val notes: String? = null,
    val deletedFlag: Boolean? = null,
    val source: String = "APP",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyMemberRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberRmId: String? = null,
    val headMemberName: String = "",
    val name: String = "",
    val photoPath: String? = null,
    val relation: String = "",
    val birthDate: String? = null,
    val mobile: String = "",
    val age: Int = 0,
    val gender: String? = null,
    val education: String? = null,
    val occupation: String? = null,
    val educationOrWork: String? = null,
    val city: String? = null,
    val vanthaliAlumni: String? = null,
    val satsangi: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NiymoConsentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String? = null,
    val niymoVersion: String = "v1",
    val accepted: Boolean = true,
    val confirmationCode: String = "",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NiymoCatalogItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "ભજન",
    val description: String? = null,
    val defaultTarget: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberNiymoRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String? = null,
    val catalogId: String? = null,
    val ruleTitle: String = "",
    val category: String = "ભજન",
    val targetNote: String? = null,
    val startDate: String = "",
    val completed: Boolean = false,
    val completedDate: String? = null,
    val lastReminderSentAt: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SevakRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String? = null,
    val utsavName: String = "",
    val department: String = "",
    val shift: String = "",
    val roleNote: String? = null,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SevakAttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sevakId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String? = null,
    val utsavName: String = "",
    val department: String? = null,
    val date: String = "",
    val presentTime: String = "",
    val status: String = "PRESENT",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class YajmanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String? = null,
    val utsavName: String = "",
    val sevaType: String = "",
    val pledgedAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = "PENDING",
    val paymentMode: String = "UPI",
    val receiptNumber: String = "",
    val transactionRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class YajmanSevaType(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val defaultAmount: Double = 0.0,
    val active: Boolean = true,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class YajmanUtsavItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val isDefault: Boolean = false,
    val active: Boolean = true,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rmId: String = "",
    val memberName: String = "",
    val mobile: String = "",
    val city: String? = null,
    val eventName: String = "",
    val date: String = "",
    val presentTime: String = "",
    val dressCodeWorn: Boolean = false,
    val smsNotified: Boolean = false,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceEventItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val isDefault: Boolean = false,
    val active: Boolean = true,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MandirSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mandirName: String = "SGV Mandir",
    val activeUtsavName: String = "નૂતન મંદિર ઉત્સવ 2026",
    val googleSheetUrl: String? = null,
    val googleSheetWebhookUrl: String? = null,
    val autoSheetSyncEnabled: Boolean? = null,
    val lastSheetSyncAt: String? = null,
    val lastSheetSyncCount: Int? = null,
    val lastSheetPushAt: String? = null,
    val lastSheetPushStatus: String? = null,
    val upiId: String = "sgvmandir@upi",
    val upiPayeeName: String = "SGV Mandir Trust",
    val niymoRulesText: String = DEFAULT_NIYMO_RULES,
    val niymoSmsTemplate: String? = DEFAULT_NIYMO_SMS_TEMPLATE,
    val niymoReminderFrequency: String? = "દર અઠવાડિયે",
    val attendanceSmsTemplate: String? = DEFAULT_ATTENDANCE_SMS_TEMPLATE,
    val yajmanUtsavName: String? = null,
    val yajmanAcceptSmsTemplate: String? = DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE,
    val yajmanReminderSmsTemplate: String? = DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE,
    val latestVersionCode: Int? = null,
    val latestVersionName: String? = null,
    val updateApkUrl: String? = null,
    val updateNotes: String? = null,
    val forceUpdate: Boolean? = null,
    val editorPin: String? = "1234",
    val editorModeActive: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EditorEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val editorName: String = "",
    val editorEmail: String = "",
    val role: String = "EDITOR",
    val accessEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DisplayMember(
    val rmId: String,
    val memberName: String,
    val mobile: String,
    val city: String,
    val birthDate: String = "",
    val gender: String = "",
    val addressLine: String = "",
    val village: String = "",
    val taluka: String = "",
    val district: String = "",
    val state: String = "",
    val country: String = "",
    val area: String = "",
    val pincode: String = "",
    val education: String = "",
    val occupation: String = "",
    val nativeVillage: String = "",
    val vanthaliAlumni: String = "",
    val satsangi: String = "",
    val email: String = "",
    val photoPath: String = "",
    val notes: String = "",
    val source: String = "CSV",
    val hasFirestoreOverride: Boolean = false
)

data class ResolvedFamilyMember(
    val record: FamilyMemberRecord,
    val linkedMember: DisplayMember?,
    val displayName: String,
    val displayHeadName: String,
    val displayPhotoPath: String,
    val displayMobile: String,
    val displayBirthDate: String,
    val displayGender: String,
    val displayAge: Int,
    val displayEducation: String,
    val displayOccupation: String,
    val displayVillageOrCity: String,
    val displayTaluka: String,
    val displayDistrict: String,
    val displayState: String,
    val displayCountry: String,
    val displayNativeVillage: String,
    val displayVanthaliAlumni: String,
    val displaySatsangi: String,
    val isLinkedToRegMember: Boolean
)

val FAMILY_RELATION_OPTIONS = listOf(
    "પોતે",
    "પત્ની",
    "પતિ",
    "પુત્ર",
    "પુત્રી",
    "પિતા",
    "માતા",
    "ભાઈ",
    "બહેન",
    "દાદા",
    "દાદી",
    "પુત્રવધૂ",
    "પૌત્ર",
    "પૌત્રી",
    "અન્ય"
)

val GENDER_OPTIONS = listOf("પુરૂષ", "સ્ત્રી")
val YES_NO_OPTIONS = listOf("હા", "ના")

fun normalizeGenderValue(raw: String?): String {
    return when (raw?.trim()) {
        "પુરુષ", "પુરૂષ", "Male", "male", "M" -> "પુરૂષ"
        "સ્ત્રી", "Female", "female", "F" -> "સ્ત્રી"
        else -> ""
    }
}

fun normalizeYesNoValue(raw: String?): String {
    return when (raw?.trim()?.lowercase()) {
        "હા", "yes", "true", "1", "y" -> "હા"
        "ના", "no", "false", "0", "n" -> "ના"
        else -> ""
    }
}

enum class AppDestination(val route: String, val labelGu: String) {
    HOME("home", "હોમ"),
    MEMBERS("members", "સભ્યો"),
    FAMILY("family", "પરિવાર"),
    NIYMO("niymo", "નિયમો"),
    SEVAK("sevak", "સ્વયંસેવક"),
    YAJMAN("yajman", "યજમાન"),
    ATTENDANCE("attendance", "હાજરી"),
    ADMIN("admin", "એડમિન")
}

const val BOOTSTRAPPED_ADMIN_EMAIL = "deventerprisejnd@gmail.com"

const val DEFAULT_NIYMO_RULES = """૧. મંદિર પરિસરમાં સંપૂર્ણ શાંતિ, સ્વચ્છતા અને પવિત્રતા જાળવવી.
૨. ઉત્સવ તથા સભા દરમિયાન નિયત કરેલ પારંપરિક વસ્ત્રપરિધાન (ડ્રેસ કોડ) પહેરવો.
૩. રજીસ્ટર સભ્યનું ઓળખકાર્ડ (RM ID / QR કોડ) સાથે રાખવું ફરજિયાત છે.
૪. મંદિરમાં મોબાઇલ ફોન સાયલન્ટ મોડ પર રાખવો અને ફોટોગ્રાફીની મર્યાદા પાળવી.
૫. સ્વયંસેવકો તથા વ્યવસ્થાપકોની સૂચનાઓનું આદરપૂર્વક પાલન કરવું.
૬. પ્રસાદ, સભા તથા ઉત્સવના સમયસર કાર્યક્રમમાં હાજર રહેવું."""

const val DEFAULT_NIYMO_SMS_TEMPLATE = """જય શ્રી સ્વામિનારાયણ {name},
નૂતન મંદિર નિમિતે આપે લીધેલા વિશેષ ભજન-ભક્તિ નિયમોની યાદ:
{rules}
નિયમો પૂર્ણ કરીને ભગવાનનો રાજીપો પ્રાપ્ત કરજો.
- {mandir}"""

const val DEFAULT_ATTENDANCE_SMS_TEMPLATE = """જય શ્રી સ્વામિનારાયણ {name}!
{mandir} ના '{event}' કાર્યક્રમમાં આપની હાજરી ({date}, {time}) નોંધાઈ છે.
ડ્રેસ કોડ: {dress}.
આપનો હાર્દિક આભાર!"""

const val DEFAULT_YAJMAN_ACCEPT_SMS_TEMPLATE = """જય શ્રી સ્વામિનારાયણ {name},
{mandir} - '{utsav}' નિમિતે આપે '{seva}' યજમાન સેવા સ્વીકારી તે બદલ હાર્દિક આભાર.
લખાયેલ રકમ: ₹{pledged} | જમા: ₹{paid} | બાકી: ₹{balance}.
ભગવાન શ્રી સ્વામિનારાયણ આપનો રાજીપો કરે!"""

const val DEFAULT_YAJMAN_REMINDER_SMS_TEMPLATE = """જય શ્રી સ્વામિનારાયણ {name},
{mandir} - '{utsav}' ની આપની '{seva}' યજમાન સેવાની બાકી રકમ ₹{balance} (કુલ ₹{pledged}, જમા ₹{paid}) જમા કરાવવા નમ્ર વિનંતી છે.
આભાર!"""

val NIYMO_CATEGORY_OPTIONS = listOf("ભજન", "ભક્તિ", "પાઠ", "તપ/વ્રત", "સેવા", "અન્ય")

val NIYMO_REMINDER_FREQUENCIES = listOf(
    "દર અઠવાડિયે",
    "દર ૧૫ દિવસે",
    "દર મહિને",
    "પૂનમ / એકાદશીએ",
    "જરૂરિયાત મુજબ"
)

val DEFAULT_NIYMO_CATALOG_STARTERS = listOf(
    NiymoCatalogItem(title = "સ્વામિનારાયણ મહામંત્ર માળા", category = "ભજન", description = "નૂતન મંદિર નિમિતે દૈનિક ધૂન-માળા", defaultTarget = "દરરોજ ૫ માળા"),
    NiymoCatalogItem(title = "મંત્ર લેખન", category = "ભજન", description = "શાંત ચિત્તે સ્વામિનારાયણ મંત્ર લેખન", defaultTarget = "દરરોજ ૧ પેજ"),
    NiymoCatalogItem(title = "શિક્ષાપત્રી વાંચન", category = "પાઠ", description = "નિત્ય નિયમ પ્રમાણે શિક્ષાપત્રી પાઠ", defaultTarget = "દરરોજ ૫ શ્લોક"),
    NiymoCatalogItem(title = "વચનામૃત વાંચન", category = "પાઠ", description = "દરરોજ એક વચનામૃતનું વાંચન-મનન", defaultTarget = "દરરોજ ૧ વચનામૃત"),
    NiymoCatalogItem(title = "જનમંગલ સ્તોત્ર / નામાવલી", category = "ભક્તિ", description = "સવાર-સાંજ નિત્ય પાઠ", defaultTarget = "દરરોજ ૧ પાઠ"),
    NiymoCatalogItem(title = "મંદિર આરતી અને દર્શન", category = "ભક્તિ", description = "નિત્ય દર્શન અને આરતીનો લાભ", defaultTarget = "અઠવાડિયામાં ૩ વાર")
)

fun sanitizeFirestoreDocId(raw: String, fallbackPrefix: String = "doc"): String {
    val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
    return if (cleaned.isEmpty()) "${fallbackPrefix}_${System.currentTimeMillis()}" else cleaned.take(120)
}

fun normalizeMobile(raw: String): String = raw.filter { it.isDigit() }
