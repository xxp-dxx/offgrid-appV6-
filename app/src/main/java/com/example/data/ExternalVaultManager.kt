package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class VaultBackupPayload(
    val username: String,
    val displayName: String,
    val createdAt: Long,
    val diaries: List<Diary>,
    val entries: List<DiaryEntry>,
    val settings: AppSettings,
    val dystopiaGame: DystopiaGame,
    val mediaBlobs: Map<String, String> = emptyMap()
)

data class ExternalSyncOutcome(
    val success: Boolean,
    val locationLabel: String,
    val mediaStoreUri: String? = null,
    val error: String? = null
)

object ExternalVaultManager {

    private const val VAULT_FORMAT = "OFFGRID_VAULT_V1"
    private const val VAULT_FOLDER_NAME = "OffgridVault"
    private const val KEYSTORE_ALIAS = "offgrid_local_session_wrap_key"
    private const val PREFS_NAME = "offgrid_vault_session_prefs"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun sanitizeUsername(raw: String): String {
        return raw.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
    }

    fun vaultFileName(username: String): String {
        return "${sanitizeUsername(username)}.offgridvault"
    }

    fun generateSalt(): ByteArray {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return salt
    }

    fun deriveAesKeyBytes(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun computeVerifier(keyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBytes)
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun verifyPassword(password: String, saltBase64: String, expectedVerifierBase64: String): ByteArray? {
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val keyBytes = deriveAesKeyBytes(password, salt)
            val actualVerifier = computeVerifier(keyBytes)
            if (MessageDigest.isEqual(actualVerifier.toByteArray(), expectedVerifierBase64.toByteArray())) {
                keyBytes
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    // --- Session Key Wrapping (survives app restarts locally, wiped on uninstall) ---

    fun cacheSessionKey(context: Context, username: String, keyBytes: ByteArray) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val wrapped = wrapWithKeystoreOrFallback(keyBytes)
            prefs.edit().putString("key_${sanitizeUsername(username)}", wrapped).apply()
        } catch (_: Exception) {
        }
    }

    fun getCachedSessionKey(context: Context, username: String): ByteArray? {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getString("key_${sanitizeUsername(username)}", null) ?: return null
            unwrapWithKeystoreOrFallback(stored)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCachedSessionKey(context: Context, username: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove("key_${sanitizeUsername(username)}").apply()
        } catch (_: Exception) {
        }
    }

    private fun getOrCreateKeystoreSecret(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            keyGen.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGen.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    private fun wrapWithKeystoreOrFallback(plainKey: ByteArray): String {
        val ksKey = getOrCreateKeystoreSecret()
        if (ksKey != null) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, ksKey)
            val iv = cipher.iv
            val enc = cipher.doFinal(plainKey)
            return "KS:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP)
        }
        return "RAW:" + Base64.encodeToString(plainKey, Base64.NO_WRAP)
    }

