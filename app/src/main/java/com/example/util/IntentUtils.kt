package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.SevakAttendanceRecord
import com.example.data.model.YajmanRecord
import com.example.data.model.normalizeMobile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object IntentUtils {

    fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentTime(): String = SimpleDateFormat("hh:mm a", Locale.US).format(Date())

    fun openDialer(context: Context, mobile: String) {
        val digits = normalizeMobile(mobile)
        if (digits.isEmpty()) {
            Toast.makeText(context, "મોબાઇલ નંબર ઉપલબ્ધ નથી.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
        launchSafe(context, intent, "ડાયલર ખોલી શકાયો નથી.")
    }

    fun openSmsNotification(context: Context, mobile: String, message: String) {
        val digits = normalizeMobile(mobile)
        if (digits.isEmpty()) {
            Toast.makeText(context, "SMS મોકલવા માન્ય મોબાઇલ નંબર નથી.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            putExtra("sms_body", message)
        }
        launchSafe(context, intent, "SMS એપ ઉપલબ્ધ નથી.")
    }

    fun openUpiPayment(context: Context, upiUri: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
        launchSafe(context, intent, "કોઈ UPI એપ મળી નથી. QR કોડ સ્કેન કરો.")
    }

    fun openUrl(context: Context, url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            Toast.makeText(context, "URL ખાલી છે.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
        launchSafe(context, intent, "લિંક ખોલી શકાઈ નથી.")
    }

    fun openApkUpdateUrl(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase(Locale.US).orEmpty()
        if (trimmed.isBlank() || scheme != "https" || parsed?.host.isNullOrBlank()) {
            Toast.makeText(context, "માન્ય https:// APK ડાઉનલોડ લિંક દાખલ કરો.", Toast.LENGTH_LONG).show()
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafe(context, intent, "APK ડાઉનલોડ લિંક ખોલી શકાઈ નથી.")
        return true
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "કોપી થઈ ગયું!", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launchSafe(context, Intent.createChooser(intent, title), "શેર કરી શકાયું નથી.")
    }

    fun shareMemberQrPass(
        context: Context,
        mandirName: String,
        memberName: String,
        mobile: String,
        village: String,
        qrBitmap: Bitmap
    ) {
        try {
            val width = 760
            val height = 980
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.WHITE)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E0D4C4")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            canvas.drawRoundRect(16f, 16f, width - 16f, height - 16f, 32f, 32f, borderPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8B251E")
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(mandirName.ifBlank { "SGV Mandir" }, width / 2f, 96f, titlePaint)

            val qrSize = 540
            val qrLeft = (width - qrSize) / 2
            val qrTop = 140
            canvas.drawBitmap(
                qrBitmap,
                null,
                Rect(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )

            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F1A17")
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(memberName.take(36), width / 2f, 756f, namePaint)

            val mobilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8B251E")
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            if (mobile.isNotBlank()) {
                canvas.drawText("📞 $mobile", width / 2f, 826f, mobilePaint)
            }

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5D4D46")
                textSize = 28f
                textAlign = Paint.Align.CENTER
            }
            if (village.isNotBlank()) {
                canvas.drawText(village, width / 2f, 886f, subPaint)
            }

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = memberName.replace(Regex("[^a-zA-Z0-9]+"), "_").take(24).ifBlank { "member" }
            val file = File(dir, "sgv_qr_${safeName}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { fos ->
                out.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            out.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val caption = buildString {
                append(mandirName.ifBlank { "SGV Mandir" })
                append("\nનામ: $memberName")
                if (mobile.isNotBlank()) append("\nમોબાઇલ: $mobile")
                if (village.isNotBlank()) append("\nગામ: $village")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launchSafe(context, Intent.createChooser(intent, "QR કોડ શેર કરો"), "QR કોડ શેર કરી શકાયો નથી.")
        } catch (_: Exception) {
            Toast.makeText(context, "QR કોડ શેર કરવામાં ભૂલ આવી.", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportAttendanceCsv(
        context: Context,
        records: List<AttendanceRecord>,
        sabhaCounts: Map<String, Int> = emptyMap()
    ) {
        if (records.isEmpty()) {
            Toast.makeText(context, "એક્સપોર્ટ કરવા માટે હાજરી રેકોર્ડ નથી.", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder()
        sb.appendLine("\uFEFFRM_ID,સભ્યનું નામ,મોબાઇલ,ગામ/શહેર,ઉત્સવ/સભા,તારીખ,સમય,ડ્રેસ કોડ,SMS,કુલ સભા હાજરી,નોંધ")
        records.forEach { r ->
            val totalSabha = sabhaCounts[r.rmId.trim()] ?: 1
            sb.appendLine(
                listOf(
                    r.rmId,
                    r.memberName,
                    r.mobile,
                    r.city.orEmpty(),
                    r.eventName,
                    r.date,
                    r.presentTime,
                    if (r.dressCodeWorn) "હા" else "ના",
                    if (r.smsNotified) "મોકલેલ" else "બાકી",
                    totalSabha.toString(),
                    r.notes.orEmpty()
                ).joinToString(",") { csvEscape(it) }
            )
        }
        shareCsvFile(context, "sgv_attendance_${todayDate()}.csv", sb.toString(), "હાજરી રિપોર્ટ શેર/ડાઉનલોડ કરો")
    }

    fun exportSevakAttendanceCsv(context: Context, records: List<SevakAttendanceRecord>) {
        if (records.isEmpty()) {
            Toast.makeText(context, "એક્સપોર્ટ કરવા માટે સ્વયંસેવક હાજરી નથી.", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder()
        sb.appendLine("\uFEFFRM_ID,નામ,મોબાઇલ,ઉત્સવ,વિભાગ,તારીખ,સમય,સ્થિતિ,નોંધ")
        records.forEach { r ->
            sb.appendLine(
                listOf(
                    r.rmId,
                    r.memberName,
                    r.mobile.orEmpty(),
                    r.utsavName,
                    r.department.orEmpty(),
                    r.date,
                    r.presentTime,
                    r.status,
                    r.notes.orEmpty()
                ).joinToString(",") { csvEscape(it) }
            )
        }
        shareCsvFile(context, "sgv_sevak_attendance_${todayDate()}.csv", sb.toString(), "સ્વયંસેવક હાજરી રિપોર્ટ")
    }

    fun printYajmanReceipt(context: Context, mandirName: String, yajman: YajmanRecord) {
        val esc = { s: String -> s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") }
        val statusGu = when (yajman.paymentStatus) {
            "PAID" -> "ચૂકવાયેલ (PAID)"
            "PARTIAL" -> "આંશિક (PARTIAL)"
            else -> "બાકી (PENDING)"
        }
        val balance = (yajman.pledgedAmount - yajman.paidAmount).coerceAtLeast(0.0)
        val html = """
            <html><head><meta charset="utf-8"/>
            <style>
              body{font-family:sans-serif;padding:24px;color:#231917;}
              .card{border:2px solid #9E2A2B;border-radius:12px;padding:20px;}
              h1{color:#9E2A2B;margin:0 0 4px 0;text-align:center;}
              .sub{text-align:center;color:#5D4D46;margin-bottom:16px;}
              table{width:100%;border-collapse:collapse;margin-top:12px;}
              td{padding:8px;border-bottom:1px solid #E8DDD0;font-size:14px;}
              td.lbl{font-weight:bold;color:#5D4D46;width:42%;}
              .total{font-size:16px;font-weight:bold;color:#1E7E4A;}
            </style></head><body>
            <div class="card">
              <h1>${esc(mandirName)}</h1>
              <div class="sub">ઉત્સવ યજમાન સેવા રસીદ • ${esc(yajman.utsavName)}</div>
              <table>
                <tr><td class="lbl">રસીદ નંબર</td><td>${esc(yajman.receiptNumber)}</td></tr>
                <tr><td class="lbl">RM ID</td><td>${esc(yajman.rmId)}</td></tr>
                <tr><td class="lbl">યજમાનનું નામ</td><td>${esc(yajman.memberName)}</td></tr>
                <tr><td class="lbl">મોબાઇલ</td><td>${esc(yajman.mobile)}</td></tr>
                <tr><td class="lbl">શહેર</td><td>${esc(yajman.city.orEmpty())}</td></tr>
                <tr><td class="lbl">સેવાનો પ્રકાર</td><td>${esc(yajman.sevaType)}</td></tr>
                <tr><td class="lbl">લખાયેલ રકમ</td><td>₹${String.format(Locale.US, "%.0f", yajman.pledgedAmount)}</td></tr>
                <tr><td class="lbl">જમા રકમ</td><td class="total">₹${String.format(Locale.US, "%.0f", yajman.paidAmount)}</td></tr>
                <tr><td class="lbl">બાકી રકમ</td><td>₹${String.format(Locale.US, "%.0f", balance)}</td></tr>
                <tr><td class="lbl">પેમેન્ટ મોડ / સ્થિતિ</td><td>${esc(yajman.paymentMode)} • $statusGu</td></tr>
                <tr><td class="lbl">ટ્રાન્ઝેક્શન રેફરન્સ</td><td>${esc(yajman.transactionRef.orEmpty().ifBlank { "-" })}</td></tr>
              </table>
              <p style="text-align:center;margin-top:20px;font-size:12px;color:#5D4D46;">જય શ્રી સ્વામિનારાયણ • આપના સહયોગ બદલ હાર્દિક આભાર.</p>
            </div></body></html>
        """.trimIndent()

        try {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true
                override fun onPageFinished(view: WebView?, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                    val adapter = webView.createPrintDocumentAdapter("SGV_Receipt_${yajman.receiptNumber}")
                    printManager.print(
                        "Receipt ${yajman.receiptNumber}",
                        adapter,
                        PrintAttributes.Builder().build()
                    )
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (_: Exception) {
            shareText(context, "યજમાન રસીદ ${yajman.receiptNumber}", buildYajmanReceiptText(mandirName, yajman))
        }
    }

    fun buildYajmanReceiptText(mandirName: String, yajman: YajmanRecord): String {
        val balance = (yajman.pledgedAmount - yajman.paidAmount).coerceAtLeast(0.0)
        return """
            🙏 $mandirName - યજમાન રસીદ
            રસીદ નં: ${yajman.receiptNumber}
            ઉત્સવ: ${yajman.utsavName}
            RM ID: ${yajman.rmId}
            નામ: ${yajman.memberName}
            સેવા: ${yajman.sevaType}
            કુલ રકમ: ₹${yajman.pledgedAmount.toInt()}
            જમા રકમ: ₹${yajman.paidAmount.toInt()}
            બાકી રકમ: ₹${balance.toInt()}
            મોડ: ${yajman.paymentMode} (${yajman.paymentStatus})
        """.trimIndent()
    }

    private fun shareCsvFile(context: Context, fileName: String, content: String, chooserTitle: String) {
        try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launchSafe(context, Intent.createChooser(intent, chooserTitle), "ફાઇલ શેર કરી શકાઈ નથી.")
        } catch (_: Exception) {
            Toast.makeText(context, "CSV રિપોર્ટ બનાવવામાં ભૂલ આવી.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun csvEscape(value: String): String {
        val safe = value.replace("\"", "\"\"")
        return "\"$safe\""
    }

    private fun launchSafe(context: Context, intent: Intent, errorMsg: String) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
        }
    }
}
