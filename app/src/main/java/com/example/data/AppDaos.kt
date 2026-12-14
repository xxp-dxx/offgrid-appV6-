package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diaries ORDER BY createdAt ASC")
    fun getAllDiaries(): Flow<List<Diary>>

    @Query("SELECT * FROM diaries WHERE id = :id LIMIT 1")
    suspend fun getDiaryById(id: Long): Diary?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiary(diary: Diary): Long

    @Update
    suspend fun updateDiary(diary: Diary)

    @Delete
    suspend fun deleteDiary(diary: Diary)

    @Query("DELETE FROM diaries")
    suspend fun clearAllDiaries()
}

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE diaryId = :diaryId ORDER BY date DESC, id DESC")
    fun getEntriesForDiary(diaryId: Long): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM entries ORDER BY date DESC, id DESC")
    fun getAllEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM entries WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' OR tagsJson LIKE '%' || :query || '%' OR IFNULL(mood, '') LIKE '%' || :query || '%' ORDER BY date DESC")
    fun searchEntries(query: String): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM entries WHERE diaryId = :diaryId AND date = :date LIMIT 1")
    suspend fun getEntryByDate(diaryId: Long, date: String): DiaryEntry?

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Long): DiaryEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: DiaryEntry): Long

    @Update
    suspend fun updateEntry(entry: DiaryEntry)

    @Delete
    suspend fun deleteEntry(entry: DiaryEntry)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteEntryById(id: Long)

    @Query("DELETE FROM entries")
    suspend fun clearAllEntries()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getSettings(): Flow<AppSettings?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettings)
}

@Dao
interface DystopiaDao {
    @Query("SELECT * FROM dystopia_game WHERE id = 1 LIMIT 1")
    fun getGameState(): Flow<DystopiaGame?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGameState(game: DystopiaGame)
}

@Dao
interface VaultAccountDao {
    @Query("SELECT * FROM vault_accounts ORDER BY createdAt ASC")
    fun getAllAccounts(): Flow<List<VaultAccount>>

    @Query("SELECT * FROM vault_accounts WHERE isActive = 1 LIMIT 1")
    fun getActiveAccount(): Flow<VaultAccount?>

    @Query("SELECT * FROM vault_accounts WHERE username = :username LIMIT 1")
    suspend fun getAccountByUsername(username: String): VaultAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: VaultAccount)

    @Query("UPDATE vault_accounts SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE vault_accounts SET isActive = 1 WHERE username = :username")
    suspend fun setActive(username: String)
}
