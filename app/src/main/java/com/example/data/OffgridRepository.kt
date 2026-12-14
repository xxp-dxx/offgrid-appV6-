package com.example.data

import kotlinx.coroutines.flow.Flow

class OffgridRepository(private val db: AppDatabase) {
    val allDiaries: Flow<List<Diary>> = db.diaryDao().getAllDiaries()
    val allEntries: Flow<List<DiaryEntry>> = db.entryDao().getAllEntries()
    val settings: Flow<AppSettings?> = db.settingsDao().getSettings()
    val dystopiaGame: Flow<DystopiaGame?> = db.dystopiaDao().getGameState()
    val allAccounts: Flow<List<VaultAccount>> = db.vaultAccountDao().getAllAccounts()
    val activeAccount: Flow<VaultAccount?> = db.vaultAccountDao().getActiveAccount()

    fun getEntriesForDiary(diaryId: Long): Flow<List<DiaryEntry>> {
        return db.entryDao().getEntriesForDiary(diaryId)
    }

    fun searchEntries(query: String): Flow<List<DiaryEntry>> {
        return db.entryDao().searchEntries(query)
    }

    suspend fun getDiary(id: Long): Diary? = db.diaryDao().getDiaryById(id)
    suspend fun insertDiary(diary: Diary): Long = db.diaryDao().insertDiary(diary)
    suspend fun updateDiary(diary: Diary) = db.diaryDao().updateDiary(diary)
    suspend fun deleteDiary(diary: Diary) = db.diaryDao().deleteDiary(diary)

    suspend fun getEntryById(id: Long): DiaryEntry? = db.entryDao().getEntryById(id)
    suspend fun getEntryByDate(diaryId: Long, date: String): DiaryEntry? = db.entryDao().getEntryByDate(diaryId, date)
    suspend fun insertEntry(entry: DiaryEntry): Long = db.entryDao().insertEntry(entry)
    suspend fun updateEntry(entry: DiaryEntry) = db.entryDao().updateEntry(entry)
    suspend fun deleteEntry(entry: DiaryEntry) = db.entryDao().deleteEntry(entry)
    suspend fun deleteEntryById(id: Long) = db.entryDao().deleteEntryById(id)

    suspend fun saveSettings(settings: AppSettings) = db.settingsDao().saveSettings(settings)
    suspend fun saveDystopiaGame(game: DystopiaGame) = db.dystopiaDao().saveGameState(game)

    suspend fun getAccountByUsername(username: String): VaultAccount? =
        db.vaultAccountDao().getAccountByUsername(username)

    suspend fun upsertAccount(account: VaultAccount) = db.vaultAccountDao().upsertAccount(account)

    suspend fun setActiveAccount(username: String) {
        db.vaultAccountDao().deactivateAll()
        db.vaultAccountDao().setActive(username)
    }

    suspend fun logoutActiveAccount(clearLocalJournals: Boolean) {
        db.vaultAccountDao().deactivateAll()
        if (clearLocalJournals) {
            db.entryDao().clearAllEntries()
            db.diaryDao().clearAllDiaries()
        }
    }

    suspend fun restoreVaultPayload(payload: VaultBackupPayload, replaceExisting: Boolean = true) {
        if (replaceExisting) {
            db.entryDao().clearAllEntries()
            db.diaryDao().clearAllDiaries()
        }

        val idMap = mutableMapOf<Long, Long>()
        for (d in payload.diaries) {
            val newId = db.diaryDao().insertDiary(
                d.copy(id = 0)
            )
            idMap[d.id] = newId
        }

        val fallbackDiaryId = idMap.values.firstOrNull()
        for (e in payload.entries) {
            val mappedDiaryId = idMap[e.diaryId] ?: fallbackDiaryId ?: continue
            db.entryDao().insertEntry(
                e.copy(id = 0, diaryId = mappedDiaryId)
            )
        }

        db.settingsDao().saveSettings(payload.settings.copy(id = 1))
        db.dystopiaDao().saveGameState(payload.dystopiaGame.copy(id = 1))
    }
}
