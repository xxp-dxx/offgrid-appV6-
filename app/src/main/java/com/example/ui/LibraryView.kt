package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.Diary
import com.example.data.DiaryEntry
import com.example.data.EntryExtrasHelper
import com.example.data.OffgridMoods
import com.example.ui.components.GlassPillChip
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassStage
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.MonthlyCalendarView
import com.example.ui.components.OffgridTopHeader
import com.example.ui.components.OnThisDayMemoryCard
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogBorder
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.theme.LocalOffgridTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.HeatmapDay
import com.example.viewmodel.OffgridViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val diaries by viewModel.diaries.collectAsState()
    val allEntries by viewModel.allEntries.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val isGeneratingReflection by viewModel.isGeneratingDailyReflection.collectAsState()
    val activeAccount by viewModel.activeAccount.collectAsState()
    val selectedTagFilter by viewModel.selectedTagFilter.collectAsState()

    var showSearchInput by remember { mutableStateOf(false) }
    var selectedHeatmapDay by remember { mutableStateOf<HeatmapDay?>(null) }
    var diaryToDelete by remember { mutableStateOf<Diary?>(null) }
    var diaryToEdit by remember { mutableStateOf<Diary?>(null) }

    val (totalWords, streak, heatmapDays) = remember(allEntries) {
        viewModel.calculateStats(allEntries)
    }

    val todayStr = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
    val onThisDayMemory = remember(allEntries, todayStr) {
        EntryExtrasHelper.findOnThisDayMemory(allEntries, todayStr)
    }
    val allUniqueTags = remember(allEntries) {
        allEntries
            .flatMap { EntryExtrasHelper.effectiveTags(it.tagsJson, it.title, it.content) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
    }
    val tagFilteredEntries = remember(allEntries, selectedTagFilter) {
        val activeTag = selectedTagFilter ?: return@remember emptyList()
        allEntries.filter { entry ->
            EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content).contains(activeTag)
        }
    }

    val searchVisible = showSearchInput || searchQuery.isNotEmpty()
    val listTopPadding by animateDpAsState(
        targetValue = if (searchVisible) 158.dp else 94.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "LibraryListTopPad"
    )

    LiquidGlassStage(
        theme = theme,
        modifier = modifier,
        backdropContent = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = listTopPadding, bottom = 108.dp)
            ) {
                // Search Results state
                if (searchQuery.isNotBlank()) {
                    item {
                        Text(
                            text = "SEARCH RESULTS (${searchResults.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontFamily = FontFamily.Monospace,
                            color = theme.textSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }

                    if (searchResults.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No thoughts matching “$searchQuery”",
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic,
                                    color = theme.textSecondary
                                )
                            }
                        }
                    } else {
                        items(searchResults, key = { it.id }) { entry ->
                            Box(modifier = Modifier.animateItem()) {
                                SearchResultCard(
                                    entry = entry,
                                    onClick = {
                                        val diary = diaries.find { it.id == entry.diaryId }
                                        if (diary != null) {
                                            viewModel.openDiary(diary)
                                            viewModel.loadEntry(entry)
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Offline Vault Account Prompt (when signed out)
                    if (activeAccount == null) {
                        item(key = "vault_account_banner") {
                            GlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("vault_account_banner"),
                                cornerRadius = 24.dp,
                                mosaicSlot = 4,
                                onClick = { viewModel.navigateTo(AppScreen.ACCOUNT) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(SquircleShape(14.dp))
                                            .background(theme.accentColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = theme.accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Offline Account & External Vault",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = theme.textColor
                                        )
                                        Text(
                                            text = "Back up outside the app in Documents/OffgridVault to keep journals if you uninstall.",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = theme.textSecondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open Account & Vault",
                                        tint = theme.accentColor
                                    )
                                }
                            }
                        }
                    }

                    // Regular Library view: Daily Reflection (BYOK-gated original AI)
                    item(key = "daily_reflection") {
                        DailyReflectionCard(
                            appSettings = appSettings,
                            isGenerating = isGeneratingReflection,
                            onConfigureByok = { viewModel.showByokDialog.value = true },
                            onRefresh = { viewModel.refreshDailyAiReflection(force = true) }
                        )
                    }

                    // On This Day nostalgic memory spotlight
                    onThisDayMemory?.let { (memoryEntry, relativeLabel) ->
                        item(key = "on_this_day_memory") {
                            val diaryName = diaries.find { it.id == memoryEntry.diaryId }?.name
                            OnThisDayMemoryCard(
                                entry = memoryEntry,
                                relativeLabel = relativeLabel,
                                diaryName = diaryName,
                                onClick = {
                                    val diary = diaries.find { it.id == memoryEntry.diaryId }
                                    if (diary != null) {
                                        viewModel.openDiary(diary)
                                        viewModel.loadEntry(memoryEntry)
                                    }
                                }
                            )
                        }
                    }

                    // Writing Rhythm / Heatmap + Monthly Calendar section
                    item(key = "writing_rhythm") {
                        WritingRhythmCard(
                            streak = streak,
                            totalWords = totalWords,
                            heatmapDays = heatmapDays,
                            selectedDay = selectedHeatmapDay,
                            onSelectDay = { selectedHeatmapDay = it },
                            allEntries = allEntries,
                            onOpenEntry = { entry ->
                                val diary = diaries.find { it.id == entry.diaryId }
                                if (diary != null) {
                                    viewModel.openDiary(diary)
                                    viewModel.loadEntry(entry)
                                }
                            },
                            onWriteOnDate = { dateStr ->
                                val defaultDiary = diaries.firstOrNull()
                                if (defaultDiary != null) {
                                    viewModel.openDiaryOnDate(defaultDiary, dateStr)
                                } else {
                                    viewModel.showNewDiaryDialog.value = true
                                }
                            }
                        )
                    }

                    // #Tags Explorer Bar
                    if (allUniqueTags.isNotEmpty()) {
                        item(key = "tag_filter_bar") {
                            TagFilterBar(
                                tags = allUniqueTags,
                                selectedTag = selectedTagFilter,
                                onSelectTag = { tag ->
                                    viewModel.setSelectedTagFilter(if (selectedTagFilter == tag) null else tag)
                                }
                            )
                        }
                    }

                    if (selectedTagFilter != null) {
                        item(key = "tag_filter_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TAGGED #${selectedTagFilter!!.uppercase()} (${tagFilteredEntries.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = theme.accentColor
                                )
                                Text(
                                    text = "Clear filter",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = theme.textSecondary,
                                    modifier = Modifier.clickable { viewModel.setSelectedTagFilter(null) }
                                )
                            }
                        }

                        items(tagFilteredEntries, key = { "tag_${it.id}" }) { entry ->
                            SearchResultCard(
                                entry = entry,
                                onClick = {
                                    val diary = diaries.find { it.id == entry.diaryId }
                                    if (diary != null) {
                                        viewModel.openDiary(diary)
                                        viewModel.loadEntry(entry)
                                    }
                                }
                            )
                        }
                    }

                    // Bookshelf Header
                    item(key = "bookshelf_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "YOUR JOURNALS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                fontFamily = FontFamily.Monospace,
                                color = theme.textSecondary
                            )

                            Text(
                                text = "${diaries.size} books",
                                fontSize = 12.sp,
                                color = theme.textSecondary.copy(alpha = 0.7f)
                            )
                        }
                    }

                    // Diaries List / Cards
                    items(diaries, key = { it.id }) { diary ->
                        val entriesForThis = allEntries.filter { it.diaryId == diary.id }
                        val lastDate = entriesForThis.maxByOrNull { it.updatedAt }?.date ?: "Empty"

                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                            )
                        ) {
                            DiaryBookshelfCard(
                                diary = diary,
                                entryCount = entriesForThis.size,
                                lastWritten = lastDate,
                                onClick = { viewModel.openDiary(diary) },
                                onEdit = { diaryToEdit = diary },
                                onDelete = { diaryToDelete = diary }
                            )
                        }
                    }

                    // "+ New Diary" Card
                    item(key = "new_diary_card") {
                        NewDiaryPlaceholderCard(
                            onClick = { viewModel.showNewDiaryDialog.value = true }
                        )
                    }
                }
            }
        },
        overlayContent = {
            // Floating Top Header + Floating Search Pill that refract scrolling cards behind them!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                OffgridTopHeader(
                    onOpenSearch = { showSearchInput = !showSearchInput },
                    onOpenThemeStudio = { viewModel.showThemeStudioDialog.value = true },
                    onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                    onOpenAccount = { viewModel.navigateTo(AppScreen.ACCOUNT) },
                    activeAccountUsername = activeAccount?.username
                )

                AnimatedVisibility(
                    visible = searchVisible,
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(),
                    exit = shrinkVertically(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
                    ) + fadeOut()
                ) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        cornerRadius = 22.dp,
                        refractStrength = 34f,
                        blurRadius = 11f,
                        lensZoom = 0.055f,
                        useForegroundBackdrop = true,
                        mosaicSlot = 5
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = theme.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { viewModel.setSearchQuery(it) },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = theme.textColor,
                                        fontSize = 14.sp
                                    ),
                                    cursorBrush = SolidColor(theme.accentColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("search_text_field"),
                                    decorationBox = { innerTextField ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search your entries...",
                                                fontSize = 13.5.sp,
                                                color = theme.textSecondary.copy(alpha = 0.65f)
                                            )
                                        }
                                        innerTextField()
                                    }
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                LiquidIconButton(
                                    onClick = { viewModel.setSearchQuery("") },
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear",
                                        tint = theme.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Liquid Glass Squircle "Write Today" Pill Button (refracts scrolling cards!)
            val fabTextColor = if (theme.isGlass) {
                theme.textColor
            } else if (theme.isDark) {
                Color(0xFF050A14)
            } else {
                Color.White
            }
            val fabTint = if (theme.isGlass) {
                theme.accentColor.copy(alpha = if (theme.isDark) 0.28f else 0.24f)
            } else {
                theme.accentColor
            }

            LiquidGlassButton(
                onClick = {
                    val defaultDiary = diaries.firstOrNull()
                    if (defaultDiary != null) {
                        viewModel.openDiary(defaultDiary)
                    } else {
                        viewModel.showNewDiaryDialog.value = true
                    }
                },
                cornerRadius = 22.dp,
                tintColor = fabTint,
                useForegroundBackdrop = true,
                mosaicSlot = 3,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 22.dp)
                    .testTag("write_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = if (theme.isGlass) theme.accentColor else fabTextColor,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Write Today",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = fabTextColor
                )
            }
        }
    )

    // Edit Diary Dialog
    diaryToEdit?.let { diary ->
        EditDiaryDialog(
            diary = diary,
            onDismiss = { diaryToEdit = null },
            onSave = { updated ->
                viewModel.updateDiary(updated)
                diaryToEdit = null
            }
        )
    }

    // Delete confirmation dialog
    diaryToDelete?.let { diary ->
        AlertDialog(
            onDismissRequest = { diaryToDelete = null },
            title = { Text("Delete “${diary.name}”?", fontWeight = FontWeight.Bold) },
            text = { Text("All entries inside this journal will be permanently removed from this device.") },
            confirmButton = {
                LiquidTextButton(
                    onClick = {
                        viewModel.deleteDiary(diary)
                        diaryToDelete = null
                    },
                    contentColor = MaterialTheme.colorScheme.error
                ) {
                    Text("Delete Journal", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                LiquidTextButton(onClick = { diaryToDelete = null }) {
                    Text("Cancel")
                }
            },
            containerColor = offgridDialogContainerColor(theme),
            shape = SquircleShape(26.dp)
        )
    }
}

@Composable
private fun DailyReflectionCard(
    appSettings: AppSettings,
    isGenerating: Boolean,
    onConfigureByok: () -> Unit,
    onRefresh: () -> Unit
) {
    val theme = LocalOffgridTheme.current

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("daily_reflection_card"),
        cornerRadius = 24.dp,
        mosaicSlot = 1
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DAILY REFLECTION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        color = theme.accentColor
                    )
                    Text("✨", fontSize = 12.sp)
                }

                if (appSettings.isByokConfigured) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = SquircleShape(12.dp),
                            color = theme.accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = appSettings.dailyAiReflectionAuthor.ifBlank { "Pepper (${appSettings.activeProviderLabel})" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.accentColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }

                        LiquidIconButton(
                            onClick = onRefresh,
                            cornerRadius = 10.dp,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("regenerate_reflection_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Regenerate daily reflection",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!appSettings.isByokConfigured) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Original daily reflections and thought-provoking journaling prompts are composed fresh each day by Pepper once you connect your AI key.",
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = theme.textSecondary
                    )

                    GlassPillChip(
                        onClick = onConfigureByok,
                        cornerRadius = 16.dp,
                        modifier = Modifier.testTag("connect_byok_reflection_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = null,
                            tint = theme.accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Set up BYOK (Gemini, Claude, Ollama)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.accentColor
                        )
                    }
                }
            } else if (isGenerating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = theme.accentColor
                    )
                    Text(
                        text = "Pepper is formulating your daily introspection with ${appSettings.activeProviderLabel}...",
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        color = theme.textSecondary
                    )
                }
            } else if (appSettings.dailyAiReflection.isNotBlank()) {
                Text(
                    text = appSettings.dailyAiReflection,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = theme.textColor
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Ready to generate today's introspection.",
                        fontSize = 13.sp,
                        color = theme.textSecondary
                    )
                    LiquidTextButton(onClick = onRefresh) {
                        Text("Generate Reflection", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TagFilterBar(
    tags: List<String>,
    selectedTag: String?,
    onSelectTag: (String) -> Unit
) {
    val theme = LocalOffgridTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("library_tag_filter_bar"),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Tag,
            contentDescription = null,
            tint = theme.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        tags.forEach { tag ->
            val selected = selectedTag == tag
            val shape = remember { SquircleShape(14.dp) }
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelectTag(tag) },
                interactionSource = interaction,
                shape = shape,
                color = if (selected) theme.accentColor.copy(alpha = 0.24f) else if (theme.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.68f),
                border = BorderStroke(
                    1.dp,
                    if (selected) theme.accentColor else theme.borderColor.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .liquidSpringPress(
                        interactionSource = interaction,
                        pressedScale = 0.88f,
                        hoveredScale = 1.06f
                    )
                    .testTag("library_tag_chip_$tag")
            ) {
                Text(
                    text = "#$tag",
                    fontFamily = theme.monoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) theme.accentColor else theme.textColor,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun WritingRhythmCard(
    streak: Int,
    totalWords: Int,
    heatmapDays: List<HeatmapDay>,
    selectedDay: HeatmapDay?,
    onSelectDay: (HeatmapDay?) -> Unit,
    allEntries: List<DiaryEntry>,
    onOpenEntry: (DiaryEntry) -> Unit,
    onWriteOnDate: (String) -> Unit
) {
    val theme = LocalOffgridTheme.current
    var showCalendarMode by remember { mutableStateOf(false) }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        cornerRadius = 24.dp,
        mosaicSlot = 2
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (showCalendarMode) "MONTHLY CALENDAR" else "WRITING RHYTHM",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        color = theme.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (streak > 0) {
                            Text(
                                text = "🔥 $streak day streak",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.accentColor
                            )
                        }
                        Text(
                            text = "${totalWords.formatWithCommas()} words",
                            fontSize = 11.sp,
                            color = theme.textSecondary
                        )
                    }
                }

                // [Heatmap | Calendar] Segmented Toggle
                Row(
                    modifier = Modifier
                        .clip(SquircleShape(14.dp))
                        .background(if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.paperVariant.copy(alpha = 0.72f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "Heatmap", true to "Calendar").forEach { (isCal, label) ->
                        val active = showCalendarMode == isCal
                        Surface(
                            onClick = { showCalendarMode = isCal },
                            shape = SquircleShape(11.dp),
                            color = if (active) theme.accentColor else Color.Transparent,
                            modifier = Modifier.testTag(if (isCal) "rhythm_mode_calendar" else "rhythm_mode_heatmap")
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (showCalendarMode) {
                MonthlyCalendarView(
                    allEntries = allEntries,
                    onOpenEntry = onOpenEntry,
                    onWriteOnDate = onWriteOnDate
                )
            } else {
                val weeks = remember(heatmapDays) {
                    heatmapDays.chunked(7)
                }
                val cellShape = remember { SquircleShape(4.5.dp) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState(initial = 1000)),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weeks.forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { day ->
                                val cellColor = when (day.level) {
                                    0 -> if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.4f)
                                    1 -> theme.accentColor.copy(alpha = 0.30f)
                                    2 -> theme.accentColor.copy(alpha = 0.55f)
                                    3 -> theme.accentColor.copy(alpha = 0.80f)
                                    else -> theme.accentColor
                                }
                                val cellInteraction = remember { MutableInteractionSource() }

                                Box(
                                    modifier = Modifier
                                        .size(13.5.dp)
                                        .liquidSpringPress(
                                            interactionSource = cellInteraction,
                                            pressedScale = 0.78f,
                                            hoveredScale = 1.22f
                                        )
                                        .clip(cellShape)
                                        .background(cellColor)
                                        .border(
                                            width = if (day.isToday) 1.5.dp else 0.dp,
                                            color = if (day.isToday) theme.textColor else Color.Transparent,
                                            shape = cellShape
                                        )
                                        .clickable(
                                            interactionSource = cellInteraction,
                                            indication = null
                                        ) { onSelectDay(if (selectedDay == day) null else day) }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedDay != null,
                    enter = expandVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    selectedDay?.let { day ->
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            AnimatedContent(
                                targetState = day,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "HeatmapDayContent"
                            ) { d ->
                                Text(
                                    text = "${d.date} • ${d.wordCount} words recorded",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = theme.accentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryBookshelfCard(
    diary: Diary,
    entryCount: Int,
    lastWritten: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val spineColor = remember(diary.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(diary.colorHex))
        } catch (_: Exception) {
            theme.accentColor
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        cornerRadius = 24.dp,
        mosaicSlot = diary.id.toInt() + 3,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Squircle spine accent marker
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(48.dp)
                    .clip(SquircleShape(5.dp))
                    .background(spineColor)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = diary.name,
                        fontFamily = theme.fontFamily,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (diary.password != null) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Password protected",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "$entryCount entr${if (entryCount == 1) "y" else "ies"}  •  Last: $lastWritten",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.5.sp,
                    color = theme.textSecondary
                )
            }

            Box {
                LiquidIconButton(
                    onClick = { menuExpanded = true },
                    cornerRadius = 12.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = theme.textSecondary.copy(alpha = 0.7f)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = offgridDialogContainerColor(theme),
                    shape = SquircleShape(18.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Journal", color = theme.textColor) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = theme.accentColor) }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Journal", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewDiaryPlaceholderCard(onClick: () -> Unit) {
    val theme = LocalOffgridTheme.current

    GlassSurface(
        onClick = onClick,
        cornerRadius = 24.dp,
        mosaicSlot = 5,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("new_diary_placeholder_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = theme.accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Create New Diary",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = theme.textColor
            )
        }
    }
}

@Composable
private fun SearchResultCard(
    entry: DiaryEntry,
    onClick: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val mood = remember(entry.mood) { OffgridMoods.findByIdOrLabel(entry.mood) }
    val tags = remember(entry.tagsJson, entry.title, entry.content) {
        EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content)
    }
    val hasAttachments = remember(entry.attachmentsJson) {
        EntryExtrasHelper.parseAttachments(entry.attachmentsJson).isNotEmpty()
    }
    val hasSketch = remember(entry.sketchJson) {
        EntryExtrasHelper.parseSketch(entry.sketchJson).isNotEmpty()
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        cornerRadius = 22.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (mood != null) {
                        Text(text = mood.emoji, fontSize = 14.sp)
                    }
                    Text(
                        text = entry.title.ifBlank { "Untitled Note" },
                        fontFamily = theme.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = theme.textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = entry.date,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = theme.accentColor
                )
            }

            if (entry.content.isNotBlank()) {
                Text(
                    text = entry.content.replace("\n", " ").trim(),
                    fontSize = 13.sp,
                    color = theme.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tags.isNotEmpty() || hasAttachments || hasSketch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasAttachments) {
                        Icon(
                            imageVector = Icons.Default.Photo,
                            contentDescription = "Has attached photo",
                            tint = theme.accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (hasSketch) {
                        Icon(
                            imageVector = Icons.Default.Brush,
                            contentDescription = "Has sketch",
                            tint = theme.accentSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    tags.take(4).forEach { tag ->
                        Text(
                            text = "#$tag",
                            fontFamily = theme.monoFontFamily,
                            fontSize = 11.sp,
                            color = theme.accentColor
                        )
                    }
                }
            }
        }
    }
}

private fun Int.formatWithCommas(): String {
    return String.format(java.util.Locale.US, "%,d", this)
}

