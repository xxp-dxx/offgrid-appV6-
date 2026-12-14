package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DiaryEntry
import com.example.data.EntryExtrasHelper
import com.example.data.EntryPhotoAttachment
import com.example.data.OffgridMoods
import com.example.data.SketchPoint
import com.example.data.SketchStroke
import com.example.ui.theme.LocalOffgridTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun MoodAndTagMetadataBar(
    selectedMoodId: String?,
    manualTags: List<String>,
    detectedHashtags: List<String>,
    attachmentCount: Int,
    sketchStrokeCount: Int,
    onSelectMood: (String?) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onOpenSketch: () -> Unit,
    modifier: Modifier = Modifier,
    isVoiceListening: Boolean = false,
    voicePartialText: String = "",
    onToggleVoice: (() -> Unit)? = null
) {
    val theme = LocalOffgridTheme.current
    val selectedMood = remember(selectedMoodId) { OffgridMoods.findByIdOrLabel(selectedMoodId) }
    var showMoodPicker by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }

    val allTags = remember(manualTags, detectedHashtags) {
        (manualTags + detectedHashtags).distinct()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mood pill button
            MetadataActionChip(
                text = selectedMood?.displayText ?: "Mood",
                icon = if (selectedMood == null) Icons.Default.Mood else null,
                isActive = selectedMood != null || showMoodPicker,
                onClick = { showMoodPicker = !showMoodPicker },
                tag = "entry_mood_toggle"
            )

            // Photo Picker pill (Zero-Permission Android Photo Picker)
            MetadataActionChip(
                text = if (attachmentCount > 0) "Photos ($attachmentCount)" else "+ Photo",
                icon = Icons.Default.AddPhotoAlternate,
                isActive = attachmentCount > 0,
                onClick = onPickPhoto,
                tag = "entry_add_photo_btn"
            )

            // Sketch Canvas pill
            MetadataActionChip(
                text = if (sketchStrokeCount > 0) "Sketch ✓" else "+ Sketch",
                icon = Icons.Default.Brush,
                isActive = sketchStrokeCount > 0,
                onClick = onOpenSketch,
                tag = "entry_open_sketch_btn"
            )

            // Voice-to-Journal Dictation pill
            if (onToggleVoice != null) {
                MetadataActionChip(
                    text = if (isVoiceListening) "Listening…" else "Voice",
                    icon = if (isVoiceListening) Icons.Default.Stop else Icons.Default.Mic,
                    isActive = isVoiceListening,
                    onClick = onToggleVoice,
                    tag = "entry_voice_btn"
                )
            }

            // Add Tag pill
            MetadataActionChip(
                text = "+ #Tag",
                icon = Icons.Default.Tag,
                isActive = false,
                onClick = { showAddTagDialog = true },
                tag = "entry_add_tag_btn"
            )

            // Active #tag chips
            allTags.forEach { tag ->
                val isManual = manualTags.contains(tag)
                val interactionSource = remember { MutableInteractionSource() }
                val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
                val jellyState = rememberJellyMorphState()
                val shape = remember(jellyState, isBrutalistRigid) {
                    LiquidJellyShape(12.dp, jellyState, isRigid = isBrutalistRigid, morphIntensity = 0.95f)
                }
                Surface(
                    onClick = {
                        if (isManual) onRemoveTag(tag)
                    },
                    enabled = isManual,
                    interactionSource = interactionSource,
                    shape = shape,
                    color = theme.accentSecondary.copy(alpha = if (theme.isDark) 0.18f else 0.13f),
                    border = BorderStroke(1.dp, theme.accentSecondary.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .liquidSpringPress(
                            interactionSource = interactionSource,
                            pressedScale = 0.88f,
                            hoveredScale = 1.05f,
                            jellyState = jellyState
                        )
                        .testTag("entry_tag_chip_$tag")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "#$tag",
                            fontFamily = theme.monoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.accentSecondary
                        )
                        if (isManual) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove tag $tag",
                                tint = theme.accentSecondary.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Voice Dictation Banner
        AnimatedVisibility(
            visible = isVoiceListening || voicePartialText.isNotBlank(),
            enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                shape = SquircleShape(14.dp),
                color = theme.accentColor.copy(alpha = if (theme.isDark) 0.16f else 0.10f),
                border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_dictation_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Listening for voice dictation",
                        tint = theme.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = voicePartialText.ifBlank { "Listening… speak naturally, tap Voice again to stop" },
                        fontSize = 12.sp,
                        fontStyle = if (voicePartialText.isBlank()) FontStyle.Italic else FontStyle.Normal,
                        color = theme.textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Expandable Mood Check-In Palette
        AnimatedVisibility(
            visible = showMoodPicker,
            enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 2.dp, bottom = 2.dp)
                    .testTag("mood_picker_row"),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OffgridMoods.all.forEach { mood ->
                    val selected = selectedMood?.id == mood.id
                    val interaction = remember { MutableInteractionSource() }
                    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
                    val jellyState = rememberJellyMorphState()
                    val pillShape = remember(jellyState, isBrutalistRigid) {
                        LiquidJellyShape(14.dp, jellyState, isRigid = isBrutalistRigid, morphIntensity = 1.0f)
                    }
                    Surface(
                        onClick = {
                            onSelectMood(mood.id)
                            showMoodPicker = false
                        },
                        interactionSource = interaction,
                        shape = pillShape,
                        color = if (selected) {
                            theme.accentColor.copy(alpha = if (theme.isDark) 0.30f else 0.22f)
                        } else if (theme.isDark) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            theme.paperVariant.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) theme.accentColor else theme.borderColor.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .liquidSpringPress(
                                interactionSource = interaction,
                                pressedScale = 0.85f,
                                hoveredScale = 1.07f,
                                jellyState = jellyState
                            )
                            .testTag("mood_option_${mood.id}")
                    ) {
                        Text(
                            text = mood.displayText,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) theme.accentColor else theme.textColor,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAddTagDialog) {
        AddTagDialog(
            onDismiss = { showAddTagDialog = false },
            onAdd = { raw ->
                onAddTag(raw)
                showAddTagDialog = false
            }
        )
    }
}

@Composable
private fun MetadataActionChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    isActive: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val theme = LocalOffgridTheme.current
    val interaction = remember { MutableInteractionSource() }
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(jellyState, isBrutalistRigid) {
        LiquidJellyShape(13.dp, jellyState, isRigid = isBrutalistRigid, morphIntensity = 1.0f)
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = shape,
        color = if (isActive) {
            theme.accentColor.copy(alpha = if (theme.isDark) 0.22f else 0.16f)
        } else if (theme.isDark) {
            Color.White.copy(alpha = 0.07f)
        } else {
            theme.paperVariant.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            1.dp,
            if (isActive) theme.accentColor.copy(alpha = 0.55f) else theme.borderColor.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .heightIn(min = 32.dp)
            .liquidSpringPress(
                interactionSource = interaction,
                pressedScale = 0.86f,
                hoveredScale = 1.06f,
                jellyState = jellyState
            )
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) theme.accentColor else theme.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                fontSize = 11.5.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isActive) theme.accentColor else theme.textColor
            )
        }
    }
}

