package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.theme.OffgridThemeSpec
import com.example.ui.theme.OffgridThemes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.billing.PlayBillingManager
import com.example.billing.PlayBillingUiState
import com.example.sync.VaultSyncScheduler
import com.example.widget.OffgridGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AppScreen {
    LIBRARY,
    EDITOR,
    FLOW_STATE,
    DYSTOPIA,
    SETTINGS,
    ACCOUNT
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class CoachingFeedback(
    val type: String, // "spelling", "grammar", "style", "insight"
    val original: String,
    val suggestion: String,
    val explanation: String
)

data class HeatmapDay(
    val date: String,
    val wordCount: Int,
    val level: Int, // 0 = empty, 1 = 1-50, 2 = 51-150, 3 = 151-350, 4 = 350+
    val isFuture: Boolean = false,
    val isToday: Boolean = false
)

class OffgridViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OffgridRepository(AppDatabase.getDatabase(application))

    private val playBillingManager = PlayBillingManager(application) { owned, authoritativeFromPlay ->
        syncPremiumEntitlement(owned, authoritativeFromPlay)
    }
    val billingUiState: StateFlow<PlayBillingUiState> = playBillingManager.uiState

    // Navigation
    private val _currentScreen = MutableStateFlow(AppScreen.LIBRARY)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    // Offline Account & External Vault
    val activeAccount: StateFlow<VaultAccount?> = repository.activeAccount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allAccounts: StateFlow<List<VaultAccount>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _vaultSyncStatus = MutableStateFlow("Not signed in")
    val vaultSyncStatus: StateFlow<String> = _vaultSyncStatus.asStateFlow()

    private val _vaultBusy = MutableStateFlow(false)
    val vaultBusy: StateFlow<Boolean> = _vaultBusy.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val _vaultInfoMessage = MutableStateFlow<String?>(null)
    val vaultInfoMessage: StateFlow<String?> = _vaultInfoMessage.asStateFlow()

    private val _needsExternalFilePickerForRestore = MutableStateFlow(false)
    val needsExternalFilePickerForRestore: StateFlow<Boolean> = _needsExternalFilePickerForRestore.asStateFlow()

    // Biometric App Lock
    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()
    private var initialBiometricCheckDone = false

    private var vaultSyncJob: Job? = null

    // Diaries
    val diaries: StateFlow<List<Diary>> = repository.allDiaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDiary = MutableStateFlow<Diary?>(null)
    val selectedDiary: StateFlow<Diary?> = _selectedDiary.asStateFlow()

    // Entries
    val allEntries: StateFlow<List<DiaryEntry>> = repository.allEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _diaryEntries = MutableStateFlow<List<DiaryEntry>>(emptyList())
    val diaryEntries: StateFlow<List<DiaryEntry>> = _diaryEntries.asStateFlow()

    private val _selectedEntry = MutableStateFlow<DiaryEntry?>(null)
    val selectedEntry: StateFlow<DiaryEntry?> = _selectedEntry.asStateFlow()

    // Editor fields
    private val _entryTitle = MutableStateFlow("")
    val entryTitle: StateFlow<String> = _entryTitle.asStateFlow()

    private val _entryContent = MutableStateFlow("")
    val entryContent: StateFlow<String> = _entryContent.asStateFlow()

    private val _entryDate = MutableStateFlow(todayFormatted())
    val entryDate: StateFlow<String> = _entryDate.asStateFlow()

    private val _lockUntilDate = MutableStateFlow<String?>(null)
    val lockUntilDate: StateFlow<String?> = _lockUntilDate.asStateFlow()

    private val _entryMood = MutableStateFlow<String?>(null)
    val entryMood: StateFlow<String?> = _entryMood.asStateFlow()

    private val _entryTags = MutableStateFlow<List<String>>(emptyList())
    val entryTags: StateFlow<List<String>> = _entryTags.asStateFlow()

    private val _entryAttachments = MutableStateFlow<List<EntryPhotoAttachment>>(emptyList())
    val entryAttachments: StateFlow<List<EntryPhotoAttachment>> = _entryAttachments.asStateFlow()

    private val _entrySketchStrokes = MutableStateFlow<List<SketchStroke>>(emptyList())
    val entrySketchStrokes: StateFlow<List<SketchStroke>> = _entrySketchStrokes.asStateFlow()

    private val _saveStatus = MutableStateFlow("")
    val saveStatus: StateFlow<String> = _saveStatus.asStateFlow()

    // Search & Tag Filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<DiaryEntry>>(emptyList())
    val searchResults: StateFlow<List<DiaryEntry>> = _searchResults.asStateFlow()

    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter: StateFlow<String?> = _selectedTagFilter.asStateFlow()

    // Settings & Theme
    val appSettings: StateFlow<AppSettings> = repository.settings
        .map { it ?: AppSettings() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _previewTheme = MutableStateFlow<OffgridThemeSpec?>(null)
    val previewTheme: StateFlow<OffgridThemeSpec?> = _previewTheme.asStateFlow()

    private val _previewSecondsRemaining = MutableStateFlow(0)
    val previewSecondsRemaining: StateFlow<Int> = _previewSecondsRemaining.asStateFlow()

    private val minuteTicker: Flow<Long> = flow {
        emit(System.currentTimeMillis())
        while (true) {
            delay(60_000L)
            emit(System.currentTimeMillis())
        }
    }

    val solarState: StateFlow<SolarLightState> = combine(
        appSettings,
        allEntries,
        minuteTicker
    ) { settings, entries, _ ->
        val rawLocation = settings.userLocation.trim().ifBlank {
            SolarLocationEngine.detectLocationFromEntries(entries)
        }
        SolarLocationEngine.computeSolarState(rawLocation)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SolarLocationEngine.computeSolarState("")
    )

    val currentTheme: StateFlow<OffgridThemeSpec> = combine(
        appSettings,
        previewTheme,
        solarState
    ) { settings, preview, solar ->
        val effective = preview ?: OffgridThemes.getThemeById(settings.themeId, isNightForMosaic = solar.isNight)
        if (effective.isMosaic) {
            OffgridThemes.getThemeById(effective.id, isNightForMosaic = solar.isNight)
        } else {
            effective
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OffgridThemes.LIQUID_GLASS)

    // Dialogs & Sidebar
    var showNewDiaryDialog = MutableStateFlow(false)
    var showTimeCapsuleDialog = MutableStateFlow(false)
    var showThemeStudioDialog = MutableStateFlow(false)
    var showByokDialog = MutableStateFlow(false)
    var showMonthlyZineDialog = MutableStateFlow(false)
    var showJsonImportDialog = MutableStateFlow(false)
    var isEntriesDrawerOpen = MutableStateFlow(false)
    var lockedDiaryToUnlock = MutableStateFlow<Diary?>(null)

    // Daily Reflection State
    private val _isGeneratingDailyReflection = MutableStateFlow(false)
    val isGeneratingDailyReflection: StateFlow<Boolean> = _isGeneratingDailyReflection.asStateFlow()

    // Pepper AI
    private val _pepperOpen = MutableStateFlow(false)
    val pepperOpen: StateFlow<Boolean> = _pepperOpen.asStateFlow()

    private val _pepperMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                isUser = false,
                text = "Greetings. I am Pepper, your private journal companion.\n\nI can read your current thoughts and reflect with you, or review your prose for flow, clarity, and grammar."
            )
        )
    )
    val pepperMessages: StateFlow<List<ChatMessage>> = _pepperMessages.asStateFlow()

    private val _pepperCoaching = MutableStateFlow<List<CoachingFeedback>>(emptyList())
    val pepperCoaching: StateFlow<List<CoachingFeedback>> = _pepperCoaching.asStateFlow()

    private val _isPepperThinking = MutableStateFlow(false)
    val isPepperThinking: StateFlow<Boolean> = _isPepperThinking.asStateFlow()

    // Dystopia Game
    val dystopiaGame: StateFlow<DystopiaGame> = repository.dystopiaGame
        .map { it ?: DystopiaGame() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DystopiaGame())

    private val _dystopiaDraft = MutableStateFlow("")
    val dystopiaDraft: StateFlow<String> = _dystopiaDraft.asStateFlow()

    private val _dystopiaStatus = MutableStateFlow("AWAITING ENTRY")
    val dystopiaStatus: StateFlow<String> = _dystopiaStatus.asStateFlow()

    private val _isDystopiaScanning = MutableStateFlow(false)
    val isDystopiaScanning: StateFlow<Boolean> = _isDystopiaScanning.asStateFlow()

    private val _dystopiaScanMessage = MutableStateFlow("")
    val dystopiaScanMessage: StateFlow<String> = _dystopiaScanMessage.asStateFlow()

    // Daily quote
    val quoteOfTheDay: String = getDailyQuote()

    private var previewJob: Job? = null
    private var autosaveJob: Job? = null

    init {
        // Observe entries when selected diary changes
        viewModelScope.launch {
            _selectedDiary.collectLatest { diary ->
                if (diary != null) {
                    repository.getEntriesForDiary(diary.id).collectLatest { entries ->
                        _diaryEntries.value = entries
                    }
                } else {
                    _diaryEntries.value = emptyList()
                }
            }
        }

        // Search query observer
        viewModelScope.launch {
            _searchQuery.debounce(250).collectLatest { query ->
                if (query.isBlank()) {
                    _searchResults.value = emptyList()
                } else {
                    repository.searchEntries(query.trim()).collectLatest { results ->
                        _searchResults.value = results
                    }
                }
            }
        }

        // Daily AI reflection auto-trigger on new day if BYOK connected
        viewModelScope.launch {
            appSettings.collectLatest { settings ->
                if (settings.isByokConfigured &&
                    (settings.dailyAiReflectionDate != todayFormatted() || settings.dailyAiReflection.isBlank())
                ) {
                    refreshDailyAiReflection(force = false)
                }
            }
        }

        // Clean up any lingering default sample diaries from older runs
        viewModelScope.launch {
            val initialDiaries = repository.allDiaries.first()
            initialDiaries.forEach { diary ->
                if (diary.name == "Personal Journal" || diary.name == "Night Reflections") {
                    val entries = repository.getEntriesForDiary(diary.id).first()
                    if (entries.isEmpty() || entries.all { it.title == "A Quiet Space for Your Thoughts" }) {
                        repository.deleteDiary(diary)
                    }
                }
            }
        }

        // Lock app on cold start if Biometric Lock is enabled, and ensure background sync schedule is active
        viewModelScope.launch {
            val initialSettings = repository.settings.first()
            if (!initialBiometricCheckDone) {
                initialBiometricCheckDone = true
                if (initialSettings?.biometricLockEnabled == true) {
                    _isAppLocked.value = true
                }
            }
            if (initialSettings?.backgroundSyncEnabled == true) {
                VaultSyncScheduler.schedulePeriodicSync(getApplication())
            }
        }

        // Update vault status label when active account changes
        viewModelScope.launch {
            activeAccount.collectLatest { acc ->
                _vaultSyncStatus.value = if (acc == null) {
                    "Local device only (No vault account)"
                } else if (acc.lastSyncAt > 0L) {
                    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(acc.lastSyncAt))
                    if (acc.safFolderUri != null) "Synced to Vault Folder • $fmt"
                    else "Saved in Documents/OffgridVault • $fmt"
                } else {
                    "Ready to sync"
                }
            }
        }

        // Connect to Google Play Billing on startup to fetch live product pricing & verify owned purchases
        playBillingManager.startConnection()
    }

    // --- NAVIGATION ---
    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    private var pendingUnlockDate: String? = null

    fun openDiary(diary: Diary) {
        pendingUnlockDate = null
        if (diary.password != null) {
            lockedDiaryToUnlock.value = diary
        } else {
            selectDiaryAndLoadToday(diary)
        }
    }

    fun openDiaryOnDate(diary: Diary, date: String) {
        if (diary.password != null) {
            pendingUnlockDate = date
            lockedDiaryToUnlock.value = diary
        } else {
            pendingUnlockDate = null
            selectDiaryAndLoadDate(diary, date)
        }
    }

    fun unlockDiaryWithPassword(entered: String): Boolean {
        val target = lockedDiaryToUnlock.value ?: return false
        if (target.password == entered.trim()) {
            lockedDiaryToUnlock.value = null
            val targetDate = pendingUnlockDate
            pendingUnlockDate = null
            if (targetDate != null) {
                selectDiaryAndLoadDate(target, targetDate)
            } else {
                selectDiaryAndLoadToday(target)
            }
            return true
        }
        return false
    }

    private fun selectDiaryAndLoadToday(diary: Diary) {
        selectDiaryAndLoadDate(diary, todayFormatted())
    }

    private fun selectDiaryAndLoadDate(diary: Diary, date: String) {
        _selectedDiary.value = diary
        viewModelScope.launch {
            val existingForDate = repository.getEntryByDate(diary.id, date)
            if (existingForDate != null) {
                loadEntry(existingForDate)
            } else {
                createNewEntryForDate(diary.id, date)
            }
            navigateTo(AppScreen.EDITOR)
        }
    }

    fun createNewEntryForToday(diaryId: Long? = _selectedDiary.value?.id) {
        createNewEntryForDate(diaryId, todayFormatted())
    }

    fun createNewEntryForDate(diaryId: Long? = _selectedDiary.value?.id, date: String = todayFormatted()) {
        if (diaryId == null) return
        _selectedEntry.value = null
        _entryTitle.value = ""
        _entryContent.value = ""
        _entryDate.value = date
        _lockUntilDate.value = null
        _entryMood.value = null
        _entryTags.value = emptyList()
        _entryAttachments.value = emptyList()
        _entrySketchStrokes.value = emptyList()
        _saveStatus.value = "Draft"
    }

    fun loadEntry(entry: DiaryEntry) {
        _selectedEntry.value = entry
        _entryTitle.value = entry.title
        _entryContent.value = entry.content
        _entryDate.value = entry.date
        _lockUntilDate.value = entry.lockUntilDate
        _entryMood.value = entry.mood
        _entryTags.value = EntryExtrasHelper.parseTags(entry.tagsJson)
        _entryAttachments.value = EntryExtrasHelper.parseAttachments(entry.attachmentsJson)
        _entrySketchStrokes.value = EntryExtrasHelper.parseSketch(entry.sketchJson)
        _saveStatus.value = "Saved ✓"
    }

    // --- EDITOR ACTIONS ---
    fun updateTitle(newTitle: String) {
        _entryTitle.value = newTitle
        triggerAutosave()
    }

    fun updateContent(newContent: String) {
        _entryContent.value = newContent
        triggerAutosave()
    }

    fun updateDate(newDate: String) {
        _entryDate.value = newDate
        triggerAutosave()
    }

    fun setTimeCapsule(unlockDate: String?) {
        _lockUntilDate.value = unlockDate
        triggerAutosave()
    }

    fun updateMood(moodId: String?) {
        _entryMood.value = if (_entryMood.value == moodId) null else moodId
        saveCurrentEntry()
    }

    fun addTag(rawTag: String) {
        val normalized = EntryExtrasHelper.normalizeTag(rawTag)
        if (normalized.isBlank()) return
        if (!_entryTags.value.contains(normalized)) {
            _entryTags.value = _entryTags.value + normalized
            saveCurrentEntry()
        }
    }

    fun removeTag(tag: String) {
        val normalized = EntryExtrasHelper.normalizeTag(tag)
        if (_entryTags.value.contains(normalized)) {
            _entryTags.value = _entryTags.value.filterNot { it == normalized }
            saveCurrentEntry()
        }
    }

    fun addPhotoFromPicker(uri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _saveStatus.value = "Attaching photo..."
            val attachment = withContext(Dispatchers.IO) {
                EntryExtrasHelper.copyPickedPhotoToInternalMedia(context, uri)
            }
            if (attachment != null) {
                _entryAttachments.value = _entryAttachments.value + attachment
                saveCurrentEntry()
            } else {
                _saveStatus.value = "Photo attach failed"
            }
        }
    }

    fun removePhotoAttachment(attachmentId: String) {
        val target = _entryAttachments.value.find { it.id == attachmentId } ?: return
        _entryAttachments.value = _entryAttachments.value.filterNot { it.id == attachmentId }
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val usedElsewhere = allEntries.value.any { entry ->
                entry.id != _selectedEntry.value?.id &&
                    EntryExtrasHelper.parseAttachments(entry.attachmentsJson).any { it.relativePath == target.relativePath }
            }
            if (!usedElsewhere) {
                runCatching { EntryExtrasHelper.resolveMediaFile(context, target.relativePath).delete() }
            }
        }
        saveCurrentEntry()
    }

    fun updateSketchStrokes(strokes: List<SketchStroke>) {
        _entrySketchStrokes.value = strokes
        saveCurrentEntry()
    }

    fun applyFormatting(prefix: String, suffix: String = prefix) {
        val content = _entryContent.value
        _entryContent.value = if (content.isEmpty()) {
            "$prefix$suffix"
        } else {
            "$content $prefix$suffix"
        }
        triggerAutosave()
    }

    private fun triggerAutosave() {
        _saveStatus.value = "Saving..."
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1000)
            saveCurrentEntry()
            _saveStatus.value = "Saved ✓"
        }
    }

    fun saveCurrentEntry() {
        val diary = _selectedDiary.value ?: return
        val title = _entryTitle.value
        val content = _entryContent.value
        val mood = _entryMood.value
        val manualTags = _entryTags.value
        val attachments = _entryAttachments.value
        val sketchStrokes = _entrySketchStrokes.value

        if (title.isBlank() &&
            content.isBlank() &&
            attachments.isEmpty() &&
            sketchStrokes.isEmpty() &&
            mood == null &&
            manualTags.isEmpty()
        ) {
            return
        }

        val mergedTags = (manualTags + EntryExtrasHelper.extractHashtags("$title\n$content")).distinct()
        val encodedTags = EntryExtrasHelper.encodeTags(mergedTags)
        val encodedAttachments = EntryExtrasHelper.encodeAttachments(attachments)
        val encodedSketch = EntryExtrasHelper.encodeSketch(sketchStrokes)

        val date = _entryDate.value
        val lockDate = _lockUntilDate.value
        val current = _selectedEntry.value

        viewModelScope.launch {
            if (current != null) {
                val updated = current.copy(
                    title = title,
                    content = content,
                    date = date,
                    lockUntilDate = lockDate,
                    mood = mood,
                    tagsJson = encodedTags,
                    attachmentsJson = encodedAttachments,
                    sketchJson = encodedSketch,
                    updatedAt = System.currentTimeMillis()
                )
                repository.updateEntry(updated)
                _selectedEntry.value = updated
            } else {
                val newEntry = DiaryEntry(
                    diaryId = diary.id,
                    title = title,
                    content = content,
                    date = date,
                    lockUntilDate = lockDate,
                    mood = mood,
                    tagsJson = encodedTags,
                    attachmentsJson = encodedAttachments,
                    sketchJson = encodedSketch
                )
                val newId = repository.insertEntry(newEntry)
                val inserted = newEntry.copy(id = newId)
                _selectedEntry.value = inserted
            }
            _saveStatus.value = "Saved ✓"
            triggerVaultAutoSync()
            OffgridGlanceWidget.updateAllWidgets(getApplication())
        }
    }

    fun deleteCurrentEntry() {
        val current = _selectedEntry.value ?: return
        viewModelScope.launch {
            repository.deleteEntry(current)
            _selectedEntry.value = null
            _entryTitle.value = ""
            _entryContent.value = ""
            _entryMood.value = null
            _entryTags.value = emptyList()
            _entryAttachments.value = emptyList()
            _entrySketchStrokes.value = emptyList()
            triggerVaultAutoSync()
            OffgridGlanceWidget.updateAllWidgets(getApplication())
            navigateTo(AppScreen.LIBRARY)
        }
    }

    // --- DIARY CREATION ---
    fun createDiary(name: String, colorHex: String, password: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.insertDiary(
                Diary(
                    name = name.trim(),
                    colorHex = colorHex,
                    password = if (password.isNullOrBlank()) null else password.trim()
                )
            )
            triggerVaultAutoSync()
            val newDiary = repository.getDiary(id)
            if (newDiary != null) {
                selectDiaryAndLoadToday(newDiary)
            }
        }
    }

    fun deleteDiary(diary: Diary) {
        viewModelScope.launch {
            repository.deleteDiary(diary)
            if (_selectedDiary.value?.id == diary.id) {
                _selectedDiary.value = null
                navigateTo(AppScreen.LIBRARY)
            }
            triggerVaultAutoSync()
        }
    }

    fun updateDiary(diary: Diary) {
        viewModelScope.launch {
            repository.updateDiary(diary)
            if (_selectedDiary.value?.id == diary.id) {
                _selectedDiary.value = diary
            }
            triggerVaultAutoSync()
        }
    }

    fun saveEarlyAccessNote(note: String) {
        viewModelScope.launch {
            val current = appSettings.value
            repository.saveSettings(current.copy(earlyAccessNote = note))
            triggerVaultAutoSync()
        }
    }

    // --- THEME STUDIO ---
    fun selectTheme(themeSpec: OffgridThemeSpec) {
        val settings = appSettings.value
        if (themeSpec.isPremium && !settings.isPremiumUnlocked) {
            // Start 10-second live preview
            startThemePreview(themeSpec)
        } else {
            // Permanent free or unlocked selection
            cancelThemePreview()
            viewModelScope.launch {
                repository.saveSettings(settings.copy(themeId = themeSpec.id))
                triggerVaultAutoSync()
            }
        }
    }

    fun startThemePreview(themeSpec: OffgridThemeSpec) {
        previewJob?.cancel()
        _previewTheme.value = themeSpec
        _previewSecondsRemaining.value = 10
        previewJob = viewModelScope.launch {
            while (_previewSecondsRemaining.value > 0) {
                delay(1000)
                _previewSecondsRemaining.value -= 1
            }
            cancelThemePreview()
        }
    }

    fun cancelThemePreview() {
        previewJob?.cancel()
        _previewTheme.value = null
        _previewSecondsRemaining.value = 0
    }

    fun launchPremiumPurchase(activity: Activity): Boolean {
        return playBillingManager.launchPurchaseFlow(activity)
    }

    fun restorePlayPurchases() {
        playBillingManager.restorePurchases()
    }

    fun refreshBillingStatus() {
        playBillingManager.refreshOnResume()
    }

    fun clearBillingMessage() {
        playBillingManager.clearStatusMessage()
    }

    private fun syncPremiumEntitlement(owned: Boolean, authoritativeFromPlay: Boolean) {
        if (!authoritativeFromPlay && !owned) return
        viewModelScope.launch {
            val current = repository.settings.first() ?: appSettings.value
            val nextThemeId = if (!owned && OffgridThemes.getThemeById(current.themeId).isPremium) {
                "LIQUID_GLASS"
            } else {
                current.themeId
            }
            if (current.isPremiumUnlocked != owned || current.themeId != nextThemeId) {
                repository.saveSettings(
                    current.copy(
                        isPremiumUnlocked = owned,
                        themeId = nextThemeId
                    )
                )
                triggerVaultAutoSync()
            }
            if (owned) {
                cancelThemePreview()
            }
        }
    }

    fun updateUserLocation(location: String) {
        viewModelScope.launch {
            val s = appSettings.value
            repository.saveSettings(s.copy(userLocation = location.trim()))
            triggerVaultAutoSync()
        }
    }

    fun updateMosaicLightAngle(angleDeg: Float) {
        val normalized = ((angleDeg % 360f) + 360f) % 360f
        viewModelScope.launch {
            val s = appSettings.value
            repository.saveSettings(s.copy(mosaicLightAngleDeg = normalized))
            triggerVaultAutoSync()
        }
    }

    // --- SECTOR 3: BIOMETRIC LOCK, WORKMANAGER SYNC, VOICE DICTATION, WIDGETS ---
    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun lockAppNow() {
        _isAppLocked.value = true
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val s = appSettings.value
            repository.saveSettings(s.copy(biometricLockEnabled = enabled))
            if (!enabled) {
                _isAppLocked.value = false
            }
            triggerVaultAutoSync()
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val s = appSettings.value
            repository.saveSettings(s.copy(backgroundSyncEnabled = enabled))
            val context = getApplication<Application>()
            if (enabled) {
                VaultSyncScheduler.schedulePeriodicSync(context)
            } else {
                VaultSyncScheduler.cancelPeriodicSync(context)
            }
            triggerVaultAutoSync()
        }
    }

    fun triggerImmediateBackgroundSync() {
        VaultSyncScheduler.triggerImmediateSync(getApplication())
        _vaultInfoMessage.value = "Queued encrypted background vault sync"
    }

    fun appendVoiceTranscript(spoken: String) {
        val clean = spoken.trim()
        if (clean.isBlank()) return
        val current = _entryContent.value
        _entryContent.value = when {
            current.isBlank() -> clean
            current.endsWith(" ") || current.endsWith("\n") -> "$current$clean"
            else -> "$current $clean"
        }
        triggerAutosave()
    }

    fun openFromWidgetWriteToday() {
        viewModelScope.launch {
            val available = repository.allDiaries.first()
            if (available.isNotEmpty()) {
                val firstDiary = available.first()
                if (firstDiary.password != null) {
                    lockedDiaryToUnlock.value = firstDiary
                } else {
                    selectDiaryAndLoadToday(firstDiary)
                }
            } else {
                showNewDiaryDialog.value = true
            }
        }
    }

    fun saveGeminiApiKey(key: String) {
        saveAiByokConfig("GEMINI", key, "gemini-2.5-flash", "")
    }

    fun saveAiByokConfig(provider: String, key: String, model: String, baseUrl: String) {
        val current = appSettings.value
        val updated = when (provider.uppercase()) {
            "GEMINI" -> current.copy(
                aiProvider = "GEMINI",
                geminiApiKey = key.trim(),
                geminiModel = model.trim().ifBlank { "gemini-2.5-flash" }
            )
            "ANTHROPIC" -> current.copy(
                aiProvider = "ANTHROPIC",
                anthropicApiKey = key.trim(),
                anthropicModel = model.trim().ifBlank { "claude-3-5-sonnet-20241022" }
            )
            "OLLAMA" -> current.copy(
                aiProvider = "OLLAMA",
                ollamaBaseUrl = baseUrl.trim().ifBlank { "http://10.0.2.2:11434" },
                ollamaModel = model.trim().ifBlank { "llama3.2" }
            )
            else -> current.copy(aiProvider = "NONE")
        }

        viewModelScope.launch {
            repository.saveSettings(updated)
            triggerVaultAutoSync()
            if (updated.isByokConfigured) {
                refreshDailyAiReflection(force = false)
            }
        }
    }

    fun refreshDailyAiReflection(force: Boolean = false) {
        val settings = appSettings.value
        if (!settings.isByokConfigured) return
        val today = todayFormatted()
        if (!force && settings.dailyAiReflectionDate == today && settings.dailyAiReflection.isNotBlank()) {
            return
        }

        _isGeneratingDailyReflection.value = true
        viewModelScope.launch {
            val result = MultiAiService.generateDailyReflection(settings)
            _isGeneratingDailyReflection.value = false
            if (result.isSuccess) {
                val reflection = result.getOrNull()?.trim().orEmpty()
                if (reflection.isNotBlank()) {
                    val updated = settings.copy(
                        dailyAiReflection = reflection,
                        dailyAiReflectionDate = today,
                        dailyAiReflectionAuthor = "Pepper (${settings.activeProviderLabel})"
                    )
                    repository.saveSettings(updated)
                }
            }
        }
    }

    // --- JSON IMPORT PARSER INTEGRATION ---
    fun importParsedResult(result: ParsedImportResult) {
        viewModelScope.launch {
            var targetDiaryId = _selectedDiary.value?.id ?: 1L
            if (result.detectedDiaries.isNotEmpty()) {
                val existingDiaries = diaries.value
                for (newDiary in result.detectedDiaries) {
                    val found = existingDiaries.find { it.name.equals(newDiary.name, ignoreCase = true) }
                    if (found == null) {
                        val newId = repository.insertDiary(newDiary)
                        targetDiaryId = newId
                    } else {
                        targetDiaryId = found.id
                    }
                }
            }

            for (entry in result.entries) {
                val finalDiaryId = if (entry.diaryId <= 0) targetDiaryId else entry.diaryId
                repository.insertEntry(entry.copy(diaryId = finalDiaryId))
            }

            _saveStatus.value = "Imported ${result.entries.size} entries"
            triggerVaultAutoSync()
            OffgridGlanceWidget.updateAllWidgets(getApplication())
        }
    }

    // --- PEPPER AI ---
    fun togglePepper(open: Boolean? = null) {
        _pepperOpen.value = open ?: !_pepperOpen.value
    }

    fun sendPepperMessage(userPrompt: String) {
        if (userPrompt.isBlank()) return
        val settings = appSettings.value
        if (!settings.isByokConfigured) return

        val userMsg = ChatMessage(isUser = true, text = userPrompt)
        _pepperMessages.value = _pepperMessages.value + userMsg
        _isPepperThinking.value = true

        viewModelScope.launch {
            val result = MultiAiService.generateReflection(
                settings = settings,
                journalContext = _entryContent.value,
                userPrompt = userPrompt
            )
            val responseText = result.getOrElse { err ->
                "⚠️ ${err.message ?: "Connection error. Please verify your BYOK provider key and model ID."}"
            }
            _pepperMessages.value = _pepperMessages.value + ChatMessage(isUser = false, text = responseText)
            _isPepperThinking.value = false
        }
    }

    fun analyzeCurrentWritingWithPepper() {
        val text = _entryContent.value
        if (text.isBlank()) return
        _isPepperThinking.value = true
        _pepperOpen.value = true

        viewModelScope.launch {
            val settings = appSettings.value
            if (settings.isByokConfigured) {
                val result = MultiAiService.analyzeProse(settings, text)
                if (result.isSuccess) {
                    val list = result.getOrThrow()
                    val feedbackItems = list.mapNotNull { obj ->
                        try {
                            CoachingFeedback(
                                type = obj.optString("type", "insight"),
                                original = obj.optString("original", ""),
                                suggestion = obj.optString("suggestion", ""),
                                explanation = obj.optString("explanation", "")
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                    if (feedbackItems.isNotEmpty()) {
                        _pepperCoaching.value = feedbackItems
                    } else {
                        _pepperCoaching.value = generateWritingFeedback(text)
                    }
                } else {
                    _pepperCoaching.value = generateWritingFeedback(text)
                }
            } else {
                delay(800)
                _pepperCoaching.value = generateWritingFeedback(text)
            }
            _isPepperThinking.value = false
        }
    }

    private fun generatePepperResponse(prompt: String, journalContext: String): String {
        val pLower = prompt.lowercase()
        return when {
            "feel" in pLower || "sad" in pLower || "tired" in pLower || "anxious" in pLower -> {
                "Writing this down is already an act of courage. When thoughts remain unwritten, they circle endlessly; once pinned to paper, they lose their sharpest edge.\n\nWhat is one small burden you can set down before this day ends?"
            }
            "grateful" in pLower || "happy" in pLower || "joy" in pLower || "proud" in pLower -> {
                "Joy preserved in a journal is compound interest for difficult days ahead. Notice the sensory details of this moment—the temperature of the room, the texture of your breath—so you can revisit it later."
            }
            "prompt" in pLower || "idea" in pLower || "stuck" in pLower -> {
                "Here is a question to untie your pen:\n\n'What truth have you noticed lately that you haven't yet dared to articulate to anyone else?'"
            }
            journalContext.isNotBlank() && ("reflect" in pLower || "think" in pLower) -> {
                "Looking at your lines today, there is a distinct undercurrent of seeking clarity. You are sorting out what belongs in your inner circle versus what is merely transient noise.\n\nTake your time with this thought. The page never rushes you."
            }
            else -> {
                "I hear you. The beauty of writing without an audience is that you owe no performance. What would happen if you wrote the very next sentence without filtering it at all?"
            }
        }
    }

    private fun generateWritingFeedback(text: String): List<CoachingFeedback> {
        val results = mutableListOf<CoachingFeedback>()
        val words = text.split("\\s+".toRegex())

        // Rhythm feedback
        if (words.size > 200) {
            results.add(
                CoachingFeedback(
                    type = "insight",
                    original = "Word flow: ${words.size} words",
                    suggestion = "Natural narrative rhythm",
                    explanation = "You established a deep, sustained writing stride. The pacing feels honest and unhurried."
                )
            )
        } else {
            results.add(
                CoachingFeedback(
                    type = "insight",
                    original = "${words.size} words",
                    suggestion = "Focused vignette",
                    explanation = "Compact, distilled reflections often carry greater emotional density than sprawling pages."
                )
            )
        }

        // Style checks
        if (text.contains("very ", ignoreCase = true) || text.contains("really ", ignoreCase = true)) {
            results.add(
                CoachingFeedback(
                    type = "style",
                    original = "Use of intensifiers ('very', 'really')",
                    suggestion = "Try visceral verbs or precise adjectives",
                    explanation = "Replacing qualifiers with specific nouns or strong verbs heightens tactile resonance."
                )
            )
        }

        // Positive reinforcement
        results.add(
            CoachingFeedback(
                type = "grammar",
                original = "Voice authenticity",
                suggestion = "Pristine first-person voice",
                explanation = "Your syntax is rhythmic, calm, and unmistakably authentic. No corrective edits required."
            )
        )

        return results
    }

    // --- DYSTOPIA MINIGAME ---
    fun startDystopia() {
        val current = dystopiaGame.value
        val day = current.day
        val banned = getBannedWordsForDay(day)
        val directive = getRegimeDirective(day)
        val updated = current.copy(
            day = if (current.isGameOver) 1 else day,
            isGameOver = false,
            hasWon = false,
            bannedWordsJson = banned.joinToString(","),
            currentDirective = directive
        )
        viewModelScope.launch {
            repository.saveDystopiaGame(updated)
            navigateTo(AppScreen.DYSTOPIA)
        }
    }

    fun submitDystopiaReport(text: String) {
        val current = dystopiaGame.value
        val words = text.trim().split("\\s+".toRegex())
        if (words.size < 40) {
            _dystopiaStatus.value = "REPORT TOO BRIEF — MINIMUM 40 WORDS MANDATED"
            return
        }

        _isDystopiaScanning.value = true
        _dystopiaScanMessage.value = "ANALYZING IDEOLOGICAL COMPLIANCE..."

        viewModelScope.launch {
            delay(1800)
            val bannedList = current.bannedWordsJson.split(",").filter { it.isNotBlank() }
            val triggered = bannedList.firstOrNull { bannedWord ->
                text.contains(Regex("\\b$bannedWord\\b", RegexOption.IGNORE_CASE))
            }

            _isDystopiaScanning.value = false

            if (triggered != null) {
                // Game over
                val failed = current.copy(
                    isGameOver = true,
                    currentDirective = "PROHIBITED VOCABULARY DETECTED: '$triggered'. CITIZEN RE-EDUCATION INITIATED."
                )
                repository.saveDystopiaGame(failed)
            } else {
                // Survived day!
                val nextDay = current.day + 1
                if (nextDay > 30) {
                    // Win!
                    val won = current.copy(hasWon = true, isGameOver = false)
                    repository.saveDystopiaGame(won)
                } else {
                    val nextBanned = getBannedWordsForDay(nextDay)
                    val nextDirective = getRegimeDirective(nextDay)
                    val advanced = current.copy(
                        day = nextDay,
                        bannedWordsJson = nextBanned.joinToString(","),
                        currentDirective = nextDirective,
                        draftText = ""
                    )
                    repository.saveDystopiaGame(advanced)
                    _dystopiaDraft.value = ""
                    _dystopiaStatus.value = "REPORT APPROVED. CITIZEN CLEARED FOR DAY $nextDay."
                }
            }
        }
    }

    fun updateDystopiaDraft(text: String) {
        _dystopiaDraft.value = text
    }

    private fun getBannedWordsForDay(day: Int): List<String> {
        val wordPools = listOf(
            listOf("freedom", "escape", "outside", "whisper", "rebel", "secret", "remember", "yesterday"),
            listOf("hope", "dream", "flight", "tomorrow", "heart", "alone", "distance", "question"),
            listOf("truth", "silence", "mirror", "voice", "choice", "change", "border", "stars"),
            listOf("family", "mother", "father", "friend", "warmth", "cry", "touch", "belong"),
            listOf("shadow", "darkness", "sunlight", "sky", "wind", "wander", "longing", "memory")
        )
        return wordPools[(day - 1) % wordPools.size]
    }

    private fun getRegimeDirective(day: Int): String {
        val directives = listOf(
            "Citizens are reminded to maintain productive discourse. All written expression is monitored for the collective peace.",
            "Directive 14-B: Introspection that undermines collective morale is prohibited. Record only authorized civic duties.",
            "Attention Citizen: Emotional variation beyond baseline parameters will trigger mandatory reassessment.",
            "Directive 22-C: Memory of historical precedents is obsolete. Focus your daily log strictly upon current production.",
            "Notice: Surveillance algorithms are now calibrated for coded metaphor and subversive poetic rhythm."
        )
        return directives[(day - 1) % directives.size]
    }

    // --- UTILITIES & STATS ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedTagFilter(tag: String?) {
        _selectedTagFilter.value = tag
    }

    fun calculateStats(entries: List<DiaryEntry>): Triple<Int, Int, List<HeatmapDay>> {
        val totalWords = entries.sumOf { (it.title + " " + it.content).trim().split("\\s+".toRegex()).filter { w -> w.isNotBlank() }.size }

        // Streak
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val entriesByDate = entries.groupBy { it.date }
        var streak = 0
        val cal = Calendar.getInstance()
        var checkDate = sdf.format(cal.time)

        if (entriesByDate.containsKey(checkDate)) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
            while (entriesByDate.containsKey(sdf.format(cal.time))) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
        } else {
            // Check if written yesterday
            cal.add(Calendar.DAY_OF_YEAR, -1)
            while (entriesByDate.containsKey(sdf.format(cal.time))) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
        }

        // Heatmap (last 16 weeks = 112 days)
        val heatmapDays = mutableListOf<HeatmapDay>()
        val startCal = Calendar.getInstance()
        startCal.add(Calendar.DAY_OF_YEAR, -111)
        val todayStr = todayFormatted()

        for (i in 0 until 112) {
            val dStr = sdf.format(startCal.time)
            val dayEntries = entriesByDate[dStr] ?: emptyList()
            val dayWordCount = dayEntries.sumOf { (it.title + " " + it.content).trim().split("\\s+".toRegex()).filter { w -> w.isNotBlank() }.size }
            val level = when {
                dayWordCount == 0 -> 0
                dayWordCount < 50 -> 1
                dayWordCount < 150 -> 2
                dayWordCount < 350 -> 3
                else -> 4
            }
            heatmapDays.add(
                HeatmapDay(
                    date = dStr,
                    wordCount = dayWordCount,
                    level = level,
                    isToday = dStr == todayStr
                )
            )
            startCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return Triple(totalWords, streak, heatmapDays)
    }

    private fun todayFormatted(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    private fun getDailyQuote(): String {
        val quotes = listOf(
            "“In the journal I do not just express myself more openly than I could to any person; I create myself.” — Susan Sontag",
            "“Fill your paper with the breathings of your heart.” — William Wordsworth",
            "“I write because I don’t know what I think until I read what I say.” — Flannery O'Connor",
            "“Keep a notebook. Travel with it, eat with it, sleep with it. Slap into it every stray thought that flutters up into your brain.” — Jack London",
            "“The pages of your diary are the only friend that will never speak a word of your secrets.” — Anonymous",
            "“A personal journal is an ideal environment in which to become. It is a place to clarify your vision.” — Jim Rohn"
        )
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return quotes[dayOfYear % quotes.size]
    }

    // --- OFFLINE ACCOUNT & EXTERNAL VAULT SYNC ---
    fun clearVaultMessages() {
        _vaultError.value = null
        _vaultInfoMessage.value = null
        _needsExternalFilePickerForRestore.value = false
    }

    fun createVaultAccount(
        displayName: String,
        username: String,
        password: String,
        safFolderUri: String? = null
    ) {
        val cleanUser = ExternalVaultManager.sanitizeUsername(username)
        val cleanDisplay = displayName.trim().ifBlank { cleanUser }
        if (cleanUser.length < 2) {
            _vaultError.value = "Username must be at least 2 characters."
            return
        }
        if (password.length < 4) {
            _vaultError.value = "Password must be at least 4 characters."
            return
        }

        _vaultBusy.value = true
        _vaultError.value = null
        _vaultInfoMessage.value = null

        viewModelScope.launch {
            val existing = repository.getAccountByUsername(cleanUser)
            if (existing != null) {
                _vaultBusy.value = false
                _vaultError.value = "Account @$cleanUser already exists on this device. Switch to Log In instead."
                return@launch
            }

            val context = getApplication<Application>()
            val (account, syncOutcome) = withContext(Dispatchers.IO) {
                val salt = ExternalVaultManager.generateSalt()
                val keyBytes = ExternalVaultManager.deriveAesKeyBytes(password, salt)
                val verifier = ExternalVaultManager.computeVerifier(keyBytes)
                val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)

                val newAccount = VaultAccount(
                    username = cleanUser,
                    displayName = cleanDisplay,
                    passwordSaltBase64 = saltB64,
                    passwordVerifierBase64 = verifier,
                    safFolderUri = safFolderUri,
                    lastSyncAt = System.currentTimeMillis(),
                    isActive = true
                )

                ExternalVaultManager.cacheSessionKey(context, cleanUser, keyBytes)
                repository.upsertAccount(newAccount)
                repository.setActiveAccount(cleanUser)

                val payload = buildCurrentPayload(newAccount)
                val envelope = ExternalVaultManager.encryptVaultEnvelope(newAccount, keyBytes, payload)
                val outcome = ExternalVaultManager.writeVaultToExternalLocations(context, newAccount, envelope)
                val finalAcc = newAccount.copy(
                    mediaStoreUri = outcome.mediaStoreUri,
                    lastSyncAt = if (outcome.success) System.currentTimeMillis() else 0L
                )
                repository.upsertAccount(finalAcc)
                finalAcc to outcome
            }

            _vaultBusy.value = false
            _vaultInfoMessage.value = if (syncOutcome.success) {
                "Account @${account.username} created & encrypted vault saved to ${syncOutcome.locationLabel}"
            } else {
                "Account @${account.username} created! Link a Vault Folder below to keep an external copy outside the app."
            }
        }
    }

    fun loginAccount(
        username: String,
        password: String,
        safTreeUri: Uri? = null
    ) {
        val cleanUser = ExternalVaultManager.sanitizeUsername(username)
        if (cleanUser.isBlank() || password.isBlank()) {
            _vaultError.value = "Enter both your username and password."
            return
        }

        _vaultBusy.value = true
        _vaultError.value = null
        _vaultInfoMessage.value = null
        _needsExternalFilePickerForRestore.value = false

        viewModelScope.launch {
            val context = getApplication<Application>()
            val localAccount = repository.getAccountByUsername(cleanUser)

            if (localAccount != null) {
                val keyBytes = withContext(Dispatchers.IO) {
                    ExternalVaultManager.verifyPassword(
                        password,
                        localAccount.passwordSaltBase64,
                        localAccount.passwordVerifierBase64
                    )
                }
                if (keyBytes == null) {
                    _vaultBusy.value = false
                    _vaultError.value = "Incorrect password for @$cleanUser."
                    return@launch
                }

                withContext(Dispatchers.IO) {
                    ExternalVaultManager.cacheSessionKey(context, cleanUser, keyBytes)
                    repository.setActiveAccount(cleanUser)

                    // If local DB currently has 0 diaries, check external vault to auto-restore!
                    val localDiaries = repository.allDiaries.first()
                    if (localDiaries.isEmpty()) {
                        val externalJson = localAccount.safFolderUri?.let {
                            ExternalVaultManager.findVaultInSafTree(context, Uri.parse(it), cleanUser)
                        } ?: ExternalVaultManager.findVaultInMediaStore(context, cleanUser)
                        if (externalJson != null) {
                            ExternalVaultManager.decryptVaultEnvelope(externalJson, password)?.let { (payload, _) ->
                                payload.mediaBlobs.forEach { (relPath, b64) ->
                                    EntryExtrasHelper.restoreMediaFileFromVault(context, relPath, b64)
                                }
                                repository.restoreVaultPayload(payload, replaceExisting = true)
                            }
                        }
                    }
                }

                _vaultBusy.value = false
                _vaultInfoMessage.value = "Welcome back, ${localAccount.displayName}!"
                navigateTo(AppScreen.LIBRARY)
                return@launch
            }

            // Account not in local DB (e.g., fresh install after uninstall!) -> search external storage
            val externalJson = withContext(Dispatchers.IO) {
                safTreeUri?.let { ExternalVaultManager.findVaultInSafTree(context, it, cleanUser) }
                    ?: ExternalVaultManager.findVaultInMediaStore(context, cleanUser)
            }

            if (externalJson == null) {
                _vaultBusy.value = false
                _needsExternalFilePickerForRestore.value = true
                _vaultError.value = "No local session found for @$cleanUser. If you reinstalled Offgrid, tap 'Pick .offgridvault File' or 'Pick Vault Folder' below to grant Android permission to read your saved external backup in Documents/OffgridVault."
                return@launch
            }

            restoreFromEncryptedVaultJson(externalJson, password, safTreeUri?.toString())
        }
    }

    fun restoreFromEncryptedVaultUri(uri: Uri, password: String) {
        if (password.isBlank()) {
            _vaultError.value = "Enter your account password to decrypt this vault file."
            return
        }
        _vaultBusy.value = true
        _vaultError.value = null
        _vaultInfoMessage.value = null

        viewModelScope.launch {
            val context = getApplication<Application>()
            val json = withContext(Dispatchers.IO) {
                ExternalVaultManager.readVaultFromUri(context, uri)
            }
            if (json.isNullOrBlank()) {
                _vaultBusy.value = false
                _vaultError.value = "Could not read the selected vault file."
                return@launch
            }
            restoreFromEncryptedVaultJson(json, password, null)
        }
    }

    private suspend fun restoreFromEncryptedVaultJson(
        envelopeJson: String,
        password: String,
        safFolderUri: String?
    ) {
        val context = getApplication<Application>()
        val result = withContext(Dispatchers.IO) {
            ExternalVaultManager.decryptVaultEnvelope(envelopeJson, password)
        }

        if (result == null) {
            _vaultBusy.value = false
            _vaultError.value = "Decryption failed — incorrect password or invalid .offgridvault file."
            return
        }

        val (payload, keyBytes) = result
        val cleanUser = ExternalVaultManager.sanitizeUsername(payload.username)

        withContext(Dispatchers.IO) {
            payload.mediaBlobs.forEach { (relPath, b64) ->
                EntryExtrasHelper.restoreMediaFileFromVault(context, relPath, b64)
            }
            repository.restoreVaultPayload(payload, replaceExisting = true)

            val salt = ExternalVaultManager.generateSalt()
            // Keep original salt from envelope so future external syncs stay consistent
            val envObj = org.json.JSONObject(envelopeJson)
            val originalSaltB64 = envObj.optString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            val verifier = ExternalVaultManager.computeVerifier(keyBytes)

            val restoredAccount = VaultAccount(
                username = cleanUser,
                displayName = payload.displayName,
                passwordSaltBase64 = originalSaltB64,
                passwordVerifierBase64 = verifier,
                safFolderUri = safFolderUri,
                lastSyncAt = System.currentTimeMillis(),
                createdAt = payload.createdAt,
                isActive = true
            )
            ExternalVaultManager.cacheSessionKey(context, cleanUser, keyBytes)
            repository.upsertAccount(restoredAccount)
            repository.setActiveAccount(cleanUser)
        }

        _vaultBusy.value = false
        _needsExternalFilePickerForRestore.value = false
        _vaultInfoMessage.value = "Restored @${cleanUser}: ${payload.diaries.size} journals & ${payload.entries.size} entries!"
        OffgridGlanceWidget.updateAllWidgets(getApplication())
        navigateTo(AppScreen.LIBRARY)
    }

    fun linkSafVaultFolder(treeUri: Uri) {
        val current = activeAccount.value ?: return
        viewModelScope.launch {
            val updated = current.copy(safFolderUri = treeUri.toString())
            repository.upsertAccount(updated)
            syncActiveAccountVault(showToastMessage = true)
        }
    }

    fun exportEncryptedVaultToUri(targetUri: Uri) {
        val current = activeAccount.value ?: return
        val context = getApplication<Application>()
        viewModelScope.launch {
            val keyBytes = ExternalVaultManager.getCachedSessionKey(context, current.username)
            if (keyBytes == null) {
                _vaultError.value = "Session key locked. Please log in again to export."
                return@launch
            }
            val ok = withContext(Dispatchers.IO) {
                try {
                    val payload = buildCurrentPayload(current)
                    val envelope = ExternalVaultManager.encryptVaultEnvelope(current, keyBytes, payload)
                    context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                        out.write(envelope.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                _vaultInfoMessage.value = "Encrypted .offgridvault backup saved!"
            } else {
                _vaultError.value = "Failed to write .offgridvault file."
            }
        }
    }

    fun syncActiveAccountVault(showToastMessage: Boolean = false) {
        val current = activeAccount.value ?: return
        val context = getApplication<Application>()
        viewModelScope.launch {
            val keyBytes = ExternalVaultManager.getCachedSessionKey(context, current.username) ?: return@launch
            val outcome = withContext(Dispatchers.IO) {
                val payload = buildCurrentPayload(current)
                val envelope = ExternalVaultManager.encryptVaultEnvelope(current, keyBytes, payload)
                val res = ExternalVaultManager.writeVaultToExternalLocations(context, current, envelope)
                if (res.success) {
                    repository.upsertAccount(
                        current.copy(
                            mediaStoreUri = res.mediaStoreUri ?: current.mediaStoreUri,
                            lastSyncAt = System.currentTimeMillis()
                        )
                    )
                }
                res
            }
            if (showToastMessage) {
                if (outcome.success) {
                    _vaultInfoMessage.value = "Vault synced to ${outcome.locationLabel}"
                } else {
                    _vaultError.value = outcome.error
                }
            }
        }
    }

    fun logoutAccount(clearLocalJournals: Boolean) {
        val current = activeAccount.value
        val context = getApplication<Application>()
        viewModelScope.launch {
            if (current != null) {
                // Ensure final sync before logging out
                val keyBytes = ExternalVaultManager.getCachedSessionKey(context, current.username)
                if (keyBytes != null) {
                    withContext(Dispatchers.IO) {
                        val payload = buildCurrentPayload(current)
                        val envelope = ExternalVaultManager.encryptVaultEnvelope(current, keyBytes, payload)
                        ExternalVaultManager.writeVaultToExternalLocations(context, current, envelope)
                    }
                }
                ExternalVaultManager.clearCachedSessionKey(context, current.username)
            }
            repository.logoutActiveAccount(clearLocalJournals)
            if (clearLocalJournals) {
                _selectedDiary.value = null
                _selectedEntry.value = null
                _entryTitle.value = ""
                _entryContent.value = ""
                _entryMood.value = null
                _entryTags.value = emptyList()
                _entryAttachments.value = emptyList()
                _entrySketchStrokes.value = emptyList()
            }
            _vaultInfoMessage.value = if (clearLocalJournals) {
                "Signed out and local device cache cleared. Your external vault file remains safe."
            } else {
                "Signed out. Your external vault remains synced."
            }
        }
    }

    private fun triggerVaultAutoSync() {
        if (activeAccount.value == null) return
        vaultSyncJob?.cancel()
        vaultSyncJob = viewModelScope.launch {
            delay(1200)
            syncActiveAccountVault(showToastMessage = false)
        }
    }

    private suspend fun buildCurrentPayload(account: VaultAccount): VaultBackupPayload {
        val currentDiaries = repository.allDiaries.first()
        val currentEntries = repository.allEntries.first()
        val currentSettings = repository.settings.first() ?: AppSettings()
        val currentGame = repository.dystopiaGame.first() ?: DystopiaGame()
        val context = getApplication<Application>()
        val mediaBlobs = buildMap {
            currentEntries
                .flatMap { EntryExtrasHelper.parseAttachments(it.attachmentsJson) }
                .map { it.relativePath }
                .distinct()
                .forEach { relPath ->
                    EntryExtrasHelper.encodeMediaFileForVault(context, relPath)?.let { b64 ->
                        put(relPath, b64)
                    }
                }
        }
        return VaultBackupPayload(
            username = account.username,
            displayName = account.displayName,
            createdAt = account.createdAt,
            diaries = currentDiaries,
            entries = currentEntries,
            settings = currentSettings,
            dystopiaGame = currentGame,
            mediaBlobs = mediaBlobs
        )
    }

    override fun onCleared() {
        super.onCleared()
        playBillingManager.destroy()
    }
}
