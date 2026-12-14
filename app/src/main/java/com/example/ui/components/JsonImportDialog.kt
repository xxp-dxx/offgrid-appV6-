package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Diary
import com.example.data.JsonImportParser
import com.example.data.ParsedImportResult
import com.example.ui.theme.LocalOffgridTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun JsonImportDialog(
    targetDiary: Diary?,
    availableDiaries: List<Diary>,
    onImport: (ParsedImportResult) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current

    var jsonInput by remember { mutableStateOf("") }
    var parseResult by remember { mutableStateOf<ParsedImportResult?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var isReadingFile by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    isReadingFile = true
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BufferedReader(InputStreamReader(stream)).use { reader ->
                                reader.readText()
                            }
                        }
                    }
                    if (!content.isNullOrBlank()) {
                        jsonInput = content
                        selectedFileName = uri.lastPathSegment ?: "Selected File"
                        parseResult = JsonImportParser.parseJsonString(content, defaultDiaryId = targetDiary?.id ?: 1L)
                        Toast.makeText(context, "Loaded file successfully!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "File appears to be empty.", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Error reading file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                } finally {
                    isReadingFile = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(16.dp)
                .testTag("json_import_dialog"),
            shape = SquircleShape(28.dp),
            color = offgridDialogContainerColor(theme),
            border = offgridDialogBorder(theme),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp)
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
                                .size(38.dp)
                                .clip(SquircleShape(12.dp))
                                .background(theme.accentColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = theme.accentColor
                            )
                        }
                        Column {
                            Text(
                                text = "Import from Web / JSON",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor
                            )
                            Text(
                                text = "Web exports, site backups & JSON formats",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textSecondary
                            )
                        }
                    }

                    LiquidIconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Import entries from an older Offgrid web backup, website export, or custom JSON file. You can either select a large .json file from your device storage or paste the text directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // File Picker Button
                LiquidOutlinedButton(
                    onClick = {
                        try {
                            filePickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not open file picker: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_json_file_button"),
                    cornerRadius = 16.dp,
                    borderColor = theme.accentColor.copy(alpha = 0.4f)
                ) {
                    if (isReadingFile) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accentColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reading file...", color = theme.accentColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    } else {
                        Icon(imageVector = Icons.Default.FolderOpen, contentDescription = null, tint = theme.accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedFileName != null) "File: $selectedFileName (Tap to change)" else "Select .JSON File from Storage",
                            color = theme.accentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = if (theme.isDark) Color.White.copy(alpha = 0.1f) else theme.borderColor.copy(alpha = 0.5f))
                    Text(" or paste raw text ", style = MaterialTheme.typography.labelSmall, color = theme.textSecondary.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 6.dp))
                    HorizontalDivider(modifier = Modifier.weight(1f), color = if (theme.isDark) Color.White.copy(alpha = 0.1f) else theme.borderColor.copy(alpha = 0.5f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Input Area
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = {
                        jsonInput = it
                        parseResult = if (it.isNotBlank()) {
                            JsonImportParser.parseJsonString(it, defaultDiaryId = targetDiary?.id ?: 1L)
                        } else {
                            null
                        }
                    },
                    placeholder = {
                        Text(
                            "Paste JSON here... e.g. [ { \"title\": \"My entry\", \"content\": \"...\", \"date\": \"2024-05-12\" } ]",
                            fontSize = 12.sp,
                            color = theme.textSecondary.copy(alpha = 0.6f)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("json_import_input"),
                    shape = SquircleShape(16.dp),
                    textStyle = LocalTextStyle.current.copy(
                        fontFamily = theme.monoFontFamily,
                        fontSize = 12.sp,
                        color = theme.textColor
                    ),
                    colors = offgridOutlinedTextFieldColors(theme)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Live Validation Preview Banner
                parseResult?.let { result ->
                    Surface(
                        shape = SquircleShape(15.dp),
                        color = if (result.isValid) Color(0xFF10B981).copy(alpha = 0.12f) else Color(0xFFEF4444).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (result.isValid) Color(0xFF10B981).copy(alpha = 0.4f) else Color(0xFFEF4444).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (result.isValid) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (result.isValid) Color(0xFF10B981) else Color(0xFFEF4444),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (result.isValid) result.summary else (result.error ?: "Invalid JSON"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (result.isValid) Color(0xFF10B981) else Color(0xFFEF4444)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Actions Bottom Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidTextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        contentColor = theme.textSecondary
                    ) {
                        Text("Cancel")
                    }

                    LiquidButton(
                        onClick = {
                            val res = parseResult
                            if (res == null || !res.isValid || res.entries.isEmpty()) {
                                Toast.makeText(context, "Please paste valid JSON entries first.", Toast.LENGTH_SHORT).show()
                                return@LiquidButton
                            }
                            isImporting = true
                            onImport(res)
                        },
                        enabled = parseResult?.isValid == true && !isImporting,
                        modifier = Modifier
                            .weight(2f)
                            .testTag("submit_import_button"),
                        cornerRadius = 18.dp
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            val count = parseResult?.entries?.size ?: 0
                            Text("Import ${if (count > 0) "$count Entries" else "Entries"}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