    private fun unwrapWithKeystoreOrFallback(stored: String): ByteArray? {
        return if (stored.startsWith("KS:")) {
            val parts = stored.removePrefix("KS:").split(":")
            if (parts.size != 2) return null
            val ksKey = getOrCreateKeystoreSecret() ?: return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val enc = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(128, iv))
            cipher.doFinal(enc)
        } else if (stored.startsWith("RAW:")) {
            Base64.decode(stored.removePrefix("RAW:"), Base64.NO_WRAP)
        } else {
            null
        }
    }

    // --- Vault Encryption & Serialization ---

    fun encryptVaultEnvelope(
        account: VaultAccount,
        keyBytes: ByteArray,
        payload: VaultBackupPayload
    ): String {
        val plainJson = serializePayload(payload)
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val envelope = JSONObject().apply {
            put("format", VAULT_FORMAT)
            put("username", account.username)
            put("displayName", account.displayName)
            put("salt", account.passwordSaltBase64)
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            put("updatedAt", System.currentTimeMillis())
            put("diaryCount", payload.diaries.size)
            put("entryCount", payload.entries.size)
        }
        return envelope.toString(2)
    }

    fun decryptVaultEnvelope(
        envelopeJson: String,
        password: String
    ): Pair<VaultBackupPayload, ByteArray>? {
        return try {
            val root = JSONObject(envelopeJson)
            if (root.optString("format") != VAULT_FORMAT) return null
            val saltBase64 = root.getString("salt")
            val ivBase64 = root.getString("iv")
            val cipherBase64 = root.getString("ciphertext")

            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(cipherBase64, Base64.NO_WRAP)

            val keyBytes = deriveAesKeyBytes(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            val decryptedBytes = cipher.doFinal(ciphertext)
            val payload = deserializePayload(String(decryptedBytes, Charsets.UTF_8))
            payload to keyBytes
        } catch (_: Exception) {
            null
        }
    }

    fun peekEnvelopeUsername(envelopeJson: String): String? {
        return try {
            val root = JSONObject(envelopeJson)
            if (root.optString("format") != VAULT_FORMAT) return null
            root.optString("username").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun serializePayload(payload: VaultBackupPayload): String {
        val root = JSONObject()
        root.put("account", JSONObject().apply {
            put("username", payload.username)
            put("displayName", payload.displayName)
            put("createdAt", payload.createdAt)
        })

        val dArr = JSONArray()
        payload.diaries.forEach { d ->
            dArr.put(JSONObject().apply {
                put("originalId", d.id)
                put("name", d.name)
                put("colorHex", d.colorHex)
                put("fontStyle", d.fontStyle)
                put("password", d.password ?: JSONObject.NULL)
                put("aiSummary", d.aiSummary ?: JSONObject.NULL)
                put("createdAt", d.createdAt)
            })
        }
        root.put("diaries", dArr)

        val eArr = JSONArray()
        payload.entries.forEach { e ->
            eArr.put(JSONObject().apply {
                put("diaryOriginalId", e.diaryId)
                put("date", e.date)
                put("title", e.title)
                put("content", e.content)
                put("isDraft", e.isDraft)
                put("lockUntilDate", e.lockUntilDate ?: JSONObject.NULL)
                put("mood", e.mood ?: JSONObject.NULL)
                put("tagsJson", e.tagsJson)
                put("attachmentsJson", e.attachmentsJson)
                put("sketchJson", e.sketchJson)
                put("updatedAt", e.updatedAt)
            })
        }
        root.put("entries", eArr)

        if (payload.mediaBlobs.isNotEmpty()) {
            val mediaObj = JSONObject()
            payload.mediaBlobs.forEach { (path, b64) ->
                mediaObj.put(path, b64)
            }
            root.put("mediaBlobs", mediaObj)
        }

        val s = payload.settings
        root.put("settings", JSONObject().apply {
            put("themeId", s.themeId)
            put("isPremiumUnlocked", s.isPremiumUnlocked)
            put("fontSizeSp", s.fontSizeSp)
            put("userLocation", s.userLocation)
            put("mosaicLightAngleDeg", s.mosaicLightAngleDeg.toDouble())
            put("biometricLockEnabled", s.biometricLockEnabled)
            put("backgroundSyncEnabled", s.backgroundSyncEnabled)
            put("earlyAccessNote", s.earlyAccessNote)
            put("aiProvider", s.aiProvider)
            put("geminiApiKey", s.geminiApiKey)
            put("geminiModel", s.geminiModel)
            put("anthropicApiKey", s.anthropicApiKey)
            put("anthropicModel", s.anthropicModel)
            put("ollamaBaseUrl", s.ollamaBaseUrl)
            put("ollamaModel", s.ollamaModel)
            put("dailyAiReflection", s.dailyAiReflection)
            put("dailyAiReflectionDate", s.dailyAiReflectionDate)
            put("dailyAiReflectionAuthor", s.dailyAiReflectionAuthor)
        })

        val g = payload.dystopiaGame
        root.put("dystopiaGame", JSONObject().apply {
            put("day", g.day)
            put("isGameOver", g.isGameOver)
            put("hasWon", g.hasWon)
            put("survivedDaysJson", g.survivedDaysJson)
            put("bannedWordsJson", g.bannedWordsJson)
            put("currentDirective", g.currentDirective)
            put("draftText", g.draftText)
            put("lastPlayedDate", g.lastPlayedDate)
        })

        return root.toString()
    }

    private fun deserializePayload(json: String): VaultBackupPayload {
        val root = JSONObject(json)
        val accObj = root.getJSONObject("account")
        val username = accObj.getString("username")
        val displayName = accObj.optString("displayName", username)
        val createdAt = accObj.optLong("createdAt", System.currentTimeMillis())

        val diaries = mutableListOf<Diary>()
        val dArr = root.optJSONArray("diaries") ?: JSONArray()
        for (i in 0 until dArr.length()) {
            val o = dArr.getJSONObject(i)
            diaries.add(
                Diary(
                    id = o.optLong("originalId", (i + 1).toLong()),
                    name = o.getString("name"),
                    colorHex = o.optString("colorHex", "#B5622A"),
                    fontStyle = o.optString("fontStyle", "Serif"),
                    password = o.optString("password").takeIf { !o.isNull("password") && it.isNotBlank() },
                    aiSummary = o.optString("aiSummary").takeIf { !o.isNull("aiSummary") && it.isNotBlank() },
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        val entries = mutableListOf<DiaryEntry>()
        val eArr = root.optJSONArray("entries") ?: JSONArray()
        for (i in 0 until eArr.length()) {
            val o = eArr.getJSONObject(i)
            entries.add(
                DiaryEntry(
                    diaryId = o.optLong("diaryOriginalId", 1L),
                    date = o.getString("date"),
                    title = o.optString("title", ""),
                    content = o.optString("content", ""),
                    isDraft = o.optBoolean("isDraft", false),
                    lockUntilDate = o.optString("lockUntilDate").takeIf { !o.isNull("lockUntilDate") && it.isNotBlank() },
                    mood = o.optString("mood").takeIf { !o.isNull("mood") && it.isNotBlank() },
                    tagsJson = o.optString("tagsJson", "[]"),
                    attachmentsJson = o.optString("attachmentsJson", "[]"),
                    sketchJson = o.optString("sketchJson", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val mediaMap = mutableMapOf<String, String>()
        root.optJSONObject("mediaBlobs")?.let { mediaObj ->
            val keys = mediaObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val b64 = mediaObj.optString(key)
                if (key.isNotBlank() && b64.isNotBlank()) {
                    mediaMap[key] = b64
                }
            }
        }

        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            AppSettings(
                themeId = sObj.optString("themeId", "LIQUID_GLASS"),
                isPremiumUnlocked = sObj.optBoolean("isPremiumUnlocked", false),
                fontSizeSp = sObj.optInt("fontSizeSp", 16),
                userLocation = sObj.optString("userLocation", ""),
                mosaicLightAngleDeg = sObj.optDouble("mosaicLightAngleDeg", 315.0).toFloat(),
                biometricLockEnabled = sObj.optBoolean("biometricLockEnabled", false),
                backgroundSyncEnabled = sObj.optBoolean("backgroundSyncEnabled", false),
                earlyAccessNote = sObj.optString("earlyAccessNote", AppSettings().earlyAccessNote),
                aiProvider = sObj.optString("aiProvider", "NONE").let { if (it.equals("GROQ", ignoreCase = true)) "NONE" else it },
                geminiApiKey = sObj.optString("geminiApiKey", ""),
                geminiModel = sObj.optString("geminiModel", ""),
                anthropicApiKey = sObj.optString("anthropicApiKey", ""),
                anthropicModel = sObj.optString("anthropicModel", ""),
                ollamaBaseUrl = sObj.optString("ollamaBaseUrl", "http://10.0.2.2:11434"),
                ollamaModel = sObj.optString("ollamaModel", ""),
                dailyAiReflection = sObj.optString("dailyAiReflection", ""),
                dailyAiReflectionDate = sObj.optString("dailyAiReflectionDate", ""),
                dailyAiReflectionAuthor = sObj.optString("dailyAiReflectionAuthor", "Pepper")
            )
        } else {
            AppSettings()
        }

        val gObj = root.optJSONObject("dystopiaGame")
        val game = if (gObj != null) {
            DystopiaGame(
                day = gObj.optInt("day", 1),
                isGameOver = gObj.optBoolean("isGameOver", false),
                hasWon = gObj.optBoolean("hasWon", false),
                survivedDaysJson = gObj.optString("survivedDaysJson", "[]"),
                bannedWordsJson = gObj.optString("bannedWordsJson", "[]"),
                currentDirective = gObj.optString("currentDirective", ""),
                draftText = gObj.optString("draftText", ""),
                lastPlayedDate = gObj.optString("lastPlayedDate", "")
            )
        } else {
            DystopiaGame()
        }

        return VaultBackupPayload(
            username = username,
            displayName = displayName,
            createdAt = createdAt,
            diaries = diaries,
            entries = entries,
            settings = settings,
            dystopiaGame = game,
            mediaBlobs = mediaMap
        )
    }

    // --- External Storage Persistence (Survives Uninstall!) ---

    fun writeVaultToExternalLocations(
        context: Context,
        account: VaultAccount,
        envelopeJson: String
    ): ExternalSyncOutcome {
        val fileName = vaultFileName(account.username)
        val locations = mutableListOf<String>()
        var updatedMediaStoreUri: String? = account.mediaStoreUri

        // 1. Write to SAF Folder if user linked one (works on ALL Android versions & survives reinstall cleanly)
        account.safFolderUri?.let { treeUriStr ->
            try {
                val treeUri = Uri.parse(treeUriStr)
                if (writeToSafTree(context, treeUri, fileName, envelopeJson)) {
                    locations.add("Linked Vault Folder")
                }
            } catch (_: Exception) {
            }
        }

        // 2. Write to shared Documents/OffgridVault/<username>.offgridvault via MediaStore (Android 10+ zero-permission!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val msResult = writeToMediaStoreDocuments(context, fileName, envelopeJson, account.mediaStoreUri)
            if (msResult != null) {
                updatedMediaStoreUri = msResult.toString()
                locations.add("Documents/$VAULT_FOLDER_NAME/$fileName")
            }
        }

        return if (locations.isNotEmpty()) {
            ExternalSyncOutcome(
                success = true,
                locationLabel = locations.joinToString(" + "),
                mediaStoreUri = updatedMediaStoreUri
            )
        } else {
            ExternalSyncOutcome(
                success = false,
                locationLabel = "No external vault location linked yet",
                mediaStoreUri = updatedMediaStoreUri,
                error = "Link a Vault Folder or export your .offgridvault file so backups persist outside the app."
            )
        }
    }

    private fun writeToMediaStoreDocuments(
        context: Context,
        fileName: String,
        content: String,
        existingUriString: String?
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val resolver = context.contentResolver

        // Try updating existing tracked URI first
        if (!existingUriString.isNullOrBlank()) {
            try {
                val existingUri = Uri.parse(existingUriString)
                resolver.openOutputStream(existingUri, "wt")?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                    return existingUri
                }
            } catch (_: Exception) {
                // Fall through to query / insert
            }
        }

        // Query MediaStore for an existing file owned by this app
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf(fileName, "%$VAULT_FOLDER_NAME%")

        try {
            resolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val uri = ContentUris.withAppendedId(collection, id)
                    try {
                        resolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                            out.flush()
                            return uri
                        }
                    } catch (_: Exception) {
                        // File might belong to an uninstalled version -> insert new file below
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Insert fresh MediaStore entry in Documents/OffgridVault/
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/$VAULT_FOLDER_NAME")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val insertedUri = resolver.insert(collection, values) ?: return null
            resolver.openOutputStream(insertedUri, "w")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(insertedUri, values, null, null)
            insertedUri
        } catch (_: Exception) {
            null
        }
    }

    private fun writeToSafTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        content: String
    ): Boolean {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        var targetDocUri: Uri? = null
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (idIdx >= 0 && nameIdx >= 0 && cursor.getString(nameIdx).equals(fileName, ignoreCase = true)) {
                    targetDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIdx))
                    break
                }
            }
        }

        if (targetDocUri == null) {
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            targetDocUri = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            )
        }

        val finalUri = targetDocUri ?: return false
        resolver.openOutputStream(finalUri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
            return true
        }
        return false
    }

    fun readVaultFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun findVaultInSafTree(context: Context, treeUri: Uri, username: String): String? {
        return try {
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val targetName = vaultFileName(username)

            resolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                var fallbackDocUri: Uri? = null
                while (cursor.moveToNext()) {
                    if (idIdx < 0 || nameIdx < 0) continue
                    val name = cursor.getString(nameIdx) ?: continue
                    val docId = cursor.getString(idIdx) ?: continue
                    if (name.equals(targetName, ignoreCase = true)) {
                        return readVaultFromUri(context, DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    }
                    if (name.startsWith(sanitizeUsername(username), ignoreCase = true) && name.endsWith(".offgridvault", ignoreCase = true)) {
                        fallbackDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
                fallbackDocUri?.let { readVaultFromUri(context, it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun findVaultInMediaStore(context: Context, username: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
            val sanitized = sanitizeUsername(username)
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val selectionArgs = arrayOf("$sanitized%.offgridvault", "%$VAULT_FOLDER_NAME%")

            resolver.query(collection, projection, selection, selectionArgs, "${MediaStore.MediaColumns.DATE_MODIFIED} DESC")?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val text = readVaultFromUri(context, uri)
                    if (!text.isNullOrBlank()) return text
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
