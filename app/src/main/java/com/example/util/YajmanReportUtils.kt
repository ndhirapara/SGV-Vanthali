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
import com.example.data.model.YajmanRecord
import java.io.File
import java.io.FileOutputStream

data class YajmanSevaSummary(
    val sevaType: String,
    val count: Int,
    val pledgedTotal: Double,
    val paidTotal: Double
)

object YajmanReportUtils {

    fun buildYajmanSms(
        template: String?,
        fallbackTemplate: String,
        mandirName: String,
        yajman: YajmanRecord
    ): String {
        val safeTemplate = template?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTemplate
        val safeMandir = mandirName.trim().ifBlank { "SGV Mandir" }
        val balance = (yajman.pledgedAmount - yajman.paidAmount).coerceAtLeast(0.0)
        return safeTemplate
            .replace("{name}", yajman.memberName)
            .replace("{utsav}", yajman.utsavName)
            .replace("{seva}", yajman.sevaType)
            .replace("{pledged}", yajman.pledgedAmount.toInt().toString())
            .replace("{paid}", yajman.paidAmount.toInt().toString())
            .replace("{balance}", balance.toInt().toString())
            .replace("{mandir}", safeMandir)
    }

    fun groupBySevaType(records: List<YajmanRecord>): List<YajmanSevaSummary> {
        return records
            .groupBy { it.sevaType.trim().ifBlank { "અન્ય સેવા" } }
            .entries
            .map { (seva, list) ->
                YajmanSevaSummary(
                    sevaType = seva,
                    count = list.size,
                    pledgedTotal = list.sumOf { it.pledgedAmount },
                    paidTotal = list.sumOf { it.paidAmount }
                )
            }
            .sortedByDescending { it.pledgedTotal }
    }

    fun exportYajmanPdf(
        context: Context,
        mandirName: String,
        filterLabel: String,
        yajmans: List<YajmanRecord>
    ) {
        if (yajmans.isEmpty()) {
            Toast.makeText(context, "PDF બનાવવા માટે યજમાન રેકોર્ડ નથી.", Toast.LENGTH_SHORT).show()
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

            val safeMandir = mandirName.trim().ifBlank { "SGV Mandir" }
            canvas.drawText("$safeMandir - સભ્ય યજમાન રિપોર્ટ", margin, y, titlePaint)
            y += 18f
            canvas.drawText("ફિલ્ટર: $filterLabel  |  બનાવેલ તારીખ: ${IntentUtils.todayDate()}", margin, y, subPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f

            val totalCount = yajmans.size
            val totalPledged = yajmans.sumOf { it.pledgedAmount }
            val totalPaid = yajmans.sumOf { it.paidAmount }
            val totalPending = (totalPledged - totalPaid).coerceAtLeast(0.0)

            // 1. Summary KPIs
            canvas.drawText("૧. યજમાન સારાંશ", margin, y, sectionPaint)
            y += 16f
            drawWrapped(
                "કુલ યજમાન: $totalCount   |   લખાયેલ: ₹${totalPledged.toInt()}   |   જમા: ₹${totalPaid.toInt()}   |   બાકી: ₹${totalPending.toInt()}",
                bodyBoldPaint,
                15f
            )
            y += 10f

            // 2. Seva Type Breakdown
            val sevaGroups = groupBySevaType(yajmans)
            newPageIfNeeded(30f)
            canvas.drawText("૨. સેવા પ્રકાર મુજબ સારાંશ", margin, y, sectionPaint)
            y += 16f
            sevaGroups.forEach { sg ->
                val bal = (sg.pledgedTotal - sg.paidTotal).coerceAtLeast(0.0)
                drawWrapped(
                    "• ${sg.sevaType} (${sg.count} યજમાન) — લખાયેલ: ₹${sg.pledgedTotal.toInt()} | જમા: ₹${sg.paidTotal.toInt()} | બાકી: ₹${bal.toInt()}",
                    bodyPaint,
                    14f,
                    indent = 6f
                )
            }
            y += 10f

            // 3. Detailed Member Yajman List
            newPageIfNeeded(30f)
            canvas.drawText("૩. વિગતવાર સભ્ય યજમાન યાદી", margin, y, sectionPaint)
            y += 16f
            yajmans.forEachIndexed { idx, rec ->
                val bal = (rec.pledgedAmount - rec.paidAmount).coerceAtLeast(0.0)
                val statusGu = when (rec.paymentStatus) {
                    "PAID" -> "ચૂકવાયેલ"
                    "PARTIAL" -> "આંશિક"
                    else -> "બાકી"
                }
                val cityStr = rec.city?.takeIf { it.isNotBlank() } ?: "-"
                val line = "${idx + 1}. ${rec.memberName} (RM:${rec.rmId}) | મો: ${rec.mobile} | $cityStr"
                val line2 = "ઉત્સવ: ${rec.utsavName} | સેવા: ${rec.sevaType} | લખાયેલ: ₹${rec.pledgedAmount.toInt()} | જમા: ₹${rec.paidAmount.toInt()} | બાકી: ₹${bal.toInt()} | $statusGu (${rec.paymentMode})"
                newPageIfNeeded(32f)
                drawWrapped(line, bodyBoldPaint, 13.5f)
                drawWrapped(line2, bodyPaint, 13f, indent = 12f)
                if (!rec.notes.isNullOrBlank()) {
                    drawWrapped("નોંધ: ${rec.notes}", subPaint, 12f, indent = 12f)
                }
                y += 4f
            }

            pdf.finishPage(page)

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "sgv_yajman_report_${IntentUtils.todayDate()}.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$safeMandir - યજમાન રિપોર્ટ (${IntentUtils.todayDate()})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "PDF યજમાન રિપોર્ટ ડાઉનલોડ / શેર કરો"))
        } catch (e: Exception) {
            Toast.makeText(context, "PDF બનાવવામાં ભૂલ આવી: ${e.message?.take(60).orEmpty()}", Toast.LENGTH_SHORT).show()
        }
    }
}
