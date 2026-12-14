package com.example.data

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ParsedImportResult(
    val entries: List<DiaryEntry>,
    val detectedDiaries: List<Diary>,
    val summary: String,
    val isValid: Boolean,
    val error: String? = null
)

object JsonImportParser {
    private const val TAG = "JsonImportParser"

    fun parseJsonString(rawJson: String, defaultDiaryId: Long = 1L): ParsedImportResult {
        if (rawJson.isBlank()) {
            return ParsedImportResult(emptyList(), emptyList(), "Empty input", isValid = false, error = "Please paste or provide JSON text.")
        }

        try {
            val trimmed = rawJson.trim()
            val entriesList = mutableListOf<DiaryEntry>()
            val diariesList = mutableListOf<Diary>()

            if (trimmed.startsWith("[")) {
                // Direct array of entries (common in old web exports)
                val jsonArray = JSONArray(trimmed)
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    parseEntryObject(item, defaultDiaryId)?.let { entriesList.add(it) }
                }
            } else if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)

                // Check for diaries array
                val diariesArr = root.optJSONArray("diaries") ?: root.optJSONArray("journals")
                if (diariesArr != null) {
                    for (i in 0 until diariesArr.length()) {
                        val dObj = diariesArr.optJSONObject(i) ?: continue
                        val name = dObj.optString("name").ifBlank { dObj.optString("title", "Imported Journal") }
                        val color = dObj.optString("colorHex").ifBlank { dObj.optString("color", "#B5622A") }
                        diariesList.add(Diary(name = name, colorHex = color))
                    }
                }

                // Check for entries array
                val entriesArr = root.optJSONArray("entries")
                    ?: root.optJSONArray("notes")
                    ?: root.optJSONArray("items")
                    ?: root.optJSONArray("posts")

                if (entriesArr != null) {
                    for (i in 0 until entriesArr.length()) {
                        val eObj = entriesArr.optJSONObject(i) ?: continue
                        parseEntryObject(eObj, defaultDiaryId)?.let { entriesList.add(it) }
                    }
                } else {
                    // Maybe root itself is a single entry
                    parseEntryObject(root, defaultDiaryId)?.let { entriesList.add(it) }
                }
            } else {
                return ParsedImportResult(emptyList(), emptyList(), "Invalid format", isValid = false, error = "Text does not appear to be valid JSON (must start with [ or {).")
            }

            if (entriesList.isEmpty()) {
                return ParsedImportResult(
                    emptyList(),
                    diariesList,
                    "No entries found",
                    isValid = false,
                    error = "JSON parsed successfully but no valid journal entries or notes could be recognized."
                )
            }

            // Calculate date span
            val dates = entriesList.map { it.date }.sorted()
            val span = if (dates.isNotEmpty()) "${dates.first()} to ${dates.last()}" else "Various dates"
            val summary = "Detected ${entriesList.size} entries" +
                    (if (diariesList.isNotEmpty()) " across ${diariesList.size} journals" else "") +
                    " ($span)"

            return ParsedImportResult(
                entries = entriesList,
                detectedDiaries = diariesList,
                summary = summary,
                isValid = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse JSON import", e)
            return ParsedImportResult(
                emptyList(),
                emptyList(),
                "Syntax error",
                isValid = false,
                error = "JSON syntax error: ${e.message}"
            )
        }
    }

    private fun parseEntryObject(obj: JSONObject, fallbackDiaryId: Long): DiaryEntry? {
        val content = obj.optString("content")
            .ifBlank { obj.optString("body") }
            .ifBlank { obj.optString("text") }
            .ifBlank { obj.optString("entry") }
            .ifBlank { obj.optString("note") }

        val title = obj.optString("title")
            .ifBlank { obj.optString("name") }
            .ifBlank { obj.optString("subject") }

        if (content.isBlank() && title.isBlank()) {
            return null
        }

        // Normalize date
        var dateStr = obj.optString("date")
            .ifBlank { obj.optString("created_at") }
            .ifBlank { obj.optString("createdAt") }
            .ifBlank { obj.optString("timestamp") }

        dateStr = normalizeDateString(dateStr)

        val diaryId = obj.optLong("diaryId", fallbackDiaryId)
        val lockUntil = if (obj.has("lockUntilDate") && !obj.isNull("lockUntilDate")) {
            obj.optString("lockUntilDate")
        } else null

        val rawMood = obj.optString("mood").takeIf { !obj.isNull("mood") && it.isNotBlank() }
        val normalizedMood = OffgridMoods.findByIdOrLabel(rawMood)?.id ?: rawMood

        val explicitTags = buildList {
            obj.optJSONArray("tags")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = EntryExtrasHelper.normalizeTag(arr.optString(i))
                    if (t.isNotBlank()) add(t)
                }
            }
            obj.optString("tagsJson").takeIf { it.isNotBlank() }?.let { raw ->
                addAll(EntryExtrasHelper.parseTags(raw))
            }
        }
        val mergedTags = (explicitTags + EntryExtrasHelper.extractHashtags("$title\n$content")).distinct()
        val sketchJson = obj.optString("sketchJson", "")

        return DiaryEntry(
            diaryId = diaryId,
            date = dateStr,
            title = title,
            content = content,
            lockUntilDate = lockUntil,
            mood = normalizedMood,
            tagsJson = EntryExtrasHelper.encodeTags(mergedTags),
            sketchJson = sketchJson,
            isDraft = obj.optBoolean("isDraft", false)
        )
    }

    private fun normalizeDateString(raw: String): String {
        if (raw.isBlank()) {
            return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        }
        val clean = raw.trim()
        // If already yyyy-MM-dd
        if (clean.matches("\\d{4}-\\d{2}-\\d{2}".toRegex())) {
            return clean
        }
        // If ISO format like 2024-03-15T12:00:00.000Z
        if (clean.length >= 10 && clean.substring(0, 10).matches("\\d{4}-\\d{2}-\\d{2}".toRegex())) {
            return clean.substring(0, 10)
        }
        // If epoch millisecond
        val epoch = clean.toLongOrNull()
        if (epoch != null && epoch > 1000000000L) {
            return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(epoch))
        }

        // Try standard date formats
        val formats = listOf(
            "dd/MM/yyyy",
            "MM/dd/yyyy",
            "yyyy/MM/dd",
            "dd-MM-yyyy",
            "MMMM d, yyyy"
        )
        for (fmt in formats) {
            try {
                val parsed = SimpleDateFormat(fmt, Locale.getDefault()).parse(clean)
                if (parsed != null) {
                    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(parsed)
                }
            } catch (_: Exception) {}
        }

        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
}
