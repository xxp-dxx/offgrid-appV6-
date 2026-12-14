package com.example

import android.content.Context
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExternalVaultTest {

    @Test
    fun `password verification and aes-gcm vault round trip succeeds`() {
        val salt = ExternalVaultManager.generateSalt()
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val keyBytes = ExternalVaultManager.deriveAesKeyBytes("secret-diary-pass", salt)
        val verifier = ExternalVaultManager.computeVerifier(keyBytes)

        assertNotNull(ExternalVaultManager.verifyPassword("secret-diary-pass", saltB64, verifier))
        assertNull(ExternalVaultManager.verifyPassword("wrong-pass", saltB64, verifier))

        val account = VaultAccount(
            username = "ivan",
            displayName = "Ivan",
            passwordSaltBase64 = saltB64,
            passwordVerifierBase64 = verifier
        )

        val payload = VaultBackupPayload(
            username = "ivan",
            displayName = "Ivan",
            createdAt = 1700000000000L,
            diaries = listOf(
                Diary(id = 42L, name = "Midnight Notes", colorHex = "#2A5570", fontStyle = "Monospace", password = "pin99")
            ),
            entries = listOf(
                DiaryEntry(id = 99L, diaryId = 42L, date = "2026-11-14", title = "Day 1", content = "Real glassmorphism and external vault!", lockUntilDate = "2027-01-01")
            ),
            settings = AppSettings(themeId = "LIQUID_GLASS", earlyAccessNote = "Custom saved note"),
            dystopiaGame = DystopiaGame(day = 7)
        )

        val envelope = ExternalVaultManager.encryptVaultEnvelope(account, keyBytes, payload)

        // Wrong password must fail decryption
        assertNull(ExternalVaultManager.decryptVaultEnvelope(envelope, "wrong-pass"))

        // Correct password restores full payload
        val decryptedPair = ExternalVaultManager.decryptVaultEnvelope(envelope, "secret-diary-pass")
        assertNotNull(decryptedPair)
        val restored = decryptedPair!!.first
        assertEquals("ivan", restored.username)
        assertEquals(1, restored.diaries.size)
        assertEquals("Midnight Notes", restored.diaries[0].name)
        assertEquals("pin99", restored.diaries[0].password)
        assertEquals(1, restored.entries.size)
        assertEquals("Real glassmorphism and external vault!", restored.entries[0].content)
        assertEquals("2027-01-01", restored.entries[0].lockUntilDate)
        assertEquals("Custom saved note", restored.settings.earlyAccessNote)
        assertEquals(7, restored.dystopiaGame.day)
    }

    @Test
    fun `repository restoreVaultPayload remaps diary ids cleanly after simulated reinstall`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = OffgridRepository(db)

        val payload = VaultBackupPayload(
            username = "ivan",
            displayName = "Ivan",
            createdAt = 1700000000000L,
            diaries = listOf(
                Diary(id = 77L, name = "Restored Journal", colorHex = "#5A7A4A")
            ),
            entries = listOf(
                DiaryEntry(diaryId = 77L, date = "2026-11-14", title = "Survived Uninstall", content = "Restored seamlessly")
            ),
            settings = AppSettings(themeId = "LIQUID_FROST"),
            dystopiaGame = DystopiaGame(day = 4)
        )

        repo.restoreVaultPayload(payload, replaceExisting = true)

        val diaries = repo.allDiaries.first()
        val entries = repo.allEntries.first()
        assertEquals(1, diaries.size)
        assertEquals("Restored Journal", diaries[0].name)
        assertEquals(1, entries.size)
        assertEquals(diaries[0].id, entries[0].diaryId)
        assertEquals("Survived Uninstall", entries[0].title)
        assertEquals("LIQUID_FROST", repo.settings.first()?.themeId)
        assertEquals(4, repo.dystopiaGame.first()?.day)

        db.close()
    }
}
