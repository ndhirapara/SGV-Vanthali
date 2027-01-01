package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.DEFAULT_ATTENDANCE_SMS_TEMPLATE
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class HourlyAttendanceSlot(
    val hour24: Int,
    val label: String,
    val records: List<AttendanceRecord>
)

data class VillageAttendanceGroup(
    val city: String,
    val records: List<AttendanceRecord>,
    val dressCodeCount: Int
)

object AttendanceReportUtils {

    fun buildAttendanceSms(
        template: String?,
        mandirName: String,
        rec: AttendanceRecord
    ): String {
        val safeTemplate = template?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_ATTENDANCE_SMS_TEMPLATE
        val safeMandir = mandirName.trim().ifBlank { "SGV Mandir" }
        val dress = if (rec.dressCodeWorn) "હા" else "ના"
        return safeTemplate
            .replace("{name}", rec.memberName)
            .replace("{mandir}", safeMandir)
            .replace("{event}", rec.eventName)
            .replace("{date}", rec.date)
            .replace("{time}", rec.presentTime)
            .replace("{dress}", dress)
    }

    /**
     * Parses time strings like "09:15 AM", "9:05 pm", "18:30", etc. into 0..23 hour index.
     */
    fun parseHour24(timeStr: String): Int {
        val trimmed = timeStr.trim().uppercase(Locale.US)
        if (trimmed.isEmpty()) return -1
        val formats = listOf("hh:mm a", "h:mm a", "HH:mm", "H:mm", "hh:mm:ss a", "HH:mm:ss")
        for (pattern in formats) {
            val parsed = runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.isLenient = true
                sdf.parse(trimmed)
            }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply { time = parsed }
                return cal.get(Calendar.HOUR_OF_DAY)
            }
        }
        return -1
    }

    private fun formatHourLabel(hour24: Int): String {
        if (hour24 !in 0..23) return "અન્ય સમય"
        val start = formatSingleHour(hour24)
        val end = formatSingleHour((hour24 + 1) % 24)
        return "$start - $end"
    }

    private fun formatSingleHour(hour24: Int): String {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:00 %s", h12, amPm)
    }

    fun groupByHour(records: List<AttendanceRecord>): List<HourlyAttendanceSlot> {
        return records
            .groupBy { parseHour24(it.presentTime) }
            .entries
            .sortedBy { if (it.key < 0) 99 else it.key }
            .map { (hour, list) ->
                HourlyAttendanceSlot(
                    hour24 = hour,
                    label = formatHourLabel(hour),
                    records = list.sortedBy { it.presentTime }
                )
            }
    }

    fun groupByVillage(records: List<AttendanceRecord>): List<VillageAttendanceGroup> {
        return records
            .groupBy { it.city?.trim()?.takeIf { c -> c.isNotEmpty() } ?: "ગામ/શહેર દર્શાવેલ નથી" }
            .entries
            .sortedByDescending { it.value.size }
            .map { (city, list) ->
                VillageAttendanceGroup(
                    city = city,
                    records = list.sortedBy { it.memberName.lowercase() },
                    dressCodeCount = list.count { it.dressCodeWorn }
                )
            }
    }

    /**
     * Counts total sabha/event attendances per registered member (RM ID).
     */
    fun computeMemberSabhaCounts(allRecords: List<AttendanceRecord>): Map<String, Int> {
        return allRecords.groupingBy { it.rmId.trim() }.eachCount()
    }

    fun exportAttendancePdf(
        context: Context,
        mandirName: String,
        filterLabel: String,
        filteredRecords: List<AttendanceRecord>,
        allRecords: List<AttendanceRecord>
    ) {
        if (filteredRecords.isEmpty()) {
            Toast.makeText(context, "PDF બનાવવા માટે હાજરી રેકોર્ડ નથી.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val gujaratiTypeface: Typeface =
                ResourcesCompat.getFont(context, R.font.noto_sans_gujarati) ?: Typeface.SANS_SERIF

            val pageWidth = 595 // A4 width in pt
            val pageHeight = 842 // A4 height in pt
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val pdf = PdfDocument()
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 12f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(gujaratiTypeface, Typeface.BOLD)
                textSize = 16f
                color = Color.rgb(146, 38, 35)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = gujaratiTypeface
                textSize = 10f
                color = Color.DKGRAY
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(gujaratiTypeface, Typeface.BOLD)
                textSize = 12f
                color = Color.rgb(146, 38, 35)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = gujaratiTypeface
                textSize = 9.5f
                color = Color.rgb(35, 25, 23)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(gujaratiTypeface, Typeface.BOLD)
                textSize = 9.5f
                color = Color.rgb(35, 25, 23)
            }
            val linePaint = Paint().apply {
                color = Color.rgb(215, 200, 185)
                strokeWidth = 1f
            }

            fun newPageIfNeeded(neededHeight: Float) {
                if (y + neededHeight > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 14f
                }
            }

            fun drawWrapped(text: String, paint: Paint, lineHeight: Float = 14f, indent: Float = 0f) {
                val maxW = (contentWidth - indent).coerceAtLeast(100f)
                var start = 0
                while (start < text.length) {
                    val count = paint.breakText(text, start, text.length, true, maxW, null)
                    val end = (start + count).coerceAtLeast(start + 1)
                    val slice = text.substring(start, end)
                    newPageIfNeeded(lineHeight)
                    canvas.drawText(slice, margin + indent, y, paint)
                    y += lineHeight
                    start = end
                }
            }

            // Header
            canvas.drawText("${mandirName.ifBlank { "SGV Mandir" }} - સભ્ય હાજરી રિપોર્ટ", margin, y, titlePaint)
            y += 18f
            canvas.drawText("ફિલ્ટર: $filterLabel  |  બનાવેલ તારીખ: ${IntentUtils.todayDate()}", margin, y, subPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f

            val totalCount = filteredRecords.size
            val dressCount = filteredRecords.count { it.dressCodeWorn }
            val noDressCount = totalCount - dressCount
            val smsCount = filteredRecords.count { it.smsNotified }
            val sabhaCounts = computeMemberSabhaCounts(allRecords)

            // KPI Summary
            canvas.drawText("૧. હાજરી સારાંશ", margin, y, sectionPaint)
            y += 16f
            drawWrapped(
                "કુલ હાજર સભ્યો: $totalCount   |   ડ્રેસ કોડ હાજર: $dressCount   |   ડ્રેસ કોડ વગર: $noDressCount   |   SMS મોકલેલ: $smsCount",
                bodyBoldPaint,
                15f
            )
            y += 10f

            // Hourly breakdown
            val hourly = groupByHour(filteredRecords)
            newPageIfNeeded(30f)
            canvas.drawText("૨. ૧-૧ કલાકના સમય ગાળા મુજબ હાજરી", margin, y, sectionPaint)
            y += 16f
            hourly.forEach { slot ->
                newPageIfNeeded(28f)
                drawWrapped("${slot.label}  —  ${slot.records.size} સભ્યો", bodyBoldPaint, 14f)
                val names = slot.records.joinToString(", ") { "${it.memberName} (${it.presentTime})" }
                drawWrapped(names, bodyPaint, 13f, indent = 12f)
                y += 4f
            }
            y += 8f

            // Village-wise breakdown
            val villages = groupByVillage(filteredRecords)
            newPageIfNeeded(30f)
            canvas.drawText("૩. ગામ / શહેર વાઇઝ હાજરી યાદી", margin, y, sectionPaint)
            y += 16f
            villages.forEach { vg ->
                newPageIfNeeded(28f)
                drawWrapped("${vg.city}  —  હાજર: ${vg.records.size} (ડ્રેસ કોડ: ${vg.dressCodeCount})", bodyBoldPaint, 14f)
                val names = vg.records.joinToString(", ") { it.memberName }
                drawWrapped(names, bodyPaint, 13f, indent = 12f)
                y += 4f
            }
            y += 8f

            // Full Attendance List with Member Sabha Count
            newPageIfNeeded(30f)
            canvas.drawText("૪. વિગતવાર સભ્ય હાજરી યાદી (કુલ સભા સંખ્યા સાથે)", margin, y, sectionPaint)
            y += 16f
            filteredRecords.forEachIndexed { idx, rec ->
                newPageIfNeeded(18f)
                val totalSabha = sabhaCounts[rec.rmId.trim()] ?: 1
                val dress = if (rec.dressCodeWorn) "હા" else "ના"
                val cityStr = rec.city?.takeIf { it.isNotBlank() } ?: "-"
                val line = "${idx + 1}. ${rec.memberName} (RM:${rec.rmId}) | $cityStr | ${rec.date} ${rec.presentTime} | ડ્રેસ:$dress | કુલ સભા:$totalSabha"
                drawWrapped(line, bodyPaint, 14f)
            }

            pdf.finishPage(page)

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "sgv_attendance_report_${IntentUtils.todayDate()}.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$mandirName - હાજરી રિપોર્ટ (${IntentUtils.todayDate()})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "PDF હાજરી રિપોર્ટ ડાઉનલોડ / શેર કરો"))
        } catch (e: Exception) {
            Toast.makeText(context, "PDF બનાવવામાં ભૂલ આવી: ${e.message?.take(60).orEmpty()}", Toast.LENGTH_SHORT).show()
        }
    }
}
