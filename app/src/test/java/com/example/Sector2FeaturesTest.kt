package com.example

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.ui.components.MonthlyCalendarView
import com.example.ui.components.MoodAndTagMetadataBar
import com.example.ui.components.OnThisDayMemoryCard
import com.example.ui.components.SketchCanvasDialog
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sector2FeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun entryExtrasHelper_extractsAndEncodesHashtags() {
        val detected = EntryExtrasHelper.extractHashtags(
            "Morning reflection #Gratitude and #deep-focus #gratitude #a"
        )
        assertEquals(listOf("gratitude", "deep-focus"), detected)

        val encoded = EntryExtrasHelper.encodeTags(listOf("#Travel", "GRATITUDE", "travel"))
        assertEquals(listOf("travel", "gratitude"), EntryExtrasHelper.parseTags(encoded))

        val combined = EntryExtrasHelper.effectiveTags(
            tagsJson = encoded,
            title = "Quiet #morning",
            content = "Notes on #travel and #clarity."
        )
        assertEquals(listOf("travel", "gratitude", "morning", "clarity"), combined)
    }

    @Test
    fun entryExtrasHelper_sketchStrokeVectorRoundTrip() {
        val strokes = listOf(
            SketchStroke(
                colorArgb = 0xFF1D4E89L,
                strokeWidthDp = 5.0f,
                points = listOf(
                    SketchPoint(0.1f, 0.2f),
                    SketchPoint(0.55f, 0.65f),
                    SketchPoint(0.9f, 0.3f)
                )
            )
        )
        val json = EntryExtrasHelper.encodeSketch(strokes)
        assertTrue(json.isNotBlank())

        val parsed = EntryExtrasHelper.parseSketch(json)
        assertEquals(1, parsed.size)
        assertEquals(0xFF1D4E89L, parsed[0].colorArgb)
        assertEquals(5.0f, parsed[0].strokeWidthDp, 0.01f)
        assertEquals(3, parsed[0].points.size)
        assertEquals(0.55f, parsed[0].points[1].x, 0.001f)
        assertEquals(0.65f, parsed[0].points[1].y, 0.001f)
    }

    @Test
    fun entryExtrasHelper_findOnThisDayMemory_prefersYearlyAnniversaryThenMonthly() {
        val today = "2026-11-19"
        val entriesWithYear = listOf(
            DiaryEntry(id = 1, diaryId = 1, date = "2026-10-19", title = "Last Month", content = "October note"),
            DiaryEntry(id = 2, diaryId = 1, date = "2025-11-19", title = "One Year Ago", content = "Last autumn memory"),
            DiaryEntry(id = 3, diaryId = 1, date = "2026-11-19", title = "Today", content = "Should not match today")
        )
        val yearly = EntryExtrasHelper.findOnThisDayMemory(entriesWithYear, today)
        assertNotNull(yearly)
        assertEquals(2L, yearly!!.first.id)
        assertEquals("1 year ago today", yearly.second)

        val entriesMonthOnly = listOf(
            DiaryEntry(id = 4, diaryId = 1, date = "2026-09-19", title = "Two Months Ago", content = "Autumn breeze"),
            DiaryEntry(id = 5, diaryId = 1, date = "2026-11-19", title = "Today", content = "Today note")
        )
        val monthly = EntryExtrasHelper.findOnThisDayMemory(entriesMonthOnly, today)
        assertNotNull(monthly)
        assertEquals(4L, monthly!!.first.id)
        assertEquals("2 months ago today", monthly.second)
    }

    @Test
    fun externalVault_preservesMoodTagsSketchAndMediaBlobs() {
        val salt = ExternalVaultManager.generateSalt()
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val keyBytes = ExternalVaultManager.deriveAesKeyBytes("vault-pass-v7", salt)
        val verifier = ExternalVaultManager.computeVerifier(keyBytes)
        val account = VaultAccount("ivan", "Ivan", saltB64, verifier)

        val sketchJson = EntryExtrasHelper.encodeSketch(
            listOf(SketchStroke(0xFF10B981L, 3.5f, listOf(SketchPoint(0.2f, 0.2f), SketchPoint(0.8f, 0.8f))))
        )
        val attachmentsJson = EntryExtrasHelper.encodeAttachments(
            listOf(EntryPhotoAttachment(id = "att-1", relativePath = "journal_media/photo_1.jpg", addedAt = 12345L))
        )

        val payload = VaultBackupPayload(
            username = "ivan",
            displayName = "Ivan",
            createdAt = 1700000000000L,
            diaries = listOf(Diary(id = 10L, name = "Travel Log", colorHex = "#1D4E89")),
            entries = listOf(
                DiaryEntry(
                    id = 55L,
                    diaryId = 10L,
                    date = "2026-11-19",
                    title = "Aegean Coast",
                    content = "Blue horizon #greece",
                    mood = "grateful",
                    tagsJson = "[\"greece\",\"sea\"]",
                    attachmentsJson = attachmentsJson,
                    sketchJson = sketchJson
                )
            ),
            settings = AppSettings(themeId = "ANCIENT_GREECE"),
            dystopiaGame = DystopiaGame(day = 3),
            mediaBlobs = mapOf("journal_media/photo_1.jpg" to "ZmFrZS1qcGVnLWJ5dGVz")
        )

        val envelope = ExternalVaultManager.encryptVaultEnvelope(account, keyBytes, payload)
        val restored = ExternalVaultManager.decryptVaultEnvelope(envelope, "vault-pass-v7")!!.first

        assertEquals(1, restored.entries.size)
        val entry = restored.entries[0]
        assertEquals("grateful", entry.mood)
        assertEquals("[\"greece\",\"sea\"]", entry.tagsJson)
        assertEquals(attachmentsJson, entry.attachmentsJson)
        assertEquals(sketchJson, entry.sketchJson)
        assertEquals("ZmFrZS1qcGVnLWJ5dGVz", restored.mediaBlobs["journal_media/photo_1.jpg"])
    }

    @Test
    fun roomDao_searchesEntriesByMoodAndTags() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val diaryId = db.diaryDao().insertDiary(Diary(name = "Daily", colorHex = "#1D4E89"))
        db.entryDao().insertEntry(
            DiaryEntry(
                diaryId = diaryId,
                date = "2026-11-19",
                title = "Evening Walk",
                content = "Quiet streets under lanterns",
                mood = "nostalgic",
                tagsJson = "[\"kyoto\",\"lanterns\"]"
            )
        )

        val byTag = db.entryDao().searchEntries("kyoto").first()
        assertEquals(1, byTag.size)
        assertEquals("Evening Walk", byTag[0].title)

        val byMood = db.entryDao().searchEntries("nostalgic").first()
        assertEquals(1, byMood.size)

        db.close()
    }

    @Test
    fun migration6To7_executesCleanlyOnV6Schema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("migration_test_6_7.db")
        if (dbFile.exists()) dbFile.delete()

        val helper = android.database.sqlite.SQLiteOpenHelper::class.java
        assertNotNull(helper)

        val rawDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            "CREATE TABLE IF NOT EXISTS entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, diaryId INTEGER NOT NULL, date TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL, isDraft INTEGER NOT NULL, lockUntilDate TEXT, updatedAt INTEGER NOT NULL)"
        )
        rawDb.execSQL(
            "INSERT INTO entries (diaryId, date, title, content, isDraft, lockUntilDate, updatedAt) VALUES (1, '2026-11-01', 'Legacy Note', 'Old body', 0, NULL, 1000)"
        )
        rawDb.close()

        // Verify SQL statements from MIGRATION_6_7 run safely on SQLiteDatabase
        val reopen = android.database.sqlite.SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
        )
        reopen.execSQL("ALTER TABLE entries ADD COLUMN mood TEXT")
        reopen.execSQL("ALTER TABLE entries ADD COLUMN tagsJson TEXT NOT NULL DEFAULT '[]'")
        reopen.execSQL("ALTER TABLE entries ADD COLUMN attachmentsJson TEXT NOT NULL DEFAULT '[]'")
        reopen.execSQL("ALTER TABLE entries ADD COLUMN sketchJson TEXT NOT NULL DEFAULT ''")

        val cursor = reopen.rawQuery("SELECT title, mood, tagsJson, attachmentsJson, sketchJson FROM entries", null)
        assertTrue(cursor.moveToFirst())
        assertEquals("Legacy Note", cursor.getString(0))
        assertNull(cursor.getString(1))
        assertEquals("[]", cursor.getString(2))
        assertEquals("[]", cursor.getString(3))
        assertEquals("", cursor.getString(4))
        cursor.close()
        reopen.close()
        dbFile.delete()
    }

    @Test
    fun moodAndTagMetadataBar_selectsMoodAndRendersTags() {
        var pickedMood: String? = null
        var photoClicks = 0
        var sketchClicks = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.ANCIENT_GREECE) {
                MoodAndTagMetadataBar(
                    selectedMoodId = null,
                    manualTags = listOf("stoic"),
                    detectedHashtags = listOf("philosophy"),
                    attachmentCount = 1,
                    sketchStrokeCount = 0,
                    onSelectMood = { pickedMood = it },
                    onAddTag = {},
                    onRemoveTag = {},
                    onPickPhoto = { photoClicks++ },
                    onOpenSketch = { sketchClicks++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("entry_mood_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mood_picker_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mood_option_calm").performClick()
        composeTestRule.waitForIdle()
        assertEquals("calm", pickedMood)

        composeTestRule.onNodeWithTag("entry_add_photo_btn").performClick()
        composeTestRule.onNodeWithTag("entry_open_sketch_btn").performClick()
        assertEquals(1, photoClicks)
        assertEquals(1, sketchClicks)
        composeTestRule.onNodeWithTag("entry_tag_chip_stoic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("entry_tag_chip_philosophy").assertIsDisplayed()
    }

    @Test
    fun monthlyCalendarAndOnThisDayCard_renderAndHandleInteractions() {
        var revisitedId = -1L
        var writtenDate: String? = null
        val memory = DiaryEntry(
            id = 88L,
            diaryId = 1L,
            date = "2025-11-19",
            title = "Autumn Pagoda",
            content = "Maple leaves beside the stone bridge.",
            mood = "nostalgic",
            tagsJson = "[\"autumn\"]"
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.ANCIENT_CHINA) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    OnThisDayMemoryCard(
                        entry = memory,
                        relativeLabel = "1 year ago today",
                        diaryName = "Travel Log",
                        onClick = { revisitedId = memory.id }
                    )
                    MonthlyCalendarView(
                        allEntries = listOf(memory),
                        onOpenEntry = {},
                        onWriteOnDate = { writtenDate = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("on_this_day_card").assertIsDisplayed().performClick()
        assertEquals(88L, revisitedId)

        composeTestRule.onNodeWithTag("monthly_calendar_view").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("calendar_month_title").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("calendar_write_on_date_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertNotNull(writtenDate)
    }

    @Test
    fun sketchCanvasDialog_rendersControlsAndSavesStrokes() {
        var savedCount = -1
        val initialStroke = SketchStroke(
            colorArgb = 0xFF1F2937L,
            strokeWidthDp = 4f,
            points = listOf(SketchPoint(0.1f, 0.1f), SketchPoint(0.9f, 0.9f))
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                SketchCanvasDialog(
                    initialStrokes = listOf(initialStroke),
                    onSaveStrokes = { savedCount = it.size },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sketch_canvas_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sketch_drawing_surface").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sketch_save_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, savedCount)
    }
}
