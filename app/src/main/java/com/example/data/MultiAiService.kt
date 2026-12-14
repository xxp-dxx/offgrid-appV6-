package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class AiProviderType(val id: String, val displayName: String) {
    GEMINI("GEMINI", "Google Gemini"),
    ANTHROPIC("ANTHROPIC", "Anthropic Claude"),
    OLLAMA("OLLAMA", "Ollama (Self-Hosted)"),
    NONE("NONE", "None (Local Only)")
}

object MultiAiService {
    private const val TAG = "MultiAiService"

    private val client = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private const val PEPPER_SYSTEM_PROMPT =
        "You are Pepper, a wise, serene, literary, and introspective companion in the Offgrid journal. " +
        "You speak with warmth, poetic grounding, and genuine psychological empathy. " +
        "You avoid corporate clichés, bulleted buzzwords, or superficial cheerleading. " +
        "You help the user explore their inner landscape, emotional truth, and private reflections."

    /**
     * Test connection for a given provider configuration.
     */
    suspend fun testConnection(
        provider: String,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            when (provider.uppercase()) {
                "GEMINI" -> {
                    if (apiKey.isBlank()) return@withContext Result.failure(Exception("Gemini API key cannot be empty."))
                    val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
                    val bodyJson = JSONObject().apply {
                        put("contents", JSONArray().apply {
                            put(JSONObject().apply {
                                put("parts", JSONArray().apply {
                                    put(JSONObject().apply { put("text", "Hello, confirm connection in one sentence.") })
                                })
                            })
                        })
                    }
                    val request = Request.Builder()
                        .url(url)
                        .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    val response = client.newCall(request).execute()
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = extractErrorMessage(raw, response.code)
                        return@withContext Result.failure(Exception(msg))
                    }
                    val text = parseGeminiText(raw)
                    Result.success(text.ifBlank { "Connected successfully to Gemini!" })
                }

                "ANTHROPIC" -> {
                    if (apiKey.isBlank()) return@withContext Result.failure(Exception("Anthropic API key cannot be empty."))
                    val url = "https://api.anthropic.com/v1/messages"
                    val bodyJson = JSONObject().apply {
                        put("model", model)
                        put("max_tokens", 60)
                        put("messages", JSONArray().apply {
                            put(JSONObject().apply {
                                put("role", "user")
                                put("content", "Hello, confirm connection in one sentence.")
                            })
                        })
                    }
                    val request = Request.Builder()
                        .url(url)
                        .header("x-api-key", apiKey.trim())
                        .header("anthropic-version", "2023-06-01")
                        .header("content-type", "application/json")
                        .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    val response = client.newCall(request).execute()
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = extractErrorMessage(raw, response.code)
                        return@withContext Result.failure(Exception(msg))
                    }
                    val text = parseAnthropicText(raw)
                    Result.success(text.ifBlank { "Connected successfully to Claude!" })
                }

