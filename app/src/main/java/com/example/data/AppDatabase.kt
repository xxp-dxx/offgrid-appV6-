package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN aiProvider TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN geminiModel TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN groqApiKey TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN groqModel TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN anthropicApiKey TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN anthropicModel TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN ollamaBaseUrl TEXT NOT NULL DEFAULT 'http://10.0.2.2:11434'")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN ollamaModel TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN dailyAiReflection TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN dailyAiReflectionDate TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN dailyAiReflectionAuthor TEXT NOT NULL DEFAULT 'Pepper'")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN earlyAccessNote TEXT NOT NULL DEFAULT 'Welcome to Offgrid! During our opening chapter, all premium features, custom covers, and liquid glass themes are completely free and unlocked for you to enjoy. In the future, a supporter tier may be introduced, but early adopters will always be cherished. Thank you for journaling with us.'")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vault_accounts` (
                `username` TEXT NOT NULL,
                `displayName` TEXT NOT NULL,
                `passwordSaltBase64` TEXT NOT NULL,
                `passwordVerifierBase64` TEXT NOT NULL,
                `safFolderUri` TEXT,
                `mediaStoreUri` TEXT,
                `lastSyncAt` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `isActive` INTEGER NOT NULL,
                PRIMARY KEY(`username`)
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN mosaicLightAngleDeg REAL NOT NULL DEFAULT 315.0")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE entries ADD COLUMN mood TEXT")
        db.execSQL("ALTER TABLE entries ADD COLUMN tagsJson TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE entries ADD COLUMN attachmentsJson TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE entries ADD COLUMN sketchJson TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN biometricLockEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN backgroundSyncEnabled INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(
    entities = [Diary::class, DiaryEntry::class, AppSettings::class, DystopiaGame::class, VaultAccount::class],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun diaryDao(): DiaryDao
    abstract fun entryDao(): EntryDao
    abstract fun settingsDao(): SettingsDao
    abstract fun dystopiaDao(): DystopiaDao
    abstract fun vaultAccountDao(): VaultAccountDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "offgrid_journal.db"
                ).addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .fallbackToDestructiveMigration().addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // No default diaries - user starts with a clean slate
                        CoroutineScope(Dispatchers.IO).launch {
                            val database = getDatabase(context)
                            database.settingsDao().saveSettings(
                                AppSettings(
                                    themeId = "LIQUID_GLASS",
                                    isPremiumUnlocked = false
                                )
                            )
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
