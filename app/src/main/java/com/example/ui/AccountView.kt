package com.example.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExternalVaultManager
import com.example.ui.components.GlassPillChip
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassStage
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.LiquidOutlinedButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.components.offgridOutlinedTextFieldColors
import com.example.ui.theme.LocalOffgridTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel

@Composable
fun AccountView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current

    val activeAccount by viewModel.activeAccount.collectAsState()
    val allAccounts by viewModel.allAccounts.collectAsState()
    val vaultSyncStatus by viewModel.vaultSyncStatus.collectAsState()
    val vaultBusy by viewModel.vaultBusy.collectAsState()
    val vaultError by viewModel.vaultError.collectAsState()
    val vaultInfo by viewModel.vaultInfoMessage.collectAsState()
    val needsPicker by viewModel.needsExternalFilePickerForRestore.collectAsState()
    val diaries by viewModel.diaries.collectAsState()
    val allEntries by viewModel.allEntries.collectAsState()

    var authTab by remember { mutableStateOf(0) } // 0 = Log In / Restore, 1 = Create Account
    var loginUsername by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    var createDisplayName by remember { mutableStateOf("") }
    var createUsername by remember { mutableStateOf("") }
    var createPassword by remember { mutableStateOf("") }
    var createConfirmPassword by remember { mutableStateOf("") }
    var pendingSafFolderUri by remember { mutableStateOf<String?>(null) }

    var showLogoutClearConfirm by remember { mutableStateOf(false) }

    // SAF Pickers (Zero-permission, Play-Policy compliant)
    val linkFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: Exception) {
            }
            if (activeAccount != null) {
                viewModel.linkSafVaultFolder(uri)
            } else {
                pendingSafFolderUri = uri.toString()
                Toast.makeText(context, "External vault folder linked!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: Exception) {
            }
            viewModel.loginAccount(loginUsername, loginPassword, safTreeUri = uri)
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.restoreFromEncryptedVaultUri(uri, loginPassword)
        }
    }

    val exportVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportEncryptedVaultToUri(uri)
        }
    }

    LiquidGlassStage(
        theme = theme,
        modifier = modifier,
        backdropContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 86.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Status / Error banners
                AnimatedVisibility(
                    visible = vaultError != null,
                    enter = expandVertically(spring(dampingRatio = 0.78f)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = SquircleShape(18.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = vaultError.orEmpty(),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = theme.textColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = vaultInfo != null,
                    enter = expandVertically(spring(dampingRatio = 0.78f)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = SquircleShape(18.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                            Text(
                                text = vaultInfo.orEmpty(),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = theme.textColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = activeAccount,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleIn(initialScale = 0.96f, animationSpec = spring(0.8f, Spring.StiffnessMediumLow))) togetherWith
                                (fadeOut() + scaleOut(targetScale = 1.02f))
                    },
                    label = "AccountStateTransition"
                ) { currentAcc ->
                    if (currentAcc != null) {
                        // LOGGED IN VAULT DASHBOARD
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 26.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(SquircleShape(18.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(theme.accentColor, theme.accentSecondary)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = currentAcc.displayName.take(1).uppercase(),
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = currentAcc.displayName,
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = theme.textColor
                                            )
                                            Text(
                                                text = "@${currentAcc.username}",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.5.sp,
                                                color = theme.accentColor
                                            )
                                        }
                                        Surface(
                                            shape = SquircleShape(14.dp),
                                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "VAULT ACTIVE",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF10B981),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = theme.borderColor.copy(alpha = 0.3f))

                                    Text(
                                        text = vaultSyncStatus,
                                        fontSize = 12.5.sp,
                                        color = theme.textSecondary
                                    )

                                    Text(
                                        text = "${diaries.size} journals • ${allEntries.size} entries encrypted with AES-256-GCM",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = theme.accentColor
                                    )
                                }
                            }

                            // External Storage Survival Card
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 24.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "EXTERNAL VAULT SURVIVAL (OUTSIDE APP)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = theme.accentColor
                                    )

                                    Text(
                                        text = "Your account writes an encrypted .offgridvault file outside the app in Documents/OffgridVault/${ExternalVaultManager.vaultFileName(currentAcc.username)}. If you uninstall Offgrid, this file remains on your phone—reinstall, enter your password, and pick it to restore every entry.",
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.5.sp,
                                        color = theme.textSecondary
                                    )

                                    LiquidButton(
                                        onClick = { viewModel.syncActiveAccountVault(showToastMessage = true) },
                                        cornerRadius = 18.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sync_vault_now_button")
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Sync External Vault Now", fontWeight = FontWeight.Bold)
                                    }

                                    LiquidOutlinedButton(
                                        onClick = { linkFolderLauncher.launch(null) },
                                        cornerRadius = 18.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = theme.accentColor, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (currentAcc.safFolderUri != null) "Change Linked Vault Folder ✓" else "Link Custom Vault Folder (Recommended)",
                                            color = theme.accentColor,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }

                                    LiquidOutlinedButton(
                                        onClick = {
                                            exportVaultLauncher.launch(ExternalVaultManager.vaultFileName(currentAcc.username))
                                        },
                                        cornerRadius = 18.dp,
                                        borderColor = theme.borderColor.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null, tint = theme.textColor, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Save Encrypted .offgridvault Copy...", color = theme.textColor, fontSize = 13.sp)
                                    }
                                }
                            }

                            // Session Actions
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 24.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "SESSION",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = theme.textSecondary
                                    )

                                    LiquidOutlinedButton(
                                        onClick = { viewModel.logoutAccount(clearLocalJournals = false) },
                                        cornerRadius = 18.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Sign Out (Keep Journals Locally)")
                                    }

                                    LiquidTextButton(
                                        onClick = { showLogoutClearConfirm = true },
                                        contentColor = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Sign Out & Clear App Cache (Test Re-Login Restore)")
                                    }
                                }
                            }
                        }
                    } else {
                        // SIGNED OUT: LOG IN / RESTORE OR CREATE ACCOUNT
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Liquid Squircle Segmented Pill Switch
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val tab0Selected = authTab == 0
                                    val tab1Selected = authTab == 1
                                    val tab0Interaction = remember { MutableInteractionSource() }
                                    val tab1Interaction = remember { MutableInteractionSource() }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .liquidSpringPress(
                                                interactionSource = tab0Interaction,
                                                pressedScale = 0.92f,
                                                hoveredScale = 1.03f
                                            )
                                            .clip(SquircleShape(16.dp))
                                            .background(if (tab0Selected) theme.accentColor else Color.Transparent)
                                            .clickable(
                                                interactionSource = tab0Interaction,
                                                indication = ripple()
                                            ) {
                                                authTab = 0
                                                viewModel.clearVaultMessages()
                                            }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Log In / Restore",
                                            fontWeight = if (tab0Selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.5.sp,
                                            color = if (tab0Selected) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .liquidSpringPress(
                                                interactionSource = tab1Interaction,
                                                pressedScale = 0.92f,
                                                hoveredScale = 1.03f
                                            )
                                            .clip(SquircleShape(16.dp))
                                            .background(if (tab1Selected) theme.accentColor else Color.Transparent)
                                            .clickable(
                                                interactionSource = tab1Interaction,
                                                indication = ripple()
                                            ) {
                                                authTab = 1
                                                viewModel.clearVaultMessages()
                                            }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Create Account",
                                            fontWeight = if (tab1Selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.5.sp,
                                            color = if (tab1Selected) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
                                        )
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = authTab,
                                transitionSpec = {
                                    (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleIn(initialScale = 0.96f)) togetherWith
                                            (fadeOut() + scaleOut(targetScale = 0.98f))
                                },
                                label = "AuthTabTransition"
                            ) { tab ->
                                if (tab == 0) {
                                    // LOG IN / RESTORE AFTER REINSTALL
                                    GlassSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 26.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "Welcome Back",
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = theme.textColor
                                            )
                                            Text(
                                                text = "Log in with your offline account or restore from your saved external .offgridvault file after reinstalling.",
                                                fontSize = 12.5.sp,
                                                lineHeight = 18.sp,
                                                color = theme.textSecondary
                                            )

                                            if (allAccounts.isNotEmpty()) {
                                                Text(
                                                    text = "SAVED ON THIS DEVICE",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    color = theme.textSecondary
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    allAccounts.forEach { acc ->
                                                        GlassPillChip(
                                                            cornerRadius = 14.dp,
                                                            onClick = { loginUsername = acc.username }
                                                        ) {
                                                            Text(
                                                                text = "@${acc.username}",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = theme.accentColor
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = loginUsername,
                                                onValueChange = { loginUsername = it },
                                                label = { Text("Username") },
                                                singleLine = true,
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("login_username_input")
                                            )

                                            OutlinedTextField(
                                                value = loginPassword,
                                                onValueChange = { loginPassword = it },
                                                label = { Text("Vault Password") },
                                                singleLine = true,
                                                visualTransformation = PasswordVisualTransformation(),
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("login_password_input")
                                            )

                                            LiquidButton(
                                                onClick = { viewModel.loginAccount(loginUsername, loginPassword) },
                                                enabled = !vaultBusy,
                                                cornerRadius = 18.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("login_submit_button")
                                            ) {
                                                if (vaultBusy) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Text("Log In & Unlock", fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            HorizontalDivider(
                                                color = theme.borderColor.copy(alpha = 0.3f),
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )

                                            Text(
                                                text = "REINSTALLED OFFGRID?",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp,
                                                color = if (needsPicker) theme.accentColor else theme.textSecondary
                                            )
                                            Text(
                                                text = "Enter your password above, then pick your external .offgridvault file (or Documents/OffgridVault folder) to restore your journals across uninstalls.",
                                                fontSize = 12.sp,
                                                lineHeight = 17.5.sp,
                                                color = theme.textSecondary
                                            )

                                            LiquidOutlinedButton(
                                                onClick = {
                                                    if (loginPassword.isBlank()) {
                                                        Toast.makeText(context, "Enter your vault password above first", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        restoreFileLauncher.launch(arrayOf("*/*"))
                                                    }
                                                },
                                                cornerRadius = 18.dp,
                                                borderColor = theme.accentColor.copy(alpha = 0.55f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("pick_vault_file_restore_button")
                                            ) {
                                                Icon(Icons.Default.FileOpen, contentDescription = null, tint = theme.accentColor, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Pick .offgridvault File to Restore", color = theme.accentColor, fontWeight = FontWeight.SemiBold)
                                            }

                                            LiquidOutlinedButton(
                                                onClick = {
                                                    if (loginUsername.isBlank() || loginPassword.isBlank()) {
                                                        Toast.makeText(context, "Enter username and password above first", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        restoreFolderLauncher.launch(null)
                                                    }
                                                },
                                                cornerRadius = 18.dp,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Or Link Vault Folder (Documents/OffgridVault)")
                                            }
                                        }
                                    }
                                } else {
                                    // CREATE OFFLINE ACCOUNT
                                    GlassSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 26.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "Create Offline Account",
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = theme.textColor
                                            )
                                            Text(
                                                text = "Zero servers. Your account & encrypted vault are stored locally on your phone outside the app in Documents/OffgridVault/ so your writing survives uninstalls.",
                                                fontSize = 12.5.sp,
                                                lineHeight = 18.sp,
                                                color = theme.textSecondary
                                            )

                                            OutlinedTextField(
                                                value = createDisplayName,
                                                onValueChange = { createDisplayName = it },
                                                label = { Text("Display Name") },
                                                placeholder = { Text("e.g. Ivan") },
                                                singleLine = true,
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("create_display_name_input")
                                            )

                                            OutlinedTextField(
                                                value = createUsername,
                                                onValueChange = { createUsername = it },
                                                label = { Text("Username") },
                                                placeholder = { Text("e.g. ivan") },
                                                singleLine = true,
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("create_username_input")
                                            )

                                            OutlinedTextField(
                                                value = createPassword,
                                                onValueChange = { createPassword = it },
                                                label = { Text("Vault Password (used for AES-256 encryption)") },
                                                singleLine = true,
                                                visualTransformation = PasswordVisualTransformation(),
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("create_password_input")
                                            )

                                            OutlinedTextField(
                                                value = createConfirmPassword,
                                                onValueChange = { createConfirmPassword = it },
                                                label = { Text("Confirm Password") },
                                                singleLine = true,
                                                visualTransformation = PasswordVisualTransformation(),
                                                isError = createConfirmPassword.isNotEmpty() && createConfirmPassword != createPassword,
                                                shape = SquircleShape(16.dp),
                                                colors = offgridOutlinedTextFieldColors(theme),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("create_confirm_password_input")
                                            )

                                            LiquidOutlinedButton(
                                                onClick = { linkFolderLauncher.launch(null) },
                                                cornerRadius = 18.dp,
                                                borderColor = theme.accentColor.copy(alpha = 0.45f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = theme.accentColor, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (pendingSafFolderUri != null) "External Vault Folder Linked ✓" else "Choose Extra Backup Folder (Optional)",
                                                    color = theme.accentColor,
                                                    fontSize = 12.5.sp
                                                )
                                            }

                                            LiquidButton(
                                                onClick = {
                                                    if (createPassword != createConfirmPassword) {
                                                        Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        viewModel.createVaultAccount(
                                                            displayName = createDisplayName,
                                                            username = createUsername,
                                                            password = createPassword,
                                                            safFolderUri = pendingSafFolderUri
                                                        )
                                                    }
                                                },
                                                enabled = !vaultBusy && createUsername.isNotBlank() && createPassword.length >= 4 && createPassword == createConfirmPassword,
                                                cornerRadius = 18.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("create_account_submit_button")
                                            ) {
                                                if (vaultBusy) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Text("Create Account & Sync External Vault", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                        cornerRadius = 12.dp,
                        modifier = Modifier.testTag("account_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textColor
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Offline Account & Vault",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = theme.textColor
                        )
                        Text(
                            text = "Encrypted device storage outside the app",
                            fontSize = 11.sp,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        }
    )

    if (showLogoutClearConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutClearConfirm = false },
            title = { Text("Sign Out & Clear App Cache?", fontWeight = FontWeight.Bold) },
            text = {
                Text("We will sync your latest entries to your external .offgridvault file first, then wipe the app's internal cache. You can restore everything anytime by signing back in with your password.")
            },
            confirmButton = {
                LiquidButton(
                    onClick = {
                        showLogoutClearConfirm = false
                        viewModel.logoutAccount(clearLocalJournals = true)
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    cornerRadius = 16.dp
                ) {
                    Text("Sync, Sign Out & Clear", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                LiquidTextButton(onClick = { showLogoutClearConfirm = false }) {
                    Text("Cancel")
                }
            },
            containerColor = offgridDialogContainerColor(theme),
            shape = SquircleShape(26.dp)
        )
    }
}