                "OLLAMA" -> {
                    val cleanBase = baseUrl.trim().removeSuffix("/")
                    val url = "$cleanBase/api/chat"
                    val bodyJson = JSONObject().apply {
                        put("model", model)
                        put("messages", JSONArray().apply {
                            put(JSONObject().apply {
                                put("role", "user")
                                put("content", "Hello, confirm connection in one sentence.")
                            })
                        })
                        put("stream", false)
                    }
                    val request = Request.Builder()
                        .url(url)
                        .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    val response = client.newCall(request).execute()
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(Exception("Ollama HTTP ${response.code}: $raw"))
                    }
                    val text = parseOllamaText(raw)
                    Result.success(text.ifBlank { "Connected successfully to local Ollama!" })
                }

                else -> Result.failure(Exception("No AI provider selected."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Test connection failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generate introspective response from Pepper using the configured provider.
     */
    suspend fun generateReflection(
        settings: AppSettings,
        journalContext: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!settings.isByokConfigured) {
            return@withContext Result.failure(
                IllegalStateException("BYOK_REQUIRED: Please configure an AI provider in Settings or the BYOK dialog.")
            )
        }

        try {
            val combinedUserContent = buildString {
                if (journalContext.isNotBlank()) {
                    append("User's current journal entry:\n\"\"\"\n$journalContext\n\"\"\"\n\n")
                }
                append("User question or reflection:\n$userPrompt")
            }

            when (settings.aiProvider.uppercase()) {
                "GEMINI" -> callGemini(settings.geminiApiKey, settings.geminiModel, PEPPER_SYSTEM_PROMPT, combinedUserContent)
                "ANTHROPIC" -> callAnthropic(settings.anthropicApiKey, settings.anthropicModel, PEPPER_SYSTEM_PROMPT, combinedUserContent)
                "OLLAMA" -> callOllama(settings.ollamaBaseUrl, settings.ollamaModel, PEPPER_SYSTEM_PROMPT, combinedUserContent)
                else -> Result.failure(Exception("No active AI provider configured."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "generateReflection failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generate an original daily reflection by Pepper.
     */
    suspend fun generateDailyReflection(settings: AppSettings): Result<String> = withContext(Dispatchers.IO) {
        if (!settings.isByokConfigured) {
            return@withContext Result.failure(
                IllegalStateException("BYOK not configured. Connect Gemini, Claude, or Ollama to enable daily reflections.")
            )
        }

        val prompt = "Write an original, short, poetic daily reflection (2 to 3 sentences maximum) for today. " +
                "It should be contemplative, grounded, and evoke stillness, solitude, or mindful awareness. " +
                "Do not quote other authors; compose an original meditative thought. " +
                "End with a line break and '— Pepper'."

        when (settings.aiProvider.uppercase()) {
            "GEMINI" -> callGemini(settings.geminiApiKey, settings.geminiModel, PEPPER_SYSTEM_PROMPT, prompt)
            "ANTHROPIC" -> callAnthropic(settings.anthropicApiKey, settings.anthropicModel, PEPPER_SYSTEM_PROMPT, prompt)
            "OLLAMA" -> callOllama(settings.ollamaBaseUrl, settings.ollamaModel, PEPPER_SYSTEM_PROMPT, prompt)
            else -> Result.failure(Exception("No active provider."))
        }
    }

    /**
     * Analyze prose using the configured provider.
     */
    suspend fun analyzeProse(
        settings: AppSettings,
        entryContent: String
    ): Result<List<JSONObject>> = withContext(Dispatchers.IO) {
        if (!settings.isByokConfigured) {
            return@withContext Result.failure(
                IllegalStateException("BYOK not configured. Set up an AI provider in Settings to enable live prose coaching.")
            )
        }

        val systemPrompt = "You are a thoughtful prose craft coach. Analyze the given journal text and return a strict JSON array of 3-4 constructive craft observations. " +
                "Each item must be a JSON object with keys: 'type' ('rhythm' | 'voice' | 'vocabulary' | 'insight'), 'original' (short snippet or focus), 'suggestion' (constructive idea), and 'explanation' (1-2 sentences of literary craft reasoning). " +
                "Return ONLY the raw JSON array without markdown formatting or code blocks."

        try {
            val rawRes = when (settings.aiProvider.uppercase()) {
                "GEMINI" -> callGemini(settings.geminiApiKey, settings.geminiModel, systemPrompt, entryContent, jsonMode = true)
                "ANTHROPIC" -> callAnthropic(settings.anthropicApiKey, settings.anthropicModel, systemPrompt, entryContent)
                "OLLAMA" -> callOllama(settings.ollamaBaseUrl, settings.ollamaModel, systemPrompt, entryContent)
                else -> return@withContext Result.failure(Exception("No active provider."))
            }

            if (rawRes.isFailure) return@withContext Result.failure(rawRes.exceptionOrNull() ?: Exception("Unknown failure"))
            val rawText = rawRes.getOrNull().orEmpty().trim()
            val cleanJson = extractJsonArrayString(rawText)
            val jsonArr = JSONArray(cleanJson)
            val list = mutableListOf<JSONObject>()
            for (i in 0 until jsonArr.length()) {
                val obj = jsonArr.optJSONObject(i)
                if (obj != null) list.add(obj)
            }
            Result.success(list)
        } catch (e: Exception) {
            Log.e(TAG, "Prose analysis parse failed", e)
            Result.failure(e)
        }
    }

    // --- Provider Call Implementations ---

    private fun callGemini(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String,
        jsonMode: Boolean = false
    ): Result<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", userText) })
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", systemInstruction) })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.7)
                if (jsonMode) put("responseMimeType", "application/json")
            })
        }
        val request = Request.Builder()
            .url(url)
            .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val response = client.newCall(request).execute()
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            return Result.failure(Exception(extractErrorMessage(body, response.code)))
        }
        return Result.success(parseGeminiText(body))
    }

    private fun callAnthropic(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String
    ): Result<String> {
        val url = "https://api.anthropic.com/v1/messages"
        val requestJson = JSONObject().apply {
            put("model", model)
            put("max_tokens", 1024)
            put("system", systemInstruction)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userText)
                })
            })
            put("temperature", 0.7)
        }
        val request = Request.Builder()
            .url(url)
            .header("x-api-key", apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .header("content-type", "application/json")
            .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val response = client.newCall(request).execute()
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            return Result.failure(Exception(extractErrorMessage(body, response.code)))
        }
        return Result.success(parseAnthropicText(body))
    }

    private fun callOllama(
        baseUrl: String,
        model: String,
        systemInstruction: String,
        userText: String
    ): Result<String> {
        val cleanBase = baseUrl.trim().removeSuffix("/")
        val url = "$cleanBase/api/chat"
        val requestJson = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userText)
                })
            })
            put("stream", false)
        }
        val request = Request.Builder()
            .url(url)
            .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val response = client.newCall(request).execute()
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            return Result.failure(Exception("Ollama HTTP ${response.code}: $body"))
        }
        return Result.success(parseOllamaText(body))
    }

    // --- Helpers ---

    private fun parseGeminiText(jsonStr: String): String {
        val root = JSONObject(jsonStr)
        val candidates = root.optJSONArray("candidates")
        val candidate = candidates?.optJSONObject(0)
        val content = candidate?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        return parts?.optJSONObject(0)?.optString("text")?.trim().orEmpty()
    }

    private fun parseAnthropicText(jsonStr: String): String {
        val root = JSONObject(jsonStr)
        val content = root.optJSONArray("content")
        val first = content?.optJSONObject(0)
        return first?.optString("text")?.trim().orEmpty()
    }

    private fun parseOllamaText(jsonStr: String): String {
        val root = JSONObject(jsonStr)
        val msg = root.optJSONObject("message")
        if (msg != null) {
            return msg.optString("content").trim()
        }
        return root.optString("response").trim()
    }

    private fun extractErrorMessage(body: String, statusCode: Int): String {
        return try {
            val root = JSONObject(body)
            val errObj = root.optJSONObject("error")
            if (errObj != null) {
                errObj.optString("message").ifBlank { errObj.toString() }
            } else {
                root.optString("message").ifBlank { "HTTP $statusCode" }
            }
        } catch (_: Exception) {
            "HTTP $statusCode: $body"
        }
    }

    private fun extractJsonArrayString(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) clean = clean.removePrefix("```json")
        if (clean.startsWith("```")) clean = clean.removePrefix("```")
        if (clean.endsWith("```")) clean = clean.removeSuffix("```")
        clean = clean.trim()
        val startIdx = clean.indexOf('[')
        val endIdx = clean.lastIndexOf(']')
        if (startIdx != -1 && endIdx != -1 && endIdx > startIdx) {
            return clean.substring(startIdx, endIdx + 1)
        }
        return clean
    }
}
