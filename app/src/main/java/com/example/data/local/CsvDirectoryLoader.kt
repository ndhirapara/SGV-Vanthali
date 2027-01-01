package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.model.normalizeMobile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

object CsvDirectoryLoader {
    private const val TAG = "CsvDirectoryLoader"
    private const val ASSET_FILE = "sgv_address_book_2026.csv"

    suspend fun ensureSeeded(context: Context, dao: DirectoryDao): Int = withContext(Dispatchers.IO) {
        val existing = dao.count()
        if (existing > 0) return@withContext existing

        return@withContext try {
            val rows = context.assets.open(ASSET_FILE).use { stream ->
                parseStream(stream, source = "CSV")
            }
            if (rows.isNotEmpty()) {
                rows.chunked(400).forEach { chunk ->
                    dao.upsertAll(chunk)
                }
            }
            rows.size
        } catch (e: Exception) {
            Log.e(TAG, "Failed to seed CSV directory: ${e.message}", e)
            0
        }
    }

    fun parseCsvText(csvText: String, source: String): List<DirectoryMemberEntity> {
        return csvText.byteInputStream(Charsets.UTF_8).use { parseStream(it, source) }
    }

    private fun parseStream(stream: InputStream, source: String): List<DirectoryMemberEntity> {
        val dedup = LinkedHashMap<String, DirectoryMemberEntity>()
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            var headerParsed = false
            var rmIdx = 0
            var nameIdx = 1
            var mobileIdx = 2
            var cityIdx = 3
            var photoIdx = 4

            reader.forEachLine { rawLine ->
                val line = rawLine.removePrefix("\uFEFF")
                if (line.isBlank()) return@forEachLine
                val cols = splitCsvLine(line)
                if (!headerParsed) {
                    val lower = cols.map { it.trim().lowercase() }
                    val looksLikeHeader = lower.any {
                        it.contains("rm") || it.contains("member") || it.contains("mobile") || it.contains("name") || it.contains("city")
                    }
                    if (looksLikeHeader) {
                        headerParsed = true
                        rmIdx = lower.indexOfFirst { it.contains("rm") || it == "id" }.takeIf { it >= 0 } ?: 0
                        nameIdx = lower.indexOfFirst { it.contains("member") || it.contains("name") || it.contains("નામ") }.takeIf { it >= 0 } ?: 1
                        mobileIdx = lower.indexOfFirst { it.contains("mobile") || it.contains("phone") || it.contains("મોબા") }.takeIf { it >= 0 } ?: 2
                        cityIdx = lower.indexOfFirst { it.contains("city") || it.contains("gam") || it.contains("શહેર") || it.contains("ગામ") }.takeIf { it >= 0 } ?: 3
                        photoIdx = lower.indexOfFirst { it.contains("photo") || it.contains("image") || it.contains("ફોટો") }.takeIf { it >= 0 } ?: 4
                        return@forEachLine
                    }
                    headerParsed = true
                }

                val rmId = cols.getOrNull(rmIdx)?.trim().orEmpty()
                val name = cols.getOrNull(nameIdx)?.trim().orEmpty()
                if (rmId.isEmpty() || name.isEmpty()) return@forEachLine

                val mobileRaw = cols.getOrNull(mobileIdx)?.trim().orEmpty()
                val city = cols.getOrNull(cityIdx)?.trim().orEmpty()
                val photo = cols.getOrNull(photoIdx)?.trim().orEmpty()

                dedup[rmId] = DirectoryMemberEntity(
                    rmId = rmId,
                    memberName = name,
                    mobile = mobileRaw,
                    mobileDigits = normalizeMobile(mobileRaw),
                    city = city,
                    photoPath = photo,
                    source = source
                )
            }
        }
        return dedup.values.toList()
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = ArrayList<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                ch == '\r' -> Unit
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
