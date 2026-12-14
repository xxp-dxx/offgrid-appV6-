package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.Diary
import com.example.data.DiaryEntry
import com.example.data.EntryExtrasHelper
import com.example.data.OffgridMoods
import com.example.data.PdfExporter
import com.example.ui.theme.LocalOffgridTheme
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.content.FileProvider

@Composable
fun EntriesSidebarDrawer(
    diary: Diary?,
    entries: List<DiaryEntry>,
    selectedEntryId: Long?,
    appSettings: AppSettings,
    onSelectEntry: (DiaryEntry) -> Unit,
    onNewEntry: () -> Unit,
    onOpenZine: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenByok: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredEntries = remember(entries, searchQuery) {
        if (searchQuery.isBlank()) entries
        else entries.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.content.contains(searchQuery, ignoreCase = true) ||
            it.date.contains(searchQuery, ignoreCase = true) ||
            it.tagsJson.contains(searchQuery, ignoreCase = true) ||
            (it.mood?.contains(searchQuery, ignoreCase = true) == true)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(320.dp)
            .testTag("entries_sidebar"),
        shape = SquircleShape(28.dp),
        color = offgridDialogContainerColor(theme),
        border = offgridDialogBorder(theme),
        tonalElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(SquircleShape(5.dp))
                            .background(
                                diary?.colorHex?.let {
                                    try { Color(android.graphics.Color.parseColor(it)) } catch (_: Exception) { theme.accentColor }
                                } ?: theme.accentColor
                            )
                    )
                    Column {
                        Text(
                            text = diary?.name ?: "Current Journal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = theme.textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entries.size} entries recorded",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.textSecondary
                        )
                    }
                }

                LiquidIconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close entries sidebar",
                        tint = theme.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action: + New Entry button
            LiquidButton(
                onClick = onNewEntry,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sidebar_new_entry_button"),
                cornerRadius = 18.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "New Entry",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sidebar Features Toolbar: Monthly Zine, Export PDF, Export JSON, Import
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Monthly Zine
                SidebarToolChip(
                    icon = Icons.Default.AutoStories,
                    label = "Zine",
                    onClick = onOpenZine,
                    tag = "sidebar_zine_button"
                )

                // 2. Export PDF
                SidebarToolChip(
                    icon = Icons.Default.PictureAsPdf,
                    label = "PDF",
                    onClick = {
                        if (entries.isEmpty()) {
                            Toast.makeText(context, "No entries to export.", Toast.LENGTH_SHORT).show()
                            return@SidebarToolChip
                        }
                        val pdf = PdfExporter.exportEntriesToPdf(
                            context = context,
                            diaryTitle = diary?.name ?: "Personal Journal",
                            entries = entries
                        )
                        if (pdf != null) {
                            PdfExporter.sharePdfFile(context, pdf, "${diary?.name ?: "Offgrid"} PDF Export")
                        }
                    },
                    tag = "sidebar_export_pdf_button"
                )

                // 3. Export JSON
                SidebarToolChip(
                    icon = Icons.Default.FileDownload,
                    label = "Export JSON",
                    onClick = {
                        exportEntriesJson(context, diary, entries)
                    },
                    tag = "sidebar_export_json_button"
                )

                // 4. Import / Web Parser
                SidebarToolChip(
                    icon = Icons.Default.FileUpload,
                    label = "Import",
                    onClick = onOpenImport,
                    tag = "sidebar_import_button"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search filter field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search this diary...",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textSecondary.copy(alpha = 0.6f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = theme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        LiquidIconButton(onClick = { searchQuery = "" }, cornerRadius = 12.dp) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = SquircleShape(16.dp),
                colors = offgridOutlinedTextFieldColors(theme),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sidebar_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Entries List
            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching entries" else "No entries yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val isSelected = entry.id == selectedEntryId
                        SidebarEntryItem(
                            entry = entry,
                            isSelected = isSelected,
                            onClick = { onSelectEntry(entry) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom BYOK Status indicator & Quick Access
            val byokShape = remember { SquircleShape(15.dp) }
            val byokInteraction = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidSpringPress(
                        interactionSource = byokInteraction,
                        pressedScale = 0.96f,
                        hoveredScale = 1.02f
                    )
                    .clip(byokShape)
                    .clickable(
                        interactionSource = byokInteraction,
                        indication = ripple(),
                        onClick = onOpenByok
                    )
                    .testTag("sidebar_byok_status"),
                shape = byokShape,
                color = if (appSettings.isByokConfigured) theme.accentColor.copy(alpha = 0.12f) else theme.borderColor.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, if (appSettings.isByokConfigured) theme.accentColor.copy(alpha = 0.35f) else Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (appSettings.isByokConfigured) Icons.Default.Psychology else Icons.Default.VpnKey,
                        contentDescription = null,
                        tint = if (appSettings.isByokConfigured) theme.accentColor else theme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (appSettings.isByokConfigured) "AI: ${appSettings.activeProviderLabel}" else "AI: Not Configured",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.textColor
                        )
                        Text(
                            text = if (appSettings.isByokConfigured) appSettings.activeModelLabel else "Tap to connect BYOK",
                            fontSize = 10.sp,
                            color = theme.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = theme.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    val theme = LocalOffgridTheme.current
    val chipShape = remember { SquircleShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.90f,
                hoveredScale = 1.055f
            )
            .clip(chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag(tag),
        shape = chipShape,
        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (theme.isDark) Color.White.copy(alpha = 0.16f) else theme.borderColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = theme.textColor
            )
        }
    }
}

@Composable
private fun SidebarEntryItem(
    entry: DiaryEntry,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val wordCount = remember(entry.content) {
        if (entry.content.isBlank()) 0
        else entry.content.trim().split("\\s+".toRegex()).size
    }
    val mood = remember(entry.mood) { OffgridMoods.findByIdOrLabel(entry.mood) }
    val tags = remember(entry.tagsJson, entry.title, entry.content) {
        EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content)
    }
    val hasPhotos = remember(entry.attachmentsJson) {
        EntryExtrasHelper.parseAttachments(entry.attachmentsJson).isNotEmpty()
    }
    val hasSketch = remember(entry.sketchJson) {
        EntryExtrasHelper.parseSketch(entry.sketchJson).isNotEmpty()
    }

    val cardShape = remember { SquircleShape(16.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.96f,
                hoveredScale = 1.02f
            )
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag("sidebar_entry_${entry.id}"),
        shape = cardShape,
        color = when {
            isSelected -> theme.accentColor.copy(alpha = if (theme.isDark) 0.22f else 0.16f)
            theme.isDark -> Color.White.copy(alpha = 0.04f)
            else -> theme.paperVariant.copy(alpha = 0.50f)
        },
        border = BorderStroke(
            1.dp,
            if (isSelected) theme.accentColor else if (theme.isDark) Color.White.copy(alpha = 0.08f) else Color.Transparent
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = entry.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) theme.accentColor else theme.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    if (mood != null) {
                        Text(text = mood.emoji, fontSize = 12.sp)
                    }
                    if (hasPhotos) {
                        Icon(
                            imageVector = Icons.Default.Photo,
                            contentDescription = "Has photo",
                            tint = theme.accentColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    if (hasSketch) {
                        Icon(
                            imageVector = Icons.Default.Brush,
                            contentDescription = "Has sketch",
                            tint = theme.accentSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                if (entry.lockUntilDate != null) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Sealed capsule",
                        tint = theme.accentSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                } else {
                    Text(
                        text = "$wordCount w",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = entry.title.ifBlank { "Untitled Entry" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = theme.textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (entry.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.content.replace("\n", " "),
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tags.take(3).joinToString(" ") { "#$it" },
                    fontFamily = theme.monoFontFamily,
                    fontSize = 10.sp,
                    color = theme.accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun exportEntriesJson(context: Context, diary: Diary?, entries: List<DiaryEntry>) {
    try {
        val root = JSONObject()
        root.put("app", "Offgrid")
        root.put("version", "2.0")
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault()).format(Date()))

        if (diary != null) {
            val dObj = JSONObject().apply {
                put("id", diary.id)
                put("name", diary.name)
                put("colorHex", diary.colorHex)
            }
            root.put("diary", dObj)
        }

        val entriesArray = JSONArray()
        entries.forEach { entry ->
            val eObj = JSONObject().apply {
                put("id", entry.id)
                put("diaryId", entry.diaryId)
                put("date", entry.date)
                put("title", entry.title)
                put("content", entry.content)
                if (entry.lockUntilDate != null) put("lockUntilDate", entry.lockUntilDate)
                if (!entry.mood.isNullOrBlank()) put("mood", entry.mood)
                val tags = EntryExtrasHelper.effectiveTags(entry.tagsJson, entry.title, entry.content)
                if (tags.isNotEmpty()) put("tags", JSONArray(tags))
                if (entry.sketchJson.isNotBlank()) put("sketchJson", entry.sketchJson)
                put("isDraft", entry.isDraft)
            }
            entriesArray.put(eObj)
        }
        root.put("entries", entriesArray)

        val jsonStr = root.toString(2)

        // Copy to clipboard
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Offgrid JSON Export", jsonStr))

        // Save file to cache and share
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()
        val file = File(exportDir, "Offgrid_Export_${System.currentTimeMillis()}.json")
        val fos = FileOutputStream(file)
        fos.write(jsonStr.toByteArray())
        fos.flush()
        fos.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Offgrid Journal JSON Export")
            putExtra(Intent.EXTRA_TEXT, "Offgrid journal export attached. Also copied to clipboard!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share JSON Export"))
        Toast.makeText(context, "JSON exported & copied to clipboard!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "JSON Export error: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
