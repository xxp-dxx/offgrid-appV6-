package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class MoodOption(
    val id: String,
    val label: String,
    val emoji: String
) {
    val displayText: String get() = "$emoji $label"
}

object OffgridMoods {
    val all = listOf(
        MoodOption("radiant", "Radiant", "✨"),
        MoodOption("calm", "Calm", "🌊"),
        MoodOption("focused", "Focused", "🎯"),
        MoodOption("grateful", "Grateful", "🌿"),
        MoodOption("nostalgic", "Nostalgic", "🕯️"),
        MoodOption("reflective", "Reflective", "🌙"),
        MoodOption("restless", "Restless", "🌪️"),
        MoodOption("melancholy", "Melancholy", "🌧️")
    )

    fun findByIdOrLabel(value: String?): MoodOption? {
        if (value.isNullOrBlank()) return null
        val clean = value.trim()
        return all.find {
            it.id.equals(clean, ignoreCase = true) ||
                it.label.equals(clean, ignoreCase = true) ||
                it.displayText.equals(clean, ignoreCase = true)
        }
    }
}

data class EntryPhotoAttachment(
    val id: String = UUID.randomUUID().toString(),
    val relativePath: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class SketchPoint(
    val x: Float, // normalized 0f..1f
    val y: Float  // normalized 0f..1f
)

data class SketchStroke(
    val colorArgb: Long,
    val strokeWidthDp: Float,
    val points: List<SketchPoint>
)

object EntryExtrasHelper {
    private const val MEDIA_DIR = "journal_media"
    private val HASHTAG_REGEX = Regex("(?<!\\w)#([A-Za-z0-9_\\-]{2,28})")

    fun parseTags(tagsJson: String?): List<String> {
        if (tagsJson.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(tagsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val t = normalizeTag(arr.optString(i))
                    if (t.isNotBlank() && !contains(t)) add(t)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeTags(tags: List<String>): String {
        val arr = JSONArray()
        tags.map { normalizeTag(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { arr.put(it) }
        return arr.toString()
    }

    fun normalizeTag(raw: String): String {
        return raw.trim()
            .removePrefix("#")
            .lowercase()
            .replace(Regex("[^a-z0-9_\\-]"), "")
            .take(28)
    }

    fun extractHashtags(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return HASHTAG_REGEX.findAll(text)
            .mapNotNull { normalizeTag(it.groupValues.getOrNull(1).orEmpty()).takeIf(String::isNotBlank) }
            .distinct()
            .toList()
    }

    fun effectiveTags(tagsJson: String?, title: String, content: String): List<String> {
        val manual = parseTags(tagsJson)
        val inline = extractHashtags("$title\n$content")
        return (manual + inline).distinct()
    }

    fun parseAttachments(attachmentsJson: String?): List<EntryPhotoAttachment> {
        if (attachmentsJson.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(attachmentsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("relativePath").trim()
                    if (path.isNotBlank()) {
                        add(
                            EntryPhotoAttachment(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                relativePath = path,
                                addedAt = obj.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeAttachments(items: List<EntryPhotoAttachment>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("relativePath", item.relativePath)
                    put("addedAt", item.addedAt)
                }
            )
        }
        return arr.toString()
    }

    fun parseSketch(sketchJson: String?): List<SketchStroke> {
        if (sketchJson.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(sketchJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val color = obj.optLong("color", 0xFF1F2937L)
                    val width = obj.optDouble("width", 4.0).toFloat()
                    val ptsArr = obj.optJSONArray("points") ?: continue
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val ptObj = ptsArr.optJSONObject(j) ?: continue
                            add(
                                SketchPoint(
                                    x = ptObj.optDouble("x", 0.0).toFloat().coerceIn(0f, 1f),
                                    y = ptObj.optDouble("y", 0.0).toFloat().coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                    if (pts.isNotEmpty()) {
                        add(SketchStroke(colorArgb = color, strokeWidthDp = width, points = pts))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeSketch(strokes: List<SketchStroke>): String {
        if (strokes.isEmpty()) return ""
        val arr = JSONArray()
        strokes.forEach { s ->
            if (s.points.isNotEmpty()) {
                val ptsArr = JSONArray()
                s.points.forEach { p ->
                    ptsArr.put(JSONObject().apply {
                        put("x", kotlin.math.round(p.x * 10000.0) / 10000.0)
                        put("y", kotlin.math.round(p.y * 10000.0) / 10000.0)
                    })
                }
                arr.put(JSONObject().apply {
                    put("color", s.colorArgb)
                    put("width", s.strokeWidthDp.toDouble())
                    put("points", ptsArr)
                })
            }
        }
        return if (arr.length() == 0) "" else arr.toString()
    }

    fun copyPickedPhotoToInternalMedia(context: Context, uri: Uri): EntryPhotoAttachment? {
        val tempFile = File.createTempFile("pick_photo_", ".tmp", context.cacheDir)
        return try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
                true
            } ?: false
            if (!copied || tempFile.length() <= 0L) return null

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOpts)
            val maxEdge = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxEdge > 0 && maxEdge / sampleSize > 1280) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts) ?: return null

            val scaled = if (decoded.width > 1280 || decoded.height > 1280) {
                val ratio = 1280f / maxOf(decoded.width, decoded.height)
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val mediaFolder = File(context.filesDir, MEDIA_DIR).apply { if (!exists()) mkdirs() }
            val fileName = "photo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
            val destFile = File(mediaFolder, fileName)
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 84, out)
                out.flush()
            }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()

            EntryPhotoAttachment(relativePath = "$MEDIA_DIR/$fileName")
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun resolveMediaFile(context: Context, relativePath: String): File {
        return File(context.filesDir, relativePath)
    }

    fun loadBitmapForPreview(context: Context, relativePath: String, maxDimPx: Int = 720): Bitmap? {
        return try {
            val file = resolveMediaFile(context, relativePath)
            if (!file.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            val largest = maxOf(opts.outWidth, opts.outHeight)
            var sample = 1
            while (largest > 0 && largest / sample > maxDimPx) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Throwable) {
            null
        }
    }

    fun encodeMediaFileForVault(context: Context, relativePath: String): String? {
        return try {
            val file = resolveMediaFile(context, relativePath)
            if (!file.exists()) return null
            val bytes = file.readBytes()
            if (bytes.size <= 350_000) {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } else {
                // Recompress slightly for vault transport
                val bmp = loadBitmapForPreview(context, relativePath, maxDimPx = 960) ?: return null
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 74, baos)
                bmp.recycle()
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun restoreMediaFileFromVault(context: Context, relativePath: String, base64Data: String) {
        try {
            val clean = relativePath.trim().removePrefix("/")
            if (!clean.startsWith("$MEDIA_DIR/")) return
            val target = resolveMediaFile(context, clean)
            target.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val bytes = Base64.decode(base64Data, Base64.NO_WRAP)
            FileOutputStream(target).use { out ->
                out.write(bytes)
                out.flush()
            }
        } catch (_: Throwable) {
        }
    }

    fun findOnThisDayMemory(entries: List<DiaryEntry>, todayDate: String): Pair<DiaryEntry, String>? {
        if (todayDate.length < 10 || entries.isEmpty()) return null
        val todayYear = todayDate.substring(0, 4).toIntOrNull() ?: return null
        val todayMonth = todayDate.substring(5, 7).toIntOrNull() ?: return null
        val todayMonthDay = todayDate.substring(5, 10)
        val todayDay = todayDate.substring(8, 10)

        // 1. Exact anniversary match from previous years (e.g. "1 year ago")
        val yearMatch = entries
            .filter { e ->
                e.date.length >= 10 &&
                    e.date.substring(5, 10) == todayMonthDay &&
                    (e.date.substring(0, 4).toIntOrNull() ?: todayYear) < todayYear &&
                    (e.title.isNotBlank() || e.content.isNotBlank())
            }
            .sortedByDescending { it.date }
            .firstOrNull()

        if (yearMatch != null) {
            val diffYears = todayYear - (yearMatch.date.substring(0, 4).toIntOrNull() ?: todayYear)
            val label = if (diffYears == 1) "1 year ago today" else "$diffYears years ago today"
            return yearMatch to label
        }

        // 2. Fallback: exact day-of-month match from an earlier month ("1 month ago" / "N months ago")
        val monthMatch = entries
            .filter { e ->
                if (e.date.length < 10) return@filter false
                val y = e.date.substring(0, 4).toIntOrNull() ?: return@filter false
                val m = e.date.substring(5, 7).toIntOrNull() ?: return@filter false
                val d = e.date.substring(8, 10)
                val monthsAgo = (todayYear - y) * 12 + (todayMonth - m)
                d == todayDay && monthsAgo > 0 && (e.title.isNotBlank() || e.content.isNotBlank())
            }
            .sortedByDescending { it.date }
            .firstOrNull()

        if (monthMatch != null) {
            val y = monthMatch.date.substring(0, 4).toInt()
            val m = monthMatch.date.substring(5, 7).toInt()
            val monthsAgo = (todayYear - y) * 12 + (todayMonth - m)
            val label = if (monthsAgo == 1) "1 month ago today" else "$monthsAgo months ago today"
            return monthMatch to label
        }

        return null
    }
}