@Composable
private fun AddTagDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    val theme = LocalOffgridTheme.current
    var rawTag by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add #Tag",
                fontWeight = FontWeight.Bold,
                color = theme.textColor
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tip: You can also write #hashtags directly anywhere in your journal entry.",
                    fontSize = 12.sp,
                    color = theme.textSecondary
                )
                OutlinedTextField(
                    value = rawTag,
                    onValueChange = { rawTag = it },
                    placeholder = { Text("e.g. gratitude, travel, dream") },
                    prefix = { Text("#", color = theme.accentColor, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    shape = SquircleShape(14.dp),
                    colors = offgridOutlinedTextFieldColors(theme),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_tag_text_input")
                )
            }
        },
        confirmButton = {
            LiquidButton(
                onClick = { onAdd(rawTag) },
                enabled = EntryExtrasHelper.normalizeTag(rawTag).isNotBlank(),
                modifier = Modifier.testTag("confirm_add_tag_btn")
            ) {
                Text("Add Tag")
            }
        },
        dismissButton = {
            LiquidTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(24.dp)
    )
}

@Composable
fun EntryPhotoStrip(
    attachments: List<EntryPhotoAttachment>,
    onRemoveAttachment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (attachments.isEmpty()) return
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    var previewAttachment by remember { mutableStateOf<EntryPhotoAttachment?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "ATTACHED MOMENTS (${attachments.size})",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = theme.textSecondary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            attachments.forEach { attachment ->
                val bitmap by produceState<Bitmap?>(initialValue = null, attachment.relativePath) {
                    value = withContext(Dispatchers.IO) {
                        EntryExtrasHelper.loadBitmapForPreview(context, attachment.relativePath, maxDimPx = 420)
                    }
                }
                val cardShape = remember { SquircleShape(16.dp) }

                Box(
                    modifier = Modifier
                        .size(width = 112.dp, height = 112.dp)
                        .clip(cardShape)
                        .background(if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.paperVariant)
                        .border(1.dp, theme.borderColor.copy(alpha = 0.4f), cardShape)
                        .clickable { previewAttachment = attachment }
                        .testTag("entry_photo_thumb_${attachment.id}")
                ) {
                    val bmp = bitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached journal photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Photo,
                                contentDescription = "Photo loading",
                                tint = theme.textSecondary.copy(alpha = 0.6f)
                            )
                        }
                    }

                    // Remove corner chip
                    Surface(
                        onClick = { onRemoveAttachment(attachment.id) },
                        shape = SquircleShape(10.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(24.dp)
                            .testTag("remove_photo_${attachment.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    previewAttachment?.let { selected ->
        FullScreenPhotoDialog(
            attachment = selected,
            onDismiss = { previewAttachment = null }
        )
    }
}

@Composable
fun FullScreenPhotoDialog(
    attachment: EntryPhotoAttachment,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalOffgridTheme.current
    val fullBitmap by produceState<Bitmap?>(initialValue = null, attachment.relativePath) {
        value = withContext(Dispatchers.IO) {
            EntryExtrasHelper.loadBitmapForPreview(context, attachment.relativePath, maxDimPx = 1400)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = SquircleShape(28.dp),
            color = offgridDialogContainerColor(theme),
            border = offgridDialogBorder(theme)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val bmp = fullBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Full screen photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = theme.accentColor,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                LiquidIconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close photo preview",
                        tint = theme.textColor
                    )
                }
            }
        }
    }
}

