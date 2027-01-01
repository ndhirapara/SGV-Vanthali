package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1
            )
            val matrix = MultiFormatWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun buildMemberQrPayload(rmId: String, mobile: String): String {
        return "SGV:$rmId|$mobile"
    }

    fun parseMemberQrPayload(raw: String): String {
        val text = raw.trim()
        return when {
            text.startsWith("SGV:", ignoreCase = true) -> {
                text.substringAfter(":").substringBefore("|").trim()
            }
            text.contains("RM_ID=", ignoreCase = true) -> {
                text.substringAfter("RM_ID=").substringBefore("&").trim()
            }
            else -> text
        }
    }

    fun buildUpiUri(
        upiId: String,
        payeeName: String,
        amount: Double,
        note: String
    ): String {
        val cleanVpa = upiId.trim().ifBlank { "sgvmandir@upi" }
        val cleanName = Uri.encode(payeeName.trim().ifBlank { "SGV Mandir Trust" })
        val cleanNote = Uri.encode(note.trim().ifBlank { "Utsav Yajman Seva" })
        val amtText = if (amount > 0) String.format(java.util.Locale.US, "%.2f", amount) else ""
        return buildString {
            append("upi://pay?pa=")
            append(Uri.encode(cleanVpa))
            append("&pn=")
            append(cleanName)
            if (amtText.isNotEmpty()) {
                append("&am=")
                append(amtText)
            }
            append("&cu=INR&tn=")
            append(cleanNote)
        }
    }
}
