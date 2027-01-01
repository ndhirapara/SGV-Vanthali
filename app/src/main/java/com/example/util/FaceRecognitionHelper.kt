package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.data.model.DisplayMember
import com.example.data.model.sanitizeFirestoreDocId
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class FaceSignature(
    val embedding: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FaceSignature) return false
        return embedding.contentEquals(other.embedding)
    }

    override fun hashCode(): Int = embedding.contentHashCode()
}

data class FaceMatchResult(
    val member: DisplayMember,
    val similarity: Float,
    val matchPercent: Int
)

/**
 * Real on-device face recognition powered by ML Kit Face Detection (alignment via eye landmarks)
 * + MobileFaceNet (112x112 RGB -> L2-normalized 192-D neural embedding) via LiteRT.
 */
object FaceRecognitionHelper {

    private const val TAG = "FaceRecognition"
    private const val MODEL_ASSET_NAME = "mobilefacenet.tflite"
    private const val INPUT_SIZE = 112
    private const val EMBEDDING_DIM = 192
    private const val INDEX_IMAGE_MAX_DIM = 420
    private const val PARALLEL_INDEX_LIMIT = 6
    private const val HTTP_CONNECT_TIMEOUT_MS = 5000
    private const val HTTP_READ_TIMEOUT_MS = 8000
    private const val CACHE_FILE_NAME = "face_embeddings_mfn_v1.json"
    private const val OLD_CACHE_FILE_NAME = "face_signatures_v2.json"
    private const val NEGATIVE_CACHE_TTL_MS = 5 * 60 * 1000L

    /**
     * L2-normalized MobileFaceNet cosine similarity threshold.
     * Same person typically scores 0.55 - 0.94; different people typically score -0.10 - 0.36.
     */
    const val MIN_MATCH_THRESHOLD = 0.48f

    private val signatureCache = ConcurrentHashMap<String, FaceSignature>()
    private val failedCache = ConcurrentHashMap<String, Long>()
    private val diskCacheLoaded = AtomicBoolean(false)
    private val diskCacheLock = Mutex()
    private val detectorMutex = Mutex()
    private val interpreterMutex = Mutex()
    private val indexMutex = Mutex()

    @Volatile
    private var fastDetectorInstance: FaceDetector? = null

    @Volatile
    private var interpreterInstance: Interpreter? = null

    @Volatile
    private var modelOutputDim: Int = EMBEDDING_DIM