@Composable
fun SketchVectorCanvas(
    strokes: List<SketchStroke>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val color = Color(stroke.colorArgb.toInt())
            val strokePx = (stroke.strokeWidthDp * density).coerceAtLeast(2f)

            if (stroke.points.size == 1) {
                val p = stroke.points.first()
                drawCircle(
                    color = color,
                    radius = strokePx * 0.55f,
                    center = Offset(p.x * w, p.y * h)
                )
            } else {
                val path = Path().apply {
                    val first = stroke.points.first()
                    moveTo(first.x * w, first.y * h)
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        lineTo(pt.x * w, pt.y * h)
                    }
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
fun InlineSketchPreviewCard(
    strokes: List<SketchStroke>,
    onEditSketch: () -> Unit,
    onClearSketch: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (strokes.isEmpty()) return
    val theme = LocalOffgridTheme.current
    val shape = remember { SquircleShape(18.dp) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FIELD SKETCH",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = theme.textSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Edit",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.accentColor,
                    modifier = Modifier
                        .clickable { onEditSketch() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("edit_inline_sketch_btn")
                )
                Text(
                    text = "Clear",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .clickable { onClearSketch() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("clear_inline_sketch_btn")
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(shape)
                .background(if (theme.isDark) Color(0xFF0E1422) else Color(0xFFFCFBF8))
                .border(1.dp, theme.borderColor.copy(alpha = 0.45f), shape)
                .clickable { onEditSketch() }
                .testTag("inline_sketch_preview_box")
        ) {
            SketchVectorCanvas(
                strokes = strokes,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        }
    }
}

@Composable
fun SketchCanvasDialog(
    initialStrokes: List<SketchStroke>,
    onSaveStrokes: (List<SketchStroke>) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val inkPalette = remember(theme.isDark, theme.accentColor, theme.accentSecondary) {
        listOf(
            if (theme.isDark) Color(0xFFF8FAFC) else Color(0xFF1F2937),
            theme.accentColor,
            theme.accentSecondary,
            Color(0xFF10B981),
            Color(0xFFF59E0B),
            Color(0xFFEF4444)
        )
    }
    var selectedColor by remember { mutableStateOf(inkPalette.first()) }
    var selectedWidthDp by remember { mutableStateOf(3.5f) }
    val strokes = remember(initialStrokes) { mutableStateListOf<SketchStroke>().apply { addAll(initialStrokes) } }
    var activePoints by remember { mutableStateOf<List<SketchPoint>>(emptyList()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .testTag("sketch_canvas_dialog"),
            shape = SquircleShape(28.dp),
            color = offgridDialogContainerColor(theme),
            border = offgridDialogBorder(theme),
            tonalElevation = 12.dp
        ) {
            LiquidGlassBackground(theme = theme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            offgridDialogContainerColor(theme).copy(
                                alpha = if (theme.isGlass) 0.42f else 0.78f
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Field Sketch Pad",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor
                            )
                            Text(
                                text = "Draw freely — saved cleanly as vector strokes",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }
                        LiquidIconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("sketch_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close sketch pad", tint = theme.textColor)
                        }
                    }

                    // Ink Colors + Thickness
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            inkPalette.forEachIndexed { idx, color ->
                                val active = color == selectedColor
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(SquircleShape(10.dp))
                                        .background(color)
                                        .border(
                                            width = if (active) 2.5.dp else 1.dp,
                                            color = if (active) theme.accentColor else theme.borderColor.copy(alpha = 0.5f),
                                            shape = SquircleShape(10.dp)
                                        )
                                        .clickable { selectedColor = color }
                                        .testTag("sketch_color_$idx")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2.5f to "Fine", 5.0f to "Med", 9.0f to "Bold").forEach { (w, lbl) ->
                                val isSel = selectedWidthDp == w
                                Surface(
                                    onClick = { selectedWidthDp = w },
                                    shape = SquircleShape(10.dp),
                                    color = if (isSel) theme.accentColor.copy(alpha = 0.22f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (isSel) theme.accentColor else theme.borderColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) theme.accentColor else theme.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Drawing Canvas
                    val canvasShape = remember { SquircleShape(22.dp) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(canvasShape)
                            .background(if (theme.isDark) Color(0xFF0B111E) else Color(0xFFFFFDF9))
                            .border(1.2.dp, theme.borderColor.copy(alpha = 0.55f), canvasShape)
                            .testTag("sketch_drawing_surface")
                            .pointerInput(selectedColor, selectedWidthDp) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        activePoints = listOf(
                                            SketchPoint(
                                                x = (offset.x / w).coerceIn(0f, 1f),
                                                y = (offset.y / h).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val pt = SketchPoint(
                                            x = (change.position.x / w).coerceIn(0f, 1f),
                                            y = (change.position.y / h).coerceIn(0f, 1f)
                                        )
                                        activePoints = activePoints + pt
                                    },
                                    onDragEnd = {
                                        if (activePoints.isNotEmpty()) {
                                            strokes.add(
                                                SketchStroke(
                                                    colorArgb = selectedColor.toArgb().toLong() and 0xFFFFFFFFL,
                                                    strokeWidthDp = selectedWidthDp,
                                                    points = activePoints
                                                )
                                            )
                                            activePoints = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        activePoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        val previewStrokes = if (activePoints.isNotEmpty()) {
                            strokes.toList() + SketchStroke(
                                colorArgb = selectedColor.toArgb().toLong() and 0xFFFFFFFFL,
                                strokeWidthDp = selectedWidthDp,
                                points = activePoints
                            )
                        } else {
                            strokes.toList()
                        }

                        if (previewStrokes.isEmpty()) {
                            Text(
                                text = "Sketch a memory, diagram, or margin doodle...",
                                fontFamily = theme.fontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 14.sp,
                                color = theme.textSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        SketchVectorCanvas(
                            strokes = previewStrokes,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bottom Action Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidOutlinedButton(
                                onClick = {
                                    if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                                },
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier.testTag("sketch_undo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Undo", fontSize = 12.sp)
                            }

                            LiquidOutlinedButton(
                                onClick = { strokes.clear() },
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier.testTag("sketch_clear_btn")
                            ) {
                                Text("Clear", fontSize = 12.sp)
                            }
                        }

                        LiquidButton(
                            onClick = {
                                onSaveStrokes(strokes.toList())
                                onDismiss()
                            },
                            modifier = Modifier.testTag("sketch_save_btn")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Attach Sketch", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyCalendarView(
    allEntries: List<DiaryEntry>,
    onOpenEntry: (DiaryEntry) -> Unit,
    onWriteOnDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }

    var displayedYearMonth by remember {
        val cal = Calendar.getInstance()
        mutableStateOf(cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)) // 0-indexed month
    }
    var selectedDate by remember { mutableStateOf<String?>(todayStr) }

    val entriesByDate = remember(allEntries) { allEntries.groupBy { it.date } }

    val (year, monthIndex) = displayedYearMonth
    val monthHeaderLabel = remember(year, monthIndex) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val calendarCells = remember(year, monthIndex) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        // Monday = 0 .. Sunday = 6
        val firstDayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val cells = mutableListOf<String?>()
        repeat(firstDayOfWeek) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(String.format(Locale.US, "%04d-%02d-%02d", year, monthIndex + 1, day))
        }
        while (cells.size % 7 != 0) cells.add(null)
        cells.chunked(7)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_calendar_view"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Month navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidIconButton(
                onClick = {
                    val prevMonth = if (monthIndex == 0) (year - 1) to 11 else year to (monthIndex - 1)
                    displayedYearMonth = prevMonth
                },
                cornerRadius = 10.dp,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("calendar_prev_month")
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month", tint = theme.textColor)
            }

            Text(
                text = monthHeaderLabel,
                fontFamily = theme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = theme.textColor,
                modifier = Modifier.testTag("calendar_month_title")
            )

            LiquidIconButton(
                onClick = {
                    val nextMonth = if (monthIndex == 11) (year + 1) to 0 else year to (monthIndex + 1)
                    displayedYearMonth = nextMonth
                },
                cornerRadius = 10.dp,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("calendar_next_month")
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next month", tint = theme.textColor)
            }
        }

        // Weekday labels
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { dayName ->
                Text(
                    text = dayName,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.textSecondary.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Calendar grid
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            calendarCells.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    week.forEach { dateStr ->
                        if (dateStr == null) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val dayEntries = entriesByDate[dateStr].orEmpty()
                            val hasEntries = dayEntries.isNotEmpty()
                            val moodEmoji = dayEntries.firstOrNull { !it.mood.isNullOrBlank() }?.mood
                                ?.let { OffgridMoods.findByIdOrLabel(it)?.emoji }
                            val isSelected = selectedDate == dateStr
                            val isToday = dateStr == todayStr
                            val dayNumber = dateStr.takeLast(2).trimStart('0')
                            val cellShape = remember { SquircleShape(10.dp) }
                            val interaction = remember { MutableInteractionSource() }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .liquidSpringPress(
                                        interactionSource = interaction,
                                        pressedScale = 0.84f,
                                        hoveredScale = 1.08f
                                    )
                                    .clip(cellShape)
                                    .background(
                                        when {
                                            isSelected -> theme.accentColor.copy(alpha = if (theme.isDark) 0.34f else 0.25f)
                                            hasEntries -> theme.accentColor.copy(alpha = if (theme.isDark) 0.16f else 0.12f)
                                            theme.isDark -> Color.White.copy(alpha = 0.04f)
                                            else -> theme.paperVariant.copy(alpha = 0.42f)
                                        }
                                    )
                                    .border(
                                        width = if (isSelected || isToday) 1.3.dp else 0.dp,
                                        color = when {
                                            isSelected -> theme.accentColor
                                            isToday -> theme.textSecondary.copy(alpha = 0.7f)
                                            else -> Color.Transparent
                                        },
                                        shape = cellShape
                                    )
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = ripple(),
                                        onClick = { selectedDate = dateStr }
                                    )
                                    .testTag("calendar_day_$dateStr"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = dayNumber,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (hasEntries || isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) theme.accentColor else theme.textColor
                                    )
                                    if (moodEmoji != null) {
                                        Text(text = moodEmoji, fontSize = 9.sp, lineHeight = 10.sp)
                                    } else if (hasEntries) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(4.dp)
                                                .clip(SquircleShape(2.dp))
                                                .background(theme.accentColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day drawer
        selectedDate?.let { d ->
            val dayEntries = entriesByDate[d].orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SquircleShape(16.dp))
                    .background(if (theme.isDark) Color.White.copy(alpha = 0.06f) else theme.paperVariant.copy(alpha = 0.65f))
                    .padding(12.dp)
                    .testTag("calendar_selected_day_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$d • ${dayEntries.size} entr${if (dayEntries.size == 1) "y" else "ies"}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.accentColor
                    )

                    Text(
                        text = if (dayEntries.isEmpty()) "Write on this day →" else "+ Add / Open →",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.accentColor,
                        modifier = Modifier
                            .clickable {
                                if (dayEntries.size == 1) onOpenEntry(dayEntries.first())
                                else onWriteOnDate(d)
                            }
                            .testTag("calendar_write_on_date_btn")
                    )
                }

                dayEntries.forEach { entry ->
                    val moodOption = OffgridMoods.findByIdOrLabel(entry.mood)
                    Surface(
                        onClick = { onOpenEntry(entry) },
                        shape = SquircleShape(12.dp),
                        color = if (theme.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (moodOption != null) {
                                Text(text = moodOption.emoji, fontSize = 14.sp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title.ifBlank { "Untitled Note" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = theme.textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.content.isNotBlank()) {
                                    Text(
                                        text = entry.content.replace("\n", " ").trim(),
                                        fontSize = 11.5.sp,
                                        color = theme.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open entry",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnThisDayMemoryCard(
    entry: DiaryEntry,
    relativeLabel: String,
    diaryName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val mood = remember(entry.mood) { OffgridMoods.findByIdOrLabel(entry.mood) }
    val tags = remember(entry.tagsJson, entry.title, entry.content) {
        EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content)
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("on_this_day_card"),
        cornerRadius = 24.dp,
        mosaicSlot = 4,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = theme.accentSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "ON THIS DAY • ${relativeLabel.uppercase()}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = theme.accentSecondary
                    )
                }

                Text(
                    text = entry.date,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = theme.textSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = entry.title.ifBlank { "Memory from ${entry.date}" },
                    fontFamily = theme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = theme.textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (mood != null) {
                    Surface(
                        shape = SquircleShape(10.dp),
                        color = theme.accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = mood.displayText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = theme.accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (entry.content.isNotBlank()) {
                Text(
                    text = entry.content.replace("\n", " ").trim(),
                    fontFamily = theme.fontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = theme.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!diaryName.isNullOrBlank()) {
                        Text(
                            text = diaryName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = theme.textSecondary.copy(alpha = 0.85f)
                        )
                    }
                    tags.take(3).forEach { tag ->
                        Text(
                            text = "#$tag",
                            fontFamily = theme.monoFontFamily,
                            fontSize = 11.sp,
                            color = theme.accentColor
                        )
                    }
                }

                Text(
                    text = "Revisit →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.accentColor
                )
            }
        }
    }
}
