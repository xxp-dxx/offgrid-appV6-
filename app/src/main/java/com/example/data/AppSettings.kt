package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val themeId: String = "LIQUID_GLASS",
    val isPremiumUnlocked: Boolean = false,
    val fontSizeSp: Int = 16,
    val masterPasswordHash: String? = null,
    val userLocation: String = "",
    val mosaicLightAngleDeg: Float = 315f,
    val quoteOfDayEnabled: Boolean = true,
    val existencePingOptIn: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val backgroundSyncEnabled: Boolean = false,
    // AI Provider Architecture (BYOK) - models are typed directly by the user
    val aiProvider: String = "NONE", // "NONE", "GEMINI", "ANTHROPIC", "OLLAMA"
    val geminiApiKey: String = "",
    val geminiModel: String = "",
    // Kept in entity schema solely for non-destructive Room compatibility on existing installs
    val groqApiKey: String = "",
    val groqModel: String = "",
    val anthropicApiKey: String = "",
    val anthropicModel: String = "",
    val ollamaBaseUrl: String = "http://10.0.2.2:11434",
    val ollamaModel: String = "",
    // Daily AI Reflection
    val dailyAiReflection: String = "",
    val dailyAiReflectionDate: String = "",
    val dailyAiReflectionAuthor: String = "Pepper",
    // About Offgrid & Premium Pass Note
    val earlyAccessNote: String = "Welcome to Offgrid! Core private journaling, encrypted vaults, Time Capsules, Flow State, and Pepper BYOK are free forever. Unlock Offgrid Premium via Google Play to access every handcrafted liquid-glass and heritage theme while supporting independent development."
) {
    val isByokConfigured: Boolean
        get() = when (aiProvider.uppercase()) {
            "GEMINI" -> geminiApiKey.isNotBlank()
            "ANTHROPIC" -> anthropicApiKey.isNotBlank()
            "OLLAMA" -> ollamaBaseUrl.isNotBlank()
            else -> false
        }

    val activeProviderLabel: String
        get() = when (aiProvider.uppercase()) {
            "GEMINI" -> "Gemini"
            "ANTHROPIC" -> "Claude"
            "OLLAMA" -> "Ollama (Local)"
            else -> "Not Configured"
        }

    val activeModelLabel: String
        get() = when (aiProvider.uppercase()) {
            "GEMINI" -> geminiModel
            "ANTHROPIC" -> anthropicModel
            "OLLAMA" -> ollamaModel
            else -> "None"
        }
}

@Entity(tableName = "dystopia_game")
data class DystopiaGame(
    @PrimaryKey val id: Int = 1,
    val day: Int = 1,
    val isGameOver: Boolean = false,
    val hasWon: Boolean = false,
    val survivedDaysJson: String = "[]",
    val bannedWordsJson: String = "[]",
    val currentDirective: String = "",
    val draftText: String = "",
    val lastPlayedDate: String = ""
)
