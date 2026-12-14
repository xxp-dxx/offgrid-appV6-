package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Diary
import com.example.data.DiaryEntry
import com.example.data.EntryExtrasHelper
import com.example.data.OffgridMoods
import com.example.data.PdfExporter
import com.example.ui.theme.LocalOffgridTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonthlyZineDialog(
    diary: Diary?,
    allEntries: List<DiaryEntry>,
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current

    // Group entries by Year-Month (e.g. "2026-09")
    val monthsAvailable = remember(allEntries) {
        allEntries
            .map { it.date.take(7) }
            .filter { it.length == 7 && it.contains("-") }
            .distinct()
            .sortedDescending()
    }

    val currentMonth = remember {
        SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    var selectedMonth by remember {
        mutableStateOf(if (monthsAvailable.contains(currentMonth)) currentMonth else monthsAvailable.firstOrNull() ?: currentMonth)
    }

    val monthEntries = remember(allEntries, selectedMonth) {
        allEntries.filter { it.date.startsWith(selectedMonth) }.sortedBy { it.date }
    }

    val totalWords = remember(monthEntries) {
        monthEntries.sumOf { e ->
            if (e.content.isBlank()) 0 else e.content.trim().split("\\s+".toRegex()).size
        }
    }

    val monthFormatted = remember(selectedMonth) {
        try {
            val d = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(selectedMonth)
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(d ?: Date())
        } catch (_: Exception) {
            selectedMonth
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 24.dp)
                .testTag("monthly_zine_dialog"),
            shape = SquircleShape(28.dp),
            color = offgridDialogContainerColor(theme),
            border = offgridDialogBorder(theme),
            tonalElevation = 10.dp
        ) {
            LiquidGlassBackground(theme = theme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            offgridDialogContainerColor(theme).copy(
                                alpha = if (theme.isGlass) 0.36f else 0.72f
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                // Top Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidIconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close",
                                tint = theme.textColor
                            )
                        }
                        Column {
                            Text(
                                text = "Monthly Zine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor
                            )
                            Text(
                                text = "${diary?.name ?: "Personal Journal"} • $monthFormatted",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.accentColor
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Export PDF
                        LiquidIconButton(
                            onClick = {
                                if (monthEntries.isEmpty()) {
                                    Toast.makeText(context, "No entries in this month.", Toast.LENGTH_SHORT).show()
                                    return@LiquidIconButton
                                }
                                val pdfFile = PdfExporter.exportEntriesToPdf(
                                    context = context,
                                    diaryTitle = "${diary?.name ?: "Offgrid"} — $monthFormatted Zine",
                                    entries = monthEntries
                                )
                                if (pdfFile != null) {
                                    PdfExporter.sharePdfFile(context, pdfFile, "$monthFormatted Zine PDF")
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Export Zine PDF",
                                tint = theme.accentColor
                            )
                        }

                        // Copy Markdown
                        LiquidIconButton(
                            onClick = {
                                val md = buildString {
                                    append("# ${diary?.name ?: "Journal"} — $monthFormatted Zine\n\n")
                                    append("*Total Words: $totalWords • Total Entries: ${monthEntries.size}*\n\n---\n\n")
                                    monthEntries.forEach { entry ->
                                        append("### ${entry.date} — ${entry.title.ifBlank { "Untitled" }}\n\n")
                                        append("${entry.content}\n\n---\n\n")
                                    }
                                }
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Monthly Zine", md))
                                Toast.makeText(context, "Zine copied as Markdown!", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Markdown",
                                tint = theme.textColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Month Selector Pills if multiple months available
                if (monthsAvailable.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        monthsAvailable.take(4).forEach { m ->
                            val isSelected = m == selectedMonth
                            val pillShape = remember { SquircleShape(14.dp) }
                            val interactionSource = remember { MutableInteractionSource() }
                            Surface(
                                shape = pillShape,
                                color = if (isSelected) theme.accentColor else theme.accentColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, if (isSelected) theme.accentColor else Color.Transparent),
                                modifier = Modifier
                                    .liquidSpringPress(
                                        interactionSource = interactionSource,
                                        pressedScale = 0.90f,
                                        hoveredScale = 1.06f
                                    )
                                    .clip(pillShape)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(),
                                        onClick = { selectedMonth = m }
                                    )
                            ) {
                                Text(
                                    text = m,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Zine Scrollable Booklet Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Zine Cover Card
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        mosaicSlot = 0
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "OFFGRID LITERARY PRESS",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = theme.accentColor
                            )

                            Text(
                                text = monthFormatted.uppercase(),
                                fontFamily = FontFamily.Serif,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor,
                                letterSpacing = 1.sp
                            )

                            Text(
                                text = diary?.name ?: "Private Journal",
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                fontSize = 15.sp,
                                color = theme.textSecondary
                            )

                            HorizontalDivider(
                                color = theme.borderColor.copy(alpha = 0.3f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ZineStat(label = "ENTRIES", value = "${monthEntries.size}")
                                ZineStat(label = "WORDS", value = "$totalWords")
                                ZineStat(label = "READ TIME", value = "${maxOf(1, totalWords / 200)}m")
                            }
                        }
                    }

                    if (monthEntries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No entries recorded in $monthFormatted.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = theme.textSecondary
                            )
                        }
                    } else {
                        // Entries rendered like literary zine chapters
                        monthEntries.forEachIndexed { index, entry ->
                            val mood = remember(entry.mood) { OffgridMoods.findByIdOrLabel(entry.mood) }
                            val tags = remember(entry.tagsJson, entry.title, entry.content) {
                                EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content)
                            }
                            val strokes = remember(entry.sketchJson) {
                                EntryExtrasHelper.parseSketch(entry.sketchJson)
                            }

                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                mosaicSlot = index + 1
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "CHAPTER ${index + 1} • ${entry.date}",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = theme.accentColor
                                            )
                                            if (mood != null) {
                                                Text(
                                                    text = mood.displayText,
                                                    fontSize = 11.sp,
                                                    color = theme.accentSecondary
                                                )
                                            }
                                        }

                                        val w = if (entry.content.isBlank()) 0 else entry.content.trim().split("\\s+".toRegex()).size
                                        Text(
                                            text = "$w words",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = theme.textSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = entry.title.ifBlank { "Untitled Entry" },
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.textColor
                                    )

                                    if (tags.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = tags.joinToString("  ") { "#$it" },
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            color = theme.accentColor
                                        )
                                    }

                                    if (strokes.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(SquircleShape(14.dp))
                                                .background(if (theme.isDark) Color(0xFF0E1422) else Color(0xFFFCFBF8))
                                                .padding(8.dp)
                                        ) {
                                            SketchVectorCanvas(
                                                strokes = strokes,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = entry.content.ifBlank { "(No content)" },
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 14.5.sp,
                                        lineHeight = 22.sp,
                                        color = theme.textColor.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
            }
        }
    }
}

@Composable
private fun ZineStat(label: String, value: String) {
    val theme = LocalOffgridTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = theme.textColor,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = label,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            color = theme.textSecondary,
            fontFamily = FontFamily.Monospace
        )
    }
}
