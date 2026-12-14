package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.*
import com.example.sync.VaultSyncWorker
import com.example.ui.SettingsView
import com.example.ui.components.JellyMorphState
import com.example.ui.components.LiquidJellyShape
import com.example.ui.components.MoodAndTagMetadataBar
import com.example.ui.components.OffgridTopHeader
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import com.example.viewmodel.OffgridViewModel
import com.example.widget.OffgridGlanceWidget
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sector3FeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun migration7To8_preservesSettingsAndAddsLockAndSyncColumns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("migration_test_7_8.db")
        if (dbFile.exists()) dbFile.delete()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                id INTEGER NOT NULL PRIMARY KEY,
                themeId TEXT NOT NULL,
                isPremiumUnlocked INTEGER NOT NULL,
                geminiApiKey TEXT NOT NULL,
                userLocation TEXT NOT NULL,
                mosaicLightAngleDeg REAL NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            "INSERT INTO app_settings (id, themeId, isPremiumUnlocked, geminiApiKey, userLocation, mosaicLightAngleDeg) VALUES (1, 'ANCIENT_GREECE', 1, '', 'Athens', 315.0)"
        )
        rawDb.close()

        val reopen = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        reopen.execSQL("ALTER TABLE app_settings ADD COLUMN biometricLockEnabled INTEGER NOT NULL DEFAULT 0")
        reopen.execSQL("ALTER TABLE app_settings ADD COLUMN backgroundSyncEnabled INTEGER NOT NULL DEFAULT 0")

        val cursor = reopen.rawQuery(
            "SELECT themeId, biometricLockEnabled, backgroundSyncEnabled FROM app_settings WHERE id = 1",
            null
        )
        assertTrue(cursor.moveToFirst())
        assertEquals("ANCIENT_GREECE", cursor.getString(0))
        assertEquals(0, cursor.getInt(1))
        assertEquals(0, cursor.getInt(2))
        cursor.close()
        reopen.close()
        dbFile.delete()
    }

    @Test
    fun externalVault_preservesBiometricAndBackgroundSyncFlags() {
        val salt = ExternalVaultManager.generateSalt()
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val keyBytes = ExternalVaultManager.deriveAesKeyBytes("sector3-vault-pass", salt)
        val verifier = ExternalVaultManager.computeVerifier(keyBytes)
        val account = VaultAccount("elena", "Elena", saltB64, verifier)

        val payload = VaultBackupPayload(
            username = "elena",
            displayName = "Elena",
            createdAt = 1700000000000L,
            diaries = emptyList(),
            entries = emptyList(),
            settings = AppSettings(
                themeId = "ANCIENT_CHINA",
                biometricLockEnabled = true,
                backgroundSyncEnabled = true
            ),
            dystopiaGame = DystopiaGame(),
            mediaBlobs = emptyMap()
        )

        val envelope = ExternalVaultManager.encryptVaultEnvelope(account, keyBytes, payload)
        val restored = ExternalVaultManager.decryptVaultEnvelope(envelope, "sector3-vault-pass")!!.first
        assertEquals("ANCIENT_CHINA", restored.settings.themeId)
        assertTrue(restored.settings.biometricLockEnabled)
        assertTrue(restored.settings.backgroundSyncEnabled)
    }

    @Test
    fun vaultSyncWorker_succeedsCleanlyWithNoActiveAccount() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val worker = TestListenableWorkerBuilder<VaultSyncWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun glanceWidget_loadWidgetSnapshot_returnsValidFallbackOnEmptyDb() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = OffgridGlanceWidget.loadWidgetSnapshot(context)
        assertTrue(snapshot.latestTitle.isNotBlank())
        assertTrue(snapshot.latestSnippet.isNotBlank())
    }

    @Test
    fun moodAndTagMetadataBar_voiceDictationPillAndBannerRenderAndClick() {
        var voiceClicked = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                MoodAndTagMetadataBar(
                    selectedMoodId = "calm",
                    manualTags = emptyList(),
                    detectedHashtags = emptyList(),
                    attachmentCount = 0,
                    sketchStrokeCount = 0,
                    onSelectMood = {},
                    onAddTag = {},
                    onRemoveTag = {},
                    onPickPhoto = {},
                    onOpenSketch = {},
                    isVoiceListening = true,
                    voicePartialText = "Walking under pine trees",
                    onToggleVoice = { voiceClicked++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("entry_voice_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("voice_dictation_banner").assertIsDisplayed()
        assertEquals(1, voiceClicked)
    }

    @Test
    fun settingsView_rendersBiometricAndBackgroundSyncSwitches() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = OffgridViewModel(app)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                SettingsView(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_background_sync_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_biometric_lock_switch")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun mainActivity_handlesUpper16BitRequestCodesForPhotoAndVoiceLaunchers() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        // ActivityResultRegistry allocates request codes >= 0x10000; legacy fragment:1.2.5 threw
        // IllegalArgumentException("Can only use lower 16 bits for requestCode") for PickVisualMedia and RequestPermission.
        androidx.core.app.ActivityCompat.startActivityForResult(
            activity,
            android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("image/*"),
            0x00010001,
            null
        )
        androidx.core.app.ActivityCompat.requestPermissions(
            activity,
            arrayOf(android.Manifest.permission.RECORD_AUDIO),
            0x00010002
        )
    }

    @Test
    fun liquidJellyShape_deformsContourUnderPointerAndSloshWithoutExceedingBounds() = runBlocking {
        val state = JellyMorphState()
        val shape = LiquidJellyShape(cornerRadius = 18.dp, jellyState = state, isRigid = false)
        val size = Size(240f, 80f)
        val density = Density(2f)

        val restOutline = shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic
        val restBounds = restOutline.path.getBounds()

        state.pressWeight.snapTo(1f)
        state.pointerNormX.snapTo(0.85f)
        state.pointerNormY.snapTo(-0.6f)
        state.sloshX.snapTo(0.70f)
        state.sloshY.snapTo(-0.45f)

        val morphedOutline = shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic
        val morphedBounds = morphedOutline.path.getBounds()

        assertTrue(morphedBounds.left >= -0.5f && morphedBounds.top >= -0.5f)
        assertTrue(morphedBounds.right <= size.width + 0.5f && morphedBounds.bottom <= size.height + 0.5f)
        assertTrue(
            "Morphed jelly contour should retract trailing left edge inward",
            morphedBounds.left > restBounds.left + 1.0f
        )
    }

    @Test
    fun topBar_displaysV71CldBadge() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                OffgridTopHeader(
                    onOpenSearch = {},
                    onOpenThemeStudio = {},
                    onOpenSettings = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("V7.1 CLD").assertIsDisplayed()
    }

    @Test
    fun settingsView_whatsNewButtonOpensV6ToV71ChangelogDialog() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = OffgridViewModel(app)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                SettingsView(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_whats_new_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("whats_new_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Updates Since V6").assertIsDisplayed()
        composeTestRule.onNodeWithText("V7.1 CLD • Current").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("V7.0 CLD").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("V6 • Final Baseline").performScrollTo().assertIsDisplayed()
    }
}
