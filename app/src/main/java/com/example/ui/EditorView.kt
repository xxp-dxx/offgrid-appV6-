package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VoiceDictationController
import com.example.data.EntryExtrasHelper
import com.example.ui.components.EntriesSidebarDrawer
import com.example.ui.components.EntryPhotoStrip
import com.example.ui.components.GlassSurface
import com.example.ui.components.InlineSketchPreviewCard
import com.example.ui.components.LiquidGlassStage
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.LiquidOutlinedButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.MoodAndTagMetadataBar
import com.example.ui.components.SketchCanvasDialog
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun EditorView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedDiary by viewModel.selectedDiary.collectAsState()
    val diaryEntries by viewModel.diaryEntries.collectAsState()
    val selectedEntry by viewModel.selectedEntry.collectAsState()

    val entryTitle by viewModel.entryTitle.collectAsState()
    val entryContent by viewModel.entryContent.collectAsState()
    val entryDate by viewModel.entryDate.collectAsState()
    val lockUntilDate by viewModel.lockUntilDate.collectAsState()
    val entryMood by viewModel.entryMood.collectAsState()
    val entryTags by viewModel.entryTags.collectAsState()
    val entryAttachments by viewModel.entryAttachments.collectAsState()
    val entrySketchStrokes by viewModel.entrySketchStrokes.collectAsState()
    val saveStatus by viewModel.saveStatus.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSketchDialog by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }
    var voicePartialText by remember { mutableStateOf("") }

    val speechFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.appendVoiceTranscript(spoken)
            }
        }
    }

    val voiceController = remember(context) {
        VoiceDictationController(
            context = context,
            onListeningChanged = { listening -> isVoiceListening = listening },
            onPartialTranscript = { partial -> voicePartialText = partial },
            onFinalTranscript = { spoken -> viewModel.appendVoiceTranscript(spoken) },
            onError = { err ->
                if (err == "UNAVAILABLE") {
                    runCatching {
                        speechFallbackLauncher.launch(VoiceDictationController.buildActivityFallbackIntent())
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "No speech recognition service available on this device.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    DisposableEffect(voiceController) {
        onDispose { voiceController.release() }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceController.isSpeechServiceAvailable()) {
                voiceController.startListening()
            } else {
                runCatching {
                    speechFallbackLauncher.launch(VoiceDictationController.buildActivityFallbackIntent())
                }.onFailure {
                    Toast.makeText(
                        context,
                        "Speech recognition service unavailable on this device.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        } else {
            Toast.makeText(
                context,
                "Microphone permission is only needed when using Voice Dictation.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addPhotoFromPicker(uri)
        }
    }

    val documentImageFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addPhotoFromPicker(uri)
        }
    }

    val detectedHashtags = remember(entryTitle, entryContent) {
        EntryExtrasHelper.extractHashtags("$entryTitle\n$entryContent")
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val isSealed = remember(lockUntilDate) {
        if (lockUntilDate == null) false
        else {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val today = sdf.format(Date())
            lockUntilDate!! > today
        }
    }

    val wordCount = remember(entryContent, entryTitle) {
        (entryTitle + " " + entryContent).trim().split("\\s+".toRegex()).filter { it.isNotBlank() }.size
    }

    val readTimeMinutes = remember(wordCount) {
        maxOf(1, (wordCount / 200.0).toInt())
    }

    val editorFontFamily = remember(selectedDiary?.fontStyle, theme.fontFamily, theme.monoFontFamily) {
        when (selectedDiary?.fontStyle) {
            "Space Grotesk" -> SpaceGroteskFontFamily
            "Monospace" -> theme.monoFontFamily
            "Sans" -> FontFamily.SansSerif
            else -> theme.fontFamily
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerShape = SquircleShape(28.dp)
            ) {
                EntriesSidebarDrawer(
                    diary = selectedDiary,
                    entries = diaryEntries,
                    selectedEntryId = selectedEntry?.id,
                    appSettings = appSettings,
                    onSelectEntry = { entry ->
                        viewModel.loadEntry(entry)
                        scope.launch { drawerState.close() }
                    },
                    onNewEntry = {
                        viewModel.createNewEntryForToday()
                        scope.launch { drawerState.close() }
                    },
                    onOpenZine = {
                        scope.launch { drawerState.close() }
                        viewModel.showMonthlyZineDialog.value = true
                    },
                    onOpenImport = {
                        scope.launch { drawerState.close() }
                        viewModel.showJsonImportDialog.value = true
                    },
                    onOpenByok = {
                        scope.launch { drawerState.close() }
                        viewModel.showByokDialog.value = true
                    },
                    onClose = { scope.launch { drawerState.close() } }
                )
            }
        }
    ) {
        LiquidGlassStage(
            theme = theme,
            modifier = modifier,
            backdropContent = {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isSealed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 122.dp)
                        ) {
                            TimeCapsuleSealedShield(
                                unlockDate = lockUntilDate ?: "",
                                onAdjustLock = { viewModel.showTimeCapsuleDialog.value = true }
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 18.dp, end = 18.dp, top = 128.dp, bottom = 24.dp)
                        ) {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 26.dp,
                                mosaicSlot = 2
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 22.dp, vertical = 20.dp)
                                ) {
                                    // Title Input
                                    BasicTextField(
                                        value = entryTitle,
                                        onValueChange = { viewModel.updateTitle(it) },
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences
                                        ),
                                        textStyle = TextStyle(
                                            fontFamily = editorFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 24.sp,
                                            lineHeight = 32.sp,
                                            color = theme.textColor
                                        ),
                                        cursorBrush = SolidColor(theme.accentColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp)
                                            .testTag("entry_title_input"),
                                        decorationBox = { innerTextField ->
                                            if (entryTitle.isEmpty()) {
                                                Text(
                                                    text = "Title for today...",
                                                    fontFamily = editorFontFamily,
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = 24.sp,
                                                    color = theme.textSecondary.copy(alpha = 0.4f)
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )

                                    // Mood, #Tags, Photo Picker, Sketch, Voice Dictation Bar
                                    MoodAndTagMetadataBar(
                                        selectedMoodId = entryMood,
                                        manualTags = entryTags,
                                        detectedHashtags = detectedHashtags,
                                        attachmentCount = entryAttachments.size,
                                        sketchStrokeCount = entrySketchStrokes.size,
                                        onSelectMood = { viewModel.updateMood(it) },
                                        onAddTag = { viewModel.addTag(it) },
                                        onRemoveTag = { viewModel.removeTag(it) },
                                        onPickPhoto = {
                                            runCatching {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }.onFailure {
                                                runCatching {
                                                    documentImageFallbackLauncher.launch(arrayOf("image/*"))
                                                }.onFailure {
                                                    Toast.makeText(
                                                        context,
                                                        "No photo picker app is available on this device.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        onOpenSketch = { showSketchDialog = true },
                                        isVoiceListening = isVoiceListening,
                                        voicePartialText = voicePartialText,
                                        onToggleVoice = {
                                            if (isVoiceListening) {
                                                voiceController.stopListening()
                                            } else {
                                                val hasMic = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (hasMic) {
                                                    if (voiceController.isSpeechServiceAvailable()) {
                                                        voiceController.startListening()
                                                    } else {
                                                        runCatching {
                                                            speechFallbackLauncher.launch(
                                                                VoiceDictationController.buildActivityFallbackIntent()
                                                            )
                                                        }.onFailure {
                                                            Toast.makeText(
                                                                context,
                                                                "Speech recognition service unavailable on this device.",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                } else {
                                                    runCatching {
                                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }.onFailure {
                                                        Toast.makeText(
                                                            context,
                                                            "Could not request microphone permission on this device.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )

                                    HorizontalDivider(
                                        color = if (theme.isDark) Color.White.copy(alpha = 0.10f) else theme.borderColor.copy(alpha = 0.35f),
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )

                                    if (entryAttachments.isNotEmpty()) {
                                        EntryPhotoStrip(
                                            attachments = entryAttachments,
                                            onRemoveAttachment = { viewModel.removePhotoAttachment(it) },
                                            modifier = Modifier.padding(bottom = 16.dp)
                                        )
                                    }

                                    if (entrySketchStrokes.isNotEmpty()) {
                                        InlineSketchPreviewCard(
                                            strokes = entrySketchStrokes,
                                            onEditSketch = { showSketchDialog = true },
                                            onClearSketch = { viewModel.updateSketchStrokes(emptyList()) },
                                            modifier = Modifier.padding(bottom = 16.dp)
                                        )
                                    }

                                    // Content Editor
                                    BasicTextField(
                                        value = entryContent,
                                        onValueChange = { viewModel.updateContent(it) },
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences
                                        ),
                                        textStyle = TextStyle(
                                            fontFamily = editorFontFamily,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 16.5.sp,
                                            lineHeight = 28.sp,
                                            color = theme.textColor
                                        ),
                                        cursorBrush = SolidColor(theme.accentColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 110.dp)
                                            .testTag("entry_content_input"),
                                        decorationBox = { innerTextField ->
                                            if (entryContent.isEmpty()) {
                                                Text(
                                                    text = "What is moving through your mind today?\n\nWrite freely—everything stays securely on your device.\n\nTip: Use #tags inline, attach photos or sketches, or tap ☰ for all entries.",
                                                    fontFamily = editorFontFamily,
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = 16.sp,
                                                    lineHeight = 28.sp,
                                                    color = theme.textSecondary.copy(alpha = 0.45f)
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )

                                    Spacer(modifier = Modifier.height(120.dp))
                                }
                            }
                        }
                    }
                }
            },
            overlayContent = {
                // Floating Liquid Glass Editor Chrome that genuinely refracts journal text passing behind it!
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    cornerRadius = 26.dp,
                    refractStrength = 38f,
                    blurRadius = 11f,
                    lensZoom = 0.065f,
                    useForegroundBackdrop = true,
                    mosaicSlot = 0
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top control bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                LiquidIconButton(
                                    onClick = {
                                        viewModel.saveCurrentEntry()
                                        viewModel.navigateTo(AppScreen.LIBRARY)
                                    },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("back_to_library_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to library",
                                        tint = theme.textColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                LiquidIconButton(
                                    onClick = {
                                        scope.launch {
                                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                        }
                                    },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("open_entries_sidebar_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Entries Sidebar",
                                        tint = theme.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(modifier = Modifier.padding(start = 4.dp)) {
                                    Text(
                                        text = selectedDiary?.name ?: "Journal",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = theme.textColor
                                    )
                                    Text(
                                        text = saveStatus.ifBlank { "Auto-saving" },
                                        fontSize = 11.sp,
                                        color = theme.textSecondary.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            // Action buttons
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Date picker squircle pill
                                val dateInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = {
                                        val cal = Calendar.getInstance()
                                        val dpd = DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                val formatted = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                                viewModel.updateDate(formatted)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        )
                                        dpd.show()
                                    },
                                    interactionSource = dateInteraction,
                                    shape = SquircleShape(14.dp),
                                    color = theme.accentColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.liquidSpringPress(
                                        interactionSource = dateInteraction,
                                        pressedScale = 0.88f,
                                        hoveredScale = 1.06f
                                    )
                                ) {
                                    Text(
                                        text = entryDate,
                                        fontFamily = theme.monoFontFamily,
                                        fontSize = 11.sp,
                                        color = theme.accentColor,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }

                                // Flow State (Zen mode)
                                LiquidIconButton(
                                    onClick = { viewModel.navigateTo(AppScreen.FLOW_STATE) },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("flow_state_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fullscreen,
                                        contentDescription = "Flow State Zen Mode",
                                        tint = theme.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Time Capsule
                                LiquidIconButton(
                                    onClick = { viewModel.showTimeCapsuleDialog.value = true },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("time_capsule_button")
                                ) {
                                    Icon(
                                        imageVector = if (lockUntilDate != null) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = "Time Capsule",
                                        tint = if (lockUntilDate != null) theme.accentSecondary else theme.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Pepper AI
                                LiquidIconButton(
                                    onClick = { viewModel.togglePepper(true) },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("pepper_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = "Pepper Companion",
                                        tint = theme.accentColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Delete
                                LiquidIconButton(
                                    onClick = { showDeleteConfirm = true },
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete entry",
                                        tint = theme.textSecondary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        // Formatting Toolbar (Bouncy Squircle Chips)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FormatChip(label = "B", title = "Bold") {
                                viewModel.applyFormatting("**")
                            }
                            FormatChip(label = "I", title = "Italic", isItalic = true) {
                                viewModel.applyFormatting("*")
                            }
                            FormatChip(label = "• List", title = "Bullet List") {
                                viewModel.applyFormatting("\n• ", "")
                            }
                            FormatChip(label = "“ Quote", title = "Blockquote") {
                                viewModel.applyFormatting("\n> ", "")
                            }
                            FormatChip(label = "</>", title = "Code") {
                                viewModel.applyFormatting("`")
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Text(
                                text = "$wordCount w • ~$readTimeMinutes min",
                                fontFamily = theme.monoFontFamily,
                                fontSize = 11.sp,
                                color = theme.textSecondary.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this entry?", fontWeight = FontWeight.Bold) },
            text = { Text("This entry will be permanently removed from your journal.") },
            confirmButton = {
                LiquidTextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCurrentEntry()
                    },
                    contentColor = MaterialTheme.colorScheme.error
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                LiquidTextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
            containerColor = offgridDialogContainerColor(theme),
            shape = SquircleShape(26.dp)
        )
    }

    if (showSketchDialog) {
        SketchCanvasDialog(
            initialStrokes = entrySketchStrokes,
            onSaveStrokes = { strokes -> viewModel.updateSketchStrokes(strokes) },
            onDismiss = { showSketchDialog = false }
        )
    }
}

@Composable
private fun FormatChip(
    label: String,
    title: String,
    isItalic: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = com.example.ui.components.rememberJellyMorphState()
    val shape = remember(jellyState, isBrutalistRigid) {
        com.example.ui.components.LiquidJellyShape(12.dp, jellyState, isRigid = isBrutalistRigid, morphIntensity = 1.0f)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = if (theme.isDark) Color.White.copy(alpha = 0.10f) else theme.paperVariant.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (theme.isDark) Color.White.copy(alpha = 0.18f) else theme.borderColor.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .height(28.dp)
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.84f,
                hoveredScale = 1.09f,
                jellyState = jellyState
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                color = theme.textColor
            )
        }
    }
}

@Composable
private fun TimeCapsuleSealedShield(
    unlockDate: String,
    onAdjustLock: () -> Unit
) {
    val theme = LocalOffgridTheme.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(SquircleShape(22.dp))
                        .background(theme.accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = theme.accentColor,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "A Message to Future You",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = theme.textColor
                )

                Text(
                    text = "This entry is sealed until $unlockDate. You entrusted these words to time—trust the process and let it rest.",
                    fontFamily = theme.fontFamily,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = theme.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                LiquidOutlinedButton(
                    onClick = onAdjustLock,
                    cornerRadius = 18.dp,
                    borderColor = theme.accentColor
                ) {
                    Text("Adjust or Remove Lock", color = theme.accentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