    private fun getDetector(): FaceDetector {
        return fastDetectorInstance ?: synchronized(this) {
            fastDetectorInstance ?: FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                    .setMinFaceSize(0.12f)
                    .build()
            ).also { fastDetectorInstance = it }
        }
    }

    private fun getInterpreter(context: Context): Interpreter? {
        interpreterInstance?.let { return it }
        return synchronized(this) {
            interpreterInstance ?: runCatching {
                val appCtx = context.applicationContext
                val modelBuffer = loadModelFile(appCtx, MODEL_ASSET_NAME)
                val options = Interpreter.Options().apply {
                    setNumThreads(4)
                }
                Interpreter(modelBuffer, options).also { interp ->
                    val outShape = interp.getOutputTensor(0).shape()
                    if (outShape.isNotEmpty()) {
                        modelOutputDim = outShape.last().coerceAtLeast(1)
                    }
                    Log.d(TAG, "Loaded $MODEL_ASSET_NAME (outputDim=$modelOutputDim)")
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to load $MODEL_ASSET_NAME: ${err.message}", err)
            }.getOrNull()?.also { interpreterInstance = it }
        }
    }

    private fun loadModelFile(context: Context, assetName: String): ByteBuffer {
        context.assets.openFd(assetName).use { fd ->
            FileInputStream(fd.fileDescriptor).use { fis ->
                return fis.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
    }

    private fun cacheKeyFor(member: DisplayMember): String {
        return "${member.rmId.trim()}|${normalizeDriveImageUrl(member.photoPath)}"
    }

    private fun clearMemberFromCache(rmId: String) {
        val prefix = "${rmId.trim()}|"
        signatureCache.keys.filter { it.startsWith(prefix) }.forEach { signatureCache.remove(it) }
        failedCache.keys.filter { it.startsWith(prefix) }.forEach { failedCache.remove(it) }
    }

    suspend fun clearAllCache(context: Context) {
        signatureCache.clear()
        failedCache.clear()
        withContext(Dispatchers.IO) {
            diskCacheLock.withLock {
                runCatching { File(context.filesDir, CACHE_FILE_NAME).delete() }
            }
        }
    }

    suspend fun ensureDiskCacheLoaded(context: Context) {
        if (diskCacheLoaded.get()) return
        withContext(Dispatchers.IO) {
            diskCacheLock.withLock {
                if (diskCacheLoaded.get()) return@withLock
                // Remove legacy non-neural signature cache so old inaccurate entries are replaced
                runCatching { File(context.filesDir, OLD_CACHE_FILE_NAME).delete() }
                val file = File(context.filesDir, CACHE_FILE_NAME)
                if (file.exists()) {
                    runCatching {
                        val root = JSONObject(file.readText())
                        val keys = root.keys()
                        var loaded = 0
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val arr = root.optJSONArray(key) ?: continue
                            if (arr.length() >= 64) {
                                val vec = arr.toFloatArray()
                                l2Normalize(vec)
                                signatureCache[key] = FaceSignature(vec)
                                loaded++
                            }
                        }
                        Log.d(TAG, "Loaded $loaded MobileFaceNet embeddings from disk")
                    }.onFailure {
                        Log.w(TAG, "Failed to read face cache: ${it.message}")
                    }
                }
                diskCacheLoaded.set(true)
            }
        }
    }

    private suspend fun persistDiskCache(context: Context) {
        withContext(Dispatchers.IO) {
            diskCacheLock.withLock {
                runCatching {
                    val root = JSONObject()
                    for ((key, sig) in signatureCache.entries) {
                        root.put(key, sig.embedding.toJsonArray())
                    }
                    val target = File(context.filesDir, CACHE_FILE_NAME)
                    val tmp = File(context.filesDir, "$CACHE_FILE_NAME.tmp")
                    tmp.writeText(root.toString())
                    if (tmp.exists()) {
                        tmp.renameTo(target)
                    }
                }.onFailure {
                    Log.w(TAG, "Failed to persist face cache: ${it.message}")
                }
            }
        }
    }

    private fun FloatArray.toJsonArray(): JSONArray {
        val arr = JSONArray()
        for (v in this) {
            arr.put(((v * 100000f).toInt()) / 100000.0)
        }
        return arr
    }

    private fun JSONArray.toFloatArray(): FloatArray {
        val out = FloatArray(length())
        for (i in 0 until length()) {
            out[i] = optDouble(i, 0.0).toFloat()
        }
        return out
    }

    fun hasValidPhotoPath(path: String): Boolean {
        val p = path.trim()
        return p.startsWith("content://") ||
            p.startsWith("file://") ||
            p.startsWith("http://") ||
            p.startsWith("https://") ||
            (p.startsWith("/") && File(p).exists())
    }

    fun getCachedCount(members: List<DisplayMember>): Int {
        var count = 0
        for (m in members) {
            if (signatureCache.containsKey(cacheKeyFor(m))) count++
        }
        return count
    }

    fun resetFailedCache() {
        failedCache.clear()
    }

    suspend fun saveMemberPhotoLocally(context: Context, uri: Uri, rmId: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val bmp = loadMemberBitmap(context, uri.toString(), maxDim = 640) ?: return@withContext null
                val dir = File(context.filesDir, "member_photos").apply { mkdirs() }
                val safeId = sanitizeFirestoreDocId(rmId, "member")
                dir.listFiles { f -> f.name == "$safeId.jpg" || f.name.startsWith("${safeId}_") }
                    ?.forEach { runCatching { it.delete() } }

                val outFile = File(dir, "${safeId}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bmp.recycle()
                clearMemberFromCache(rmId)
                outFile.absolutePath
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist member photo: ${e.message}")
                null
            }
        }

    private val driveFileIdPatterns = listOf(
        Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_\\-]+)"),
        Regex("drive\\.google\\.com/open\\?[^#]*id=([a-zA-Z0-9_\\-]+)"),
        Regex("drive\\.google\\.com/uc\\?[^#]*id=([a-zA-Z0-9_\\-]+)"),
        Regex("drive\\.google\\.com/thumbnail\\?[^#]*id=([a-zA-Z0-9_\\-]+)")
    )

    fun normalizeDriveImageUrl(raw: String): String {
        val p = raw.trim()
        if (p.isEmpty()) return ""
        if (p.contains("lh3.googleusercontent.com/d/", ignoreCase = true)) return p
        for (regex in driveFileIdPatterns) {
            val match = regex.find(p)
            if (match != null) {
                val fileId = match.groupValues[1]
                if (fileId.length >= 10) {
                    return "https://lh3.googleusercontent.com/d/$fileId=w800"
                }
            }
        }
        return p
    }

    private fun toFastThumbnailUrl(raw: String): String {
        val normalized = normalizeDriveImageUrl(raw)
        if (normalized.contains("lh3.googleusercontent.com/d/", ignoreCase = true)) {
            return normalized.replace(Regex("=w\\d+$"), "=w400")
                .let { if (it.contains("=w")) it else "$it=w400" }
        }
        return normalized
    }

    fun resolveImageModel(photoPath: String): Any? {
        val p = normalizeDriveImageUrl(photoPath)
        return when {
            p.isEmpty() -> null
            p.startsWith("/") -> File(p).takeIf { it.exists() }
            p.startsWith("content://") || p.startsWith("file://") ||
                p.startsWith("http://") || p.startsWith("https://") -> p
            else -> null
        }
    }

    private fun exifToDegrees(exif: ExifInterface): Int {
        return when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }

    suspend fun loadMemberBitmap(
        context: Context,
        photoPath: String,
        maxDim: Int = 640
    ): Bitmap? = withContext(Dispatchers.IO) {
        val p = if (maxDim <= 480) toFastThumbnailUrl(photoPath) else normalizeDriveImageUrl(photoPath)
        if (p.isEmpty()) return@withContext null
        try {
            val loaded = when {
                p.startsWith("/") -> {
                    val file = File(p)
                    if (file.exists()) decodeFileSampledWithExif(file.absolutePath, maxDim) else null
                }
                p.startsWith("file://") -> {
                    val file = File(Uri.parse(p).path.orEmpty())
                    if (file.exists()) decodeFileSampledWithExif(file.absolutePath, maxDim) else null
                }
                p.startsWith("content://") -> {
                    decodeUriSampledWithExif(context, Uri.parse(p), maxDim)
                }
                p.startsWith("http://") || p.startsWith("https://") -> {
                    downloadHttpBitmap(p, maxDim)
                }
                else -> null
            } ?: return@withContext null
            val scaled = scaleDownBitmap(loaded, maxDim)
            if (scaled !== loaded) loaded.recycle()
            scaled
        } catch (e: Exception) {
            Log.w(TAG, "Could not load member bitmap ($p): ${e.message}")
            null
        }
    }

    private fun decodeFileSampledWithExif(path: String, maxDim: Int): Bitmap? {
        val rotation = runCatching { exifToDegrees(ExifInterface(path)) }.getOrDefault(0)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        val raw = BitmapFactory.decodeFile(path, opts) ?: return null
        val upright = rotateAndMirrorBitmap(raw, rotation, mirrorHorizontal = false)
        if (upright !== raw) raw.recycle()
        return upright
    }

    private fun decodeUriSampledWithExif(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                exifToDegrees(ExifInterface(stream))
            } ?: 0
        }.getOrDefault(0)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val upright = rotateAndMirrorBitmap(raw, rotation, mirrorHorizontal = false)
        if (upright !== raw) raw.recycle()
        return upright
    }

    private fun downloadHttpBitmap(urlString: String, maxDim: Int): Bitmap? {
        val conn = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.instanceFollowRedirects = true
            conn.connectTimeout = HTTP_CONNECT_TIMEOUT_MS
            conn.readTimeout = HTTP_READ_TIMEOUT_MS
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "HTTP $code for $urlString")
                return null
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            val rotation = runCatching {
                exifToDegrees(ExifInterface(ByteArrayInputStream(bytes)))
            }.getOrDefault(0)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            }
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val upright = rotateAndMirrorBitmap(raw, rotation, mirrorHorizontal = false)
            if (upright !== raw) raw.recycle()
            upright
        } finally {
            conn.disconnect()
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        val longest = max(width, height)
        while ((longest / (sample * 2)) >= maxDim) {
            sample *= 2
        }
        return sample
    }

    fun rotateAndMirrorBitmap(bitmap: Bitmap, rotationDegrees: Int, mirrorHorizontal: Boolean): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontal) return bitmap
        val matrix = Matrix()
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    suspend fun detectLargestFace(bitmap: Bitmap): Face? {
        val detector = getDetector()
        return detectorMutex.withLock {
            val image = InputImage.fromBitmap(bitmap, 0)
            suspendCancellableCoroutine { cont ->
                detector.process(image)
                    .addOnSuccessListener { faces ->
                        val largest = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                        if (cont.isActive) cont.resume(largest)
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Face detection failed: ${e.message}")
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
    }

    /**
     * Produces a square, eye-aligned 112x112 face crop using a single affine matrix.
     * Mirror-safe eye ordering ensures proper horizontal alignment for both front/back cameras.
     */
    private fun cropAlignedFace112(bitmap: Bitmap, face: Face): Bitmap {
        val box = face.boundingBox
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position

        // Balanced square crop matching MobileFaceNet training framing
        val side = (max(box.width(), box.height()) * 1.18f).coerceAtLeast(16f)
        val cx = box.exactCenterX()
        val cy = box.exactCenterY()

        val rollAngleDeg = if (leftEye != null && rightEye != null) {
            val leftMost = if (leftEye.x <= rightEye.x) leftEye else rightEye
            val rightMost = if (leftEye.x <= rightEye.x) rightEye else leftEye
            val dx = (rightMost.x - leftMost.x).coerceAtLeast(1f)
            val dy = rightMost.y - leftMost.y
            val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
            if (abs(deg) in 1.5f..35f) -deg else 0f
        } else {
            0f
        }

        val output = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val scale = INPUT_SIZE / side
        val matrix = Matrix().apply {
            postTranslate(-cx, -cy)
            if (rollAngleDeg != 0f) {
                postRotate(rollAngleDeg)
            }
            postScale(scale, scale)
            postTranslate(INPUT_SIZE * 0.5f, INPUT_SIZE * 0.5f)
        }
        canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return output
    }

    private fun bitmapToInputBuffer(bitmap: Bitmap): ByteBuffer {
        val inputBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3)
        inputBuffer.order(ByteOrder.nativeOrder())
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        for (c in pixels) {
            // MobileFaceNet normalization matching training preprocessing: (channel - 128) / 128
            inputBuffer.putFloat((Color.red(c) - 128f) / 128f)
            inputBuffer.putFloat((Color.green(c) - 128f) / 128f)
            inputBuffer.putFloat((Color.blue(c) - 128f) / 128f)
        }
        inputBuffer.rewind()
        return inputBuffer
    }

    private suspend fun runEmbeddingInference(
        context: Context,
        faceBitmap112: Bitmap
    ): FloatArray? {
        val interp = getInterpreter(context) ?: return null
        val input = bitmapToInputBuffer(faceBitmap112)
        val output = Array(1) { FloatArray(modelOutputDim) }
        interpreterMutex.withLock {
            interp.run(input, output)
        }
        val vec = output[0]
        l2Normalize(vec)
        return vec
    }

    suspend fun extractSignature(
        context: Context,
        bitmap: Bitmap,
        useMirrorAugment: Boolean = false
    ): FaceSignature? {
        val face = detectLargestFace(bitmap) ?: return null
        val cropped = cropAlignedFace112(bitmap, face)
        return try {
            val emb = runEmbeddingInference(context, cropped) ?: return null
            if (useMirrorAugment) {
                val flipped = rotateAndMirrorBitmap(cropped, 0, mirrorHorizontal = true)
                try {
                    val embFlip = runEmbeddingInference(context, flipped)
                    if (embFlip != null && embFlip.size == emb.size) {
                        for (i in emb.indices) {
                            emb[i] = (emb[i] + embFlip[i]) * 0.5f
                        }
                        l2Normalize(emb)
                    }
                } finally {
                    if (flipped !== cropped) flipped.recycle()
                }
            }
            FaceSignature(emb)
        } finally {
            cropped.recycle()
        }
    }

    suspend fun prewarmSignatures(
        context: Context,
        members: List<DisplayMember>,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        ensureDiskCacheLoaded(context)
        val candidates = members.filter { hasValidPhotoPath(it.photoPath) }
        if (candidates.isEmpty()) return@withContext
        indexMutex.withLock {
            indexMissingCandidates(context, candidates, onProgress)
        }
    }

    private suspend fun indexMissingCandidates(
        context: Context,
        candidates: List<DisplayMember>,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Int = coroutineScope {
        val now = System.currentTimeMillis()
        val missing = candidates.filter { member ->
            val key = cacheKeyFor(member)
            if (signatureCache.containsKey(key)) return@filter false
            val failedAt = failedCache[key]
            if (failedAt != null && (now - failedAt) < NEGATIVE_CACHE_TTL_MS) return@filter false
            true
        }
        val total = candidates.size
        val alreadyDone = total - missing.size
        onProgress?.invoke(alreadyDone, total)
        if (missing.isEmpty()) return@coroutineScope 0

        // Ensure interpreter loads once before concurrent workers start
        if (getInterpreter(context) == null) return@coroutineScope 0

        val doneCounter = AtomicInteger(alreadyDone)
        val newlyIndexed = AtomicInteger(0)
        val semaphore = Semaphore(PARALLEL_INDEX_LIMIT)

        try {
            missing.map { member ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val key = cacheKeyFor(member)
                        if (!signatureCache.containsKey(key)) {
                            val bmp = loadMemberBitmap(context, member.photoPath, maxDim = INDEX_IMAGE_MAX_DIM)
                            if (bmp == null) {
                                failedCache[key] = System.currentTimeMillis()
                            } else {
                                try {
                                    // Flip-averaged embedding makes indexed member profiles far more robust to angle
                                    val sig = extractSignature(context, bmp, useMirrorAugment = true)
                                    if (sig != null) {
                                        signatureCache[key] = sig
                                        failedCache.remove(key)
                                        val addedNow = newlyIndexed.incrementAndGet()
                                        if (addedNow % 15 == 0) {
                                            persistDiskCache(context)
                                        }
                                    } else {
                                        failedCache[key] = System.currentTimeMillis()
                                    }
                                } finally {
                                    bmp.recycle()
                                }
                            }
                        }
                        onProgress?.invoke(doneCounter.incrementAndGet(), total)
                    }
                }
            }.awaitAll()
        } finally {
            if (newlyIndexed.get() > 0) {
                withContext(NonCancellable) {
                    persistDiskCache(context)
                }
            }
        }
        newlyIndexed.get()
    }

    suspend fun matchAgainstMembers(
        context: Context,
        querySignature: FaceSignature,
        members: List<DisplayMember>,
        maxResults: Int = 5,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): List<FaceMatchResult> = withContext(Dispatchers.Default) {
        val candidates = members.filter { hasValidPhotoPath(it.photoPath) }
        if (candidates.isEmpty()) return@withContext emptyList()

        ensureDiskCacheLoaded(context)
        indexMutex.withLock {
            indexMissingCandidates(context, candidates, onProgress)
        }

        val scored = mutableListOf<FaceMatchResult>()
        for (member in candidates) {
            val memberSig = signatureCache[cacheKeyFor(member)] ?: continue
            val cosSim = cosineSimilarity(querySignature.embedding, memberSig.embedding)
            if (cosSim >= MIN_MATCH_THRESHOLD) {
                // Convert MobileFaceNet cosine similarity (0.48..0.92) to intuitive confidence % (60..99%)
                val pct = (60f + ((cosSim - MIN_MATCH_THRESHOLD) / (0.90f - MIN_MATCH_THRESHOLD)) * 39f)
                    .toInt()
                    .coerceIn(60, 99)
                scored.add(
                    FaceMatchResult(
                        member = member,
                        similarity = cosSim,
                        matchPercent = pct
                    )
                )
            }
        }
        scored.sortedByDescending { it.similarity }.take(maxResults)
    }

    private fun l2Normalize(vec: FloatArray) {
        var sumSq = 0f
        for (v in vec) sumSq += v * v
        val norm = sqrt(sumSq).coerceAtLeast(1e-8f)
        for (i in vec.indices) vec[i] /= norm
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return -1f
        var dot = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
        }
        return dot.coerceIn(-1f, 1f)
    }

    private fun scaleDownBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = max(w, h)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }
}
