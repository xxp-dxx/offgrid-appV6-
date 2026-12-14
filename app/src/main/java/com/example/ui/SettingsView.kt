package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.example.security.BiometricAvailability
import com.example.security.BiometricLockHelper
import java.io.File
import java.io.FileOutputStream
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PdfExporter
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassStage
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.components.offgridOutlinedTextFieldColors
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun SettingsView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    val settings by viewModel.appSettings.collectAsState()
    val allEntries by viewModel.allEntries.collectAsState()
    val diaries by viewModel.diaries.collectAsState()
    val activeAccount by viewModel.activeAccount.collectAsState()
    val vaultSyncStatus by viewModel.vaultSyncStatus.collectAsState()
    val solarState by viewModel.solarState.collectAsState()
    val billingState by viewModel.billingUiState.collectAsState()

    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }

    LiquidGlassStage(
        theme = theme,
        modifier = modifier,
        backdropContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 84.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Offline Account & External Vault Survival Section
                SettingsCard(title = "OFFLINE ACCOUNT & EXTERNAL VAULT", mosaicSlot = 0) {
                    SettingsRow(
                        icon = if (activeAccount != null) Icons.Default.VerifiedUser else Icons.Default.AccountCircle,
                        label = if (activeAccount != null) "@${activeAccount?.username}" else "Create / Log In Account",
                        value = if (activeAccount != null) "Manage Vault ✦" else "Survives Uninstall",
                        textColor = if (activeAccount != null) Color(0xFF10B981) else theme.accentColor,
                        onClick = { viewModel.navigateTo(AppScreen.ACCOUNT) }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.Sync,
                        label = "External Storage Sync",
                        value = vaultSyncStatus,
                        onClick = {
                            if (activeAccount != null) {
                                viewModel.syncActiveAccountVault(showToastMessage = true)
                                Toast.makeText(context, "Syncing encrypted vault...", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.navigateTo(AppScreen.ACCOUNT)
                            }
                        }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsSwitchRow(
                        icon = Icons.Default.Schedule,
                        label = "Auto-Sync Vault (6h)",
                        subtitle = "Encrypt & back up journals + photos in background",
                        checked = settings.backgroundSyncEnabled,
                        switchTestTag = "settings_background_sync_switch",
                        onCheckedChange = { enabled ->
                            viewModel.setBackgroundSyncEnabled(enabled)
                            Toast.makeText(
                                context,
                                if (enabled) "6-hour background vault sync enabled" else "Background vault sync paused",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )

                    if (activeAccount != null) {
                        HorizontalDivider(
                            color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )

                        SettingsRow(
                            icon = Icons.Default.CloudQueue,
                            label = "Queue WorkManager Sync",
                            value = "Run Now ✦",
                            textColor = theme.accentColor,
                            rowTestTag = "settings_trigger_worker_sync",
                            onClick = {
                                viewModel.triggerImmediateBackgroundSync()
                                Toast.makeText(context, "Queued WorkManager vault backup", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }

                // AI Coach & BYOK Architecture Section
                SettingsCard(title = "AI COACH & BYOK ARCHITECTURE", mosaicSlot = 1) {
                    SettingsRow(
                        icon = Icons.Default.Key,
                        label = "Active AI Provider (BYOK)",
                        value = if (settings.isByokConfigured) settings.activeProviderLabel else "Set Up AI ✦",
                        textColor = if (settings.isByokConfigured) Color(0xFF10B981) else theme.accentColor,
                        onClick = { viewModel.showByokDialog.value = true }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.Psychology,
                        label = "Model & Setup Guide",
                        value = if (settings.isByokConfigured) settings.activeModelLabel else "Gemini • Claude • Ollama",
                        onClick = { viewModel.showByokDialog.value = true }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.ChatBubbleOutline,
                        label = "Launch Pepper Companion",
                        value = "Open ✦",
                        textColor = theme.accentColor,
                        onClick = { viewModel.togglePepper(true) }
                    )
                }

                // Offgrid Premium Pass & Community Note
                SettingsCard(title = "OFFGRID PREMIUM & JOURNAL NOTE", mosaicSlot = 2) {
                    var isEditingNote by remember { mutableStateOf(false) }
                    var editedNote by remember(settings.earlyAccessNote) { mutableStateOf(settings.earlyAccessNote) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = SquircleShape(14.dp),
                                color = if (settings.isPremiumUnlocked) {
                                    Color(0xFF10B981).copy(alpha = 0.15f)
                                } else {
                                    theme.accentColor.copy(alpha = 0.15f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (settings.isPremiumUnlocked) {
                                        Color(0xFF10B981).copy(alpha = 0.4f)
                                    } else {
                                        theme.accentColor.copy(alpha = 0.4f)
                                    }
                                )
                            ) {
                                Text(
                                    text = when {
                                        settings.isPremiumUnlocked -> "PREMIUM UNLOCKED ⭐"
                                        billingState.hasPendingPurchase -> "PAYMENT PENDING ⏳"
                                        else -> "GOOGLE PLAY PASS"
                                    },
                                    fontFamily = theme.monoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = if (settings.isPremiumUnlocked) Color(0xFF10B981) else theme.accentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            LiquidTextButton(
                                onClick = {
                                    if (isEditingNote) {
                                        viewModel.saveEarlyAccessNote(editedNote.trim())
                                        Toast.makeText(context, "Note saved to database", Toast.LENGTH_SHORT).show()
                                        isEditingNote = false
                                    } else {
                                        isEditingNote = true
                                    }
                                }
                            ) {
                                Text(
                                    text = if (isEditingNote) "Save Note" else "Edit Note",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (isEditingNote) {
                            OutlinedTextField(
                                value = editedNote,
                                onValueChange = { editedNote = it },
                                label = { Text("Early Access Note") },
                                supportingText = { Text("Saves locally in your encrypted database alongside your diary entries", fontSize = 11.sp) },
                                shape = SquircleShape(16.dp),
                                colors = offgridOutlinedTextFieldColors(theme),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("early_access_note_input")
                            )
                        } else {
                            Text(
                                text = settings.earlyAccessNote.ifBlank {
                                    "Welcome to Offgrid! Core private journaling, encrypted vaults, Time Capsules, Flow State, and Pepper BYOK are free forever. Unlock Offgrid Premium via Google Play to access every handcrafted liquid-glass and heritage theme while supporting independent development."
                                },
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = theme.textColor.copy(alpha = 0.9f)
                            )
                        }

                        Text(
                            text = "✦ Persisted in your offline database like diary entries. Editable anytime.",
                            fontFamily = theme.monoFontFamily,
                            fontSize = 10.5.sp,
                            color = theme.textSecondary
                        )
                    }
                }

                // Appearance & Themes Section
                SettingsCard(title = "APPEARANCE & LIQUID THEMES", mosaicSlot = 3) {
                    SettingsRow(
                        icon = Icons.Default.Palette,
                        label = "Theme Studio (${OffgridThemes.allThemes.size} Themes)",
                        value = "${theme.emoji} ${theme.name}",
                        onClick = { viewModel.showThemeStudioDialog.value = true }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = if (solarState.isNight) Icons.Default.DarkMode else Icons.Default.WbSunny,
                        label = "Mosaic Sun/Moon & Light",
                        value = "${solarState.locationLabel} • ${solarState.phaseLabel} (${settings.mosaicLightAngleDeg.toInt()}°)",
                        onClick = { viewModel.showThemeStudioDialog.value = true }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.Star,
                        label = "Premium Pass Status",
                        value = when {
                            settings.isPremiumUnlocked -> "Active on Google Play ⭐"
                            billingState.hasPendingPurchase -> "Pending Confirmation ⏳"
                            !billingState.formattedPrice.isNullOrBlank() -> "Unlock • ${billingState.formattedPrice}"
                            else -> "Upgrade via Google Play"
                        },
                        textColor = if (settings.isPremiumUnlocked) Color(0xFF10B981) else theme.accentColor,
                        rowTestTag = "settings_premium_pass_row",
                        onClick = {
                            if (!settings.isPremiumUnlocked) {
                                val activity = context.findFragmentActivity()
                                if (activity != null) {
                                    viewModel.launchPremiumPurchase(activity)
                                }
                            } else {
                                Toast.makeText(context, "All ${OffgridThemes.allThemes.size} Themes are Active ⭐", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.Restore,
                        label = "Restore Google Play Purchases",
                        value = if (settings.isPremiumUnlocked) "Verified ✓" else "Check Play Account",
                        rowTestTag = "settings_restore_purchases_btn",
                        onClick = {
                            viewModel.restorePlayPurchases()
                        }
                    )
                }

                // Privacy & Security Section
                SettingsCard(title = "SECURITY & ZERO-KNOWLEDGE", mosaicSlot = 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(SquircleShape(14.dp))
                                .background(theme.accentColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = theme.accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "100% Offline-First Architecture",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = theme.textColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Every diary entry, passcode, and setting stays strictly on your physical Android device inside your local encrypted Room SQLite database. With BYOK, your Gemini requests communicate directly with Google's endpoint using your own secure API key with zero intermediate servers or telemetry.",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = theme.textSecondary
                            )
                        }
                    }

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsSwitchRow(
                        icon = Icons.Default.Fingerprint,
                        label = "Biometric & PIN App Lock",
                        subtitle = "Require fingerprint, face, or device PIN on launch",
                        checked = settings.biometricLockEnabled,
                        switchTestTag = "settings_biometric_lock_switch",
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.setBiometricLockEnabled(false)
                                Toast.makeText(context, "Biometric App Lock disabled", Toast.LENGTH_SHORT).show()
                            } else {
                                when (BiometricLockHelper.checkAvailability(context)) {
                                    BiometricAvailability.Ready -> {
                                        val activity = context.findFragmentActivity()
                                        if (activity != null) {
                                            BiometricLockHelper.authenticate(
                                                activity = activity,
                                                title = "Enable App Lock",
                                                subtitle = "Confirm fingerprint, face, or device PIN",
                                                onSuccess = {
                                                    viewModel.setBiometricLockEnabled(true)
                                                    Toast.makeText(context, "Biometric App Lock enabled", Toast.LENGTH_SHORT).show()
                                                },
                                                onError = { err ->
                                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        } else {
                                            viewModel.setBiometricLockEnabled(true)
                                        }
                                    }
                                    BiometricAvailability.NoneEnrolled -> {
                                        Toast.makeText(
                                            context,
                                            "Enroll a fingerprint, face unlock, or screen PIN in Android Settings first.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    BiometricAvailability.Unavailable -> {
                                        Toast.makeText(
                                            context,
                                            "Biometric or device credential lock is unavailable on this device.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }
                    )

                    if (settings.biometricLockEnabled) {
                        HorizontalDivider(
                            color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )

                        SettingsRow(
                            icon = Icons.Default.Lock,
                            label = "Lock Vault Now",
                            value = "Engage Lock",
                            textColor = theme.accentColor,
                            rowTestTag = "settings_lock_vault_now",
                            onClick = { viewModel.lockAppNow() }
                        )
                    }
                }

                // Backup & Export Section
                SettingsCard(title = "BACKUP & EXPORT", mosaicSlot = 5) {
                    SettingsRow(
                        icon = Icons.Default.FileDownload,
                        label = "Export Journal (JSON)",
                        value = "${diaries.size} diaries, ${allEntries.size} entries",
                        onClick = {
                            try {
                                val json = exportAllToJson(diaries, allEntries)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Offgrid Backup", json))

                                val exportDir = File(context.cacheDir, "exports")
                                if (!exportDir.exists()) exportDir.mkdirs()
                                val file = File(exportDir, "Offgrid_Backup_${System.currentTimeMillis()}.json")
                                FileOutputStream(file).use { fos ->
                                    fos.write(json.toByteArray())
                                    fos.flush()
                                }

                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "Offgrid All Journals Backup")
                                    putExtra(Intent.EXTRA_TEXT, "Offgrid full journal backup file attached.")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Save or Share Offgrid JSON Backup"))
                                Toast.makeText(context, "Backup file ready & shared!", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.PictureAsPdf,
                        label = "Export All Entries (PDF)",
                        value = "Printable Book ✦",
                        textColor = theme.accentColor,
                        onClick = {
                            if (allEntries.isEmpty()) {
                                Toast.makeText(context, "No entries to export yet.", Toast.LENGTH_SHORT).show()
                            } else {
                                val pdf = PdfExporter.exportEntriesToPdf(
                                    context = context,
                                    diaryTitle = "Offgrid Complete Journal",
                                    entries = allEntries
                                )
                                if (pdf != null) {
                                    PdfExporter.sharePdfFile(context, pdf, "Offgrid Complete Journal PDF")
                                }
                            }
                        }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.FileUpload,
                        label = "Import JSON / Web Backup",
                        value = "Paste or Upload ✦",
                        textColor = theme.accentColor,
                        onClick = { viewModel.showJsonImportDialog.value = true }
                    )

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.DeleteForever,
                        label = "Clear All Local Data",
                        value = "Irreversible",
                        textColor = MaterialTheme.colorScheme.error,
                        onClick = { showClearDataConfirm = true }
                    )
                }

                // About Section
                SettingsCard(title = "ABOUT OFFGRID", mosaicSlot = 6) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Offgrid for Android",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.5.sp,
                                color = theme.textColor
                            )
                            Surface(
                                shape = SquircleShape(12.dp),
                                color = theme.accentColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "V7.1 CLD • LIQUID GLASS",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = theme.accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Version 7.1 CLD • Liquid Glass • Handcrafted with Kotlin & Jetpack Compose",
                            fontFamily = theme.monoFontFamily,
                            fontSize = 11.sp,
                            color = theme.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Crafted to be quiet, personal, and enduring. A journal that respects your time and your digital sanctuary.",
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = theme.textSecondary
                        )
                    }

                    HorizontalDivider(
                        color = if (theme.isDark) Color.White.copy(alpha = 0.08f) else theme.borderColor.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )

                    SettingsRow(
                        icon = Icons.Default.AutoAwesome,
                        label = "Release History (V6 → 7.1 CLD)",
                        value = "What's New ✦",
                        textColor = theme.accentColor,
                        rowTestTag = "settings_whats_new_btn",
                        onClick = { showWhatsNewDialog = true }
                    )
                }
            }
        },
        overlayContent = {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                cornerRadius = 24.dp,
                refractStrength = 38f,
                blurRadius = 11f,
                lensZoom = 0.065f,
                useForegroundBackdrop = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidIconButton(
                        onClick = { viewModel.navigateTo(AppScreen.LIBRARY) },
                        cornerRadius = 12.dp
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textColor
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Settings & Privacy",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = theme.textColor
                    )
                }
            }
        }
    )

    if (showClearDataConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDataConfirm = false },
            title = { Text("Erase All Data?", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently delete all diaries and entries from this device. Are you certain?") },
            confirmButton = {
                LiquidButton(
                    onClick = {
                        showClearDataConfirm = false
                        diaries.forEach { viewModel.deleteDiary(it) }
                        Toast.makeText(context, "Data cleared", Toast.LENGTH_SHORT).show()
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    cornerRadius = 16.dp
                ) {
                    Text("Erase Everything", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                LiquidTextButton(onClick = { showClearDataConfirm = false }) {
                    Text("Cancel")
                }
            },
            containerColor = offgridDialogContainerColor(theme),
            shape = SquircleShape(26.dp)
        )
    }

    if (showWhatsNewDialog) {
        OffgridReleaseHistoryDialog(
            onDismiss = { showWhatsNewDialog = false }
        )
    }
}

private data class ReleaseVersionNote(
    val versionTag: String,
    val subtitle: String,
    val highlights: List<String>
)

@Composable
private fun OffgridReleaseHistoryDialog(
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val releases = remember {
        listOf(
            ReleaseVersionNote(
                versionTag = "V7.1 CLD • Current",
                subtitle = "Viscoelastic Jelly Fluid Glass & Typing Comfort",
                highlights = listOf(
                    "Shape-Changing Jelly Glass: Buttons, chips, and glass cards dynamically swell toward your finger, neck inward along trailing edges, and slosh with underdamped spring physics instead of rigid magnet sliding.",
                    "Sentence Auto-Caps: Writing in Editor, Flow State, and Dystopia automatically capitalizes after periods (.) and new paragraphs.",
                    "Balanced Keyboard Viewport: Enabled adjustResize and trimmed editor minimum heights so writing lines stay visible above the keyboard without exaggerated page slide-up.",
                    "Release History Viewer: Added this V6 → V7.1 CLD changelog inside Settings → About Offgrid."
                )
            ),
            ReleaseVersionNote(
                versionTag = "V7.0 CLD",
                subtitle = "Rich Journaling, Classical Mosaics & System Integration",
                highlights = listOf(
                    "Liquid Glass Overhaul: Enhanced optical shader blur, modal frosted refraction, and interactive surface gleam across cards, dialogs, and sheets.",
                    "2 New Classical Mosaic Themes: Ancient Greece (Aegean Marble & Azure) and Ancient China (Celadon & Vermilion Silk).",
                    "Rich Entries (Room v7): 8-mood check-in pills, #hashtag auto-extraction with Library tag filtering, Zero-Permission Photo Picker attachments synced in .offgridvault, and a vector Field Sketch Canvas.",
                    "Memory & Calendar Views: Library Monthly Calendar toggle + On This Day memory throwback cards.",
                    "Biometric App Lock: Fingerprint / face / device PIN lock screen with a 15-second grace period.",
                    "6-Hour Background Vault Sync (Room v8): Periodic WorkManager backup encrypting diaries, entries, sketches, and photo attachments.",
                    "Voice-to-Journal & Home Widget: On-demand Android SpeechRecognizer dictation + Jetpack Glance streak & recent-entry widget (with Fragment 1.8.6 compatibility fix)."
                )
            ),
            ReleaseVersionNote(
                versionTag = "V6 • Final Baseline",
                subtitle = "Offline Sanctuary & Liquid Glass Foundation",
                highlights = listOf(
                    "Encrypted Vault Survival: Offline-first Room journal with AES-GCM .offgridvault external backups that survive app uninstalls.",
                    "20 Handcrafted Themes: Liquid Glass, Frosted Paper, and Solar Mosaic themes with live AGSL shader refraction, 10s preview mode, and gyroscope parallax.",
                    "Pepper BYOK Multi-AI: Optional bring-your-own-key companion supporting Gemini, Anthropic Claude, and local Ollama.",
                    "Writing Modes & Mini-Features: Distraction-free Flow State zen editor, Time Capsule entry locking, Monthly Zine cards, 30-day Dystopia minigame, and JSON/PDF export & import."
                )
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("whats_new_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Updates Since V6",
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = theme.textColor
                )
                Text(
                    text = "V6 Final → V7.0 CLD → V7.1 CLD",
                    fontFamily = theme.monoFontFamily,
                    fontSize = 11.sp,
                    color = theme.accentColor
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                releases.forEachIndexed { index, release ->
                    Surface(
                        shape = SquircleShape(18.dp),
                        color = if (index == 0) {
                            theme.accentColor.copy(alpha = if (theme.isDark) 0.14f else 0.09f)
                        } else if (theme.isDark) {
                            Color.White.copy(alpha = 0.05f)
                        } else {
                            theme.paperVariant.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (index == 0) theme.accentColor.copy(alpha = 0.45f) else theme.borderColor.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = release.versionTag,
                                fontFamily = theme.monoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (index == 0) theme.accentColor else theme.textColor
                            )
                            Text(
                                text = release.subtitle,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = theme.textColor
                            )
                            release.highlights.forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = theme.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            LiquidButton(
                onClick = onDismiss,
                cornerRadius = 16.dp
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(26.dp)
    )
}

@Composable
private fun SettingsCard(
    title: String,
    mosaicSlot: Int? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = theme.monoFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = theme.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            mosaicSlot = mosaicSlot
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    textColor: Color? = null,
    rowTestTag: String? = null,
    onClick: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier)
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.965f,
                hoveredScale = 1.015f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor ?: theme.accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = textColor ?: theme.textColor
            )
        }

        Text(
            text = value,
            fontSize = 12.sp,
            fontFamily = theme.monoFontFamily,
            color = textColor ?: theme.textSecondary
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    checked: Boolean,
    switchTestTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalOffgridTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.accentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = theme.textColor
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = theme.textSecondary
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = theme.accentColor
            ),
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

private fun exportAllToJson(diaries: List<com.example.data.Diary>, entries: List<com.example.data.DiaryEntry>): String {
    val root = JSONObject()
    root.put("app", "Offgrid")
    root.put("version", "7.1 CLD Liquid Glass")
    root.put("exportedAt", System.currentTimeMillis())

    val dArr = JSONArray()
    diaries.forEach { d ->
        val obj = JSONObject()
        obj.put("id", d.id)
        obj.put("name", d.name)
        obj.put("colorHex", d.colorHex)
        dArr.put(obj)
    }
    root.put("diaries", dArr)

    val eArr = JSONArray()
    entries.forEach { e ->
        val obj = JSONObject()
        obj.put("diaryId", e.diaryId)
        obj.put("date", e.date)
        obj.put("title", e.title)
        obj.put("content", e.content)
        obj.put("lockUntilDate", e.lockUntilDate)
        if (!e.mood.isNullOrBlank()) obj.put("mood", e.mood)
        val tags = com.example.data.EntryExtrasHelper.effectiveTags(e.tagsJson, e.title, e.content)
        if (tags.isNotEmpty()) obj.put("tags", JSONArray(tags))
        if (e.sketchJson.isNotBlank()) obj.put("sketchJson", e.sketchJson)
        eArr.put(obj)
    }
    root.put("entries", eArr)

    return root.toString(2)
}

