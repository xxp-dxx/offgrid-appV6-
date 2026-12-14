package com.example.data

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    fun resolveApiKey(userKey: String?): String {
        if (!userKey.isNullOrBlank()) {
            return userKey.trim()
        }
        // Fallback to BuildConfig if configured
        val buildKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (_: Exception) {
            ""
        }
        return if (buildKey.isNotBlank() && buildKey != "MY_GEMINI_API_KEY") buildKey else ""
    }

    suspend fun generateReflection(
        apiKey: String,
        journalContext: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("BYOK_REQUIRED: Please configure your Gemini API Key in the Settings or Pepper prompt bar.")
            )
        }

        try {
            val systemInstruction = "You are Pepper, a wise, compassionate, and distraction-free personal diary companion in the Offgrid journal app. " +
                    "Your voice is calming, literary, and grounded. You never sound like generic corporate AI. You ask thoughtful, introspective questions " +
                    "and help the user find emotional clarity and peace in their private journal reflections."

            val prompt = buildString {
                if (journalContext.isNotBlank()) {
                    append("User's current journal entry:\n\"\"\"\n$journalContext\n\"\"\"\n\n")
                }
                append("User question/reflection:\n$userPrompt")
            }

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                }
                put("contents", contentsArray)

                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemInstruction) })
                    })
                })

                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("topP", 0.95)
                    put("topK", 40)
                })
            }

            val url = "$BASE_URL/$MODEL_NAME:generateContent?key=$apiKey"
            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                val errMsg = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message") ?: "API Error ${response.code}"
                } catch (_: Exception) {
                    "HTTP ${response.code}: $responseBody"
                }
                return@withContext Result.failure(Exception(errMsg))
            }

            val json = JSONObject(responseBody)
            val candidates = json.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text")

            if (!text.isNullOrBlank()) {
                Result.success(text.trim())
            } else {
                Result.failure(Exception("Empty response received from Gemini."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini API call failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeProse(
        apiKey: String,
        entryContent: String
    ): Result<List<JSONObject>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("BYOK_REQUIRED: Please configure your Gemini API Key in Settings to enable live AI prose coaching.")
            )
        }

        try {
            val systemPrompt = "You are an expert literary prose coach for private journals. Analyze the provided journal entry and return a strict JSON array of 3-4 constructive observations on writing rhythm, voice authenticity, emotional resonance, and precise vocabulary. " +
                    "Each object in the JSON array must have keys: 'type' (one of: 'rhythm', 'voice', 'vocabulary', 'insight'), 'original' (a short excerpt or theme), 'suggestion' (a constructive phrase), and 'explanation' (1-2 sentences of thoughtful craft guidance)."

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", "Journal entry to analyze:\n\"\"\"\n$entryContent\n\"\"\"") })
                        })
                    })
                })
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemPrompt) })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.4)
                })
            }

            val url = "$BASE_URL/$MODEL_NAME:generateContent?key=$apiKey"
            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("API Error ${response.code}: $responseBody"))
            }

            val json = JSONObject(responseBody)
            val text = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()

            val array = JSONArray(text)
            val list = mutableListOf<JSONObject>()
            for (i in 0 until array.length()) {
                list.add(array.getJSONObject(i))
            }
            Result.success(list)
        } catch (e: Exception) {
            Log.e(TAG, "Gemini analyzeProse failed", e)
            Result.failure(e)
        }
    }
}
