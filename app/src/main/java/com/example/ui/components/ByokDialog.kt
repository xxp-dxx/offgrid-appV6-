package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppSettings
import com.example.data.MultiAiService
import com.example.ui.theme.LocalOffgridTheme
import kotlinx.coroutines.launch

@Composable
fun ByokDialog(
    currentSettings: AppSettings,
    onSaveConfig: (provider: String, key: String, model: String, baseUrl: String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val coroutineScope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Provider Setup, 1 = BYOK Architecture Guide

    var selectedProvider by remember {
        mutableStateOf(
            when (currentSettings.aiProvider.uppercase()) {
                "GEMINI", "ANTHROPIC", "OLLAMA" -> currentSettings.aiProvider.uppercase()
                else -> "GEMINI"
            }
        )
    }

    var geminiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
    var geminiModel by remember { mutableStateOf(currentSettings.geminiModel) }

    var anthropicKey by remember { mutableStateOf(currentSettings.anthropicApiKey) }
    var anthropicModel by remember { mutableStateOf(currentSettings.anthropicModel) }

    var ollamaBaseUrl by remember { mutableStateOf(currentSettings.ollamaBaseUrl.ifBlank { "http://10.0.2.2:11434" }) }
    var ollamaModel by remember { mutableStateOf(currentSettings.ollamaModel) }

    var isPasswordVisible by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf(false) }
    val fieldShape = remember { SquircleShape(16.dp) }
    val fieldColors = offgridOutlinedTextFieldColors(theme)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(16.dp)
                .testTag("byok_dialog"),
            shape = SquircleShape(28.dp),
            color = offgridDialogContainerColor(theme),
            border = offgridDialogBorder(theme),
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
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
                                .size(40.dp)
                                .clip(SquircleShape(13.dp))
                                .background(theme.accentColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = theme.accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "AI Coach & BYOK Architecture",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor
                            )
                            Text(
                                text = "Bring Your Own Key • 100% Private & Direct",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.accentColor
                            )
                        }
                    }

                    LiquidIconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tabs: Setup vs Guide
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = Color.Transparent,
                    contentColor = theme.accentColor,
                    divider = {
                        HorizontalDivider(color = theme.borderColor.copy(alpha = 0.3f))
                    }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = {
                            Text(
                                "Configure AI",
                                fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTab == 0) theme.accentColor else theme.textSecondary
                            )
                        }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = {
                            Text(
                                "BYOK Guide & Privacy",
                                fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTab == 1) theme.accentColor else theme.textSecondary
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (activeTab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "SELECT AI PROVIDER",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = theme.textSecondary
                        )

                        // Segmented Provider Pills (Groq removed)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "GEMINI" to "♊ Gemini",
                                "ANTHROPIC" to "🧠 Claude",
                                "OLLAMA" to "🦙 Ollama",
                                "NONE" to "🛑 None"
                            ).forEach { (id, label) ->
                                val isSelected = selectedProvider == id
                                val pillShape = remember { SquircleShape(15.dp) }
                                val interactionSource = remember { MutableInteractionSource() }
                                Surface(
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
                                            onClick = {
                                                selectedProvider = id
                                                testResult = null
                                            }
                                        ),
                                    shape = pillShape,
                                    color = if (isSelected) theme.accentColor else theme.accentColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, if (isSelected) theme.accentColor else theme.borderColor.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // Provider-Specific Fields
                        when (selectedProvider) {
                            "GEMINI" -> {
                                Text(
                                    text = "Google Gemini offers fast, thoughtful introspective reflection with generous free tier limits at ai.studio.google.com.",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = theme.textSecondary
                                )

                                OutlinedTextField(
                                    value = geminiKey,
                                    onValueChange = {
                                        geminiKey = it
                                        testResult = null
                                    },
                                    label = { Text("Gemini API Key") },
                                    placeholder = { Text("AIzaSy...") },
                                    singleLine = true,
                                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        LiquidIconButton(onClick = { isPasswordVisible = !isPasswordVisible }, cornerRadius = 12.dp) {
                                            Icon(
                                                imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Toggle key visibility",
                                                tint = theme.textSecondary
                                            )
                                        }
                                    },
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("gemini_key_input")
                                )

                                OutlinedTextField(
                                    value = geminiModel,
                                    onValueChange = { geminiModel = it },
                                    label = { Text("Model ID") },
                                    placeholder = { Text("Write your model ID (e.g. gemini-2.5-flash)") },
                                    supportingText = { Text("Choose and type any model supported by your key", fontSize = 11.sp) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("gemini_model_input")
                                )
                            }

                            "ANTHROPIC" -> {
                                Text(
                                    text = "Anthropic Claude is known for deep literary sensitivity and nuance. Obtain a key at console.anthropic.com and enter your chosen model ID.",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = theme.textSecondary
                                )

                                OutlinedTextField(
                                    value = anthropicKey,
                                    onValueChange = {
                                        anthropicKey = it
                                        testResult = null
                                    },
                                    label = { Text("Anthropic API Key") },
                                    placeholder = { Text("sk-ant-api...") },
                                    singleLine = true,
                                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        LiquidIconButton(onClick = { isPasswordVisible = !isPasswordVisible }, cornerRadius = 12.dp) {
                                            Icon(
                                                imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Toggle key visibility",
                                                tint = theme.textSecondary
                                            )
                                        }
                                    },
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("anthropic_key_input")
                                )

                                OutlinedTextField(
                                    value = anthropicModel,
                                    onValueChange = { anthropicModel = it },
                                    label = { Text("Claude Model ID") },
                                    placeholder = { Text("Write your model ID (e.g. claude-3-7-sonnet-20250219)") },
                                    supportingText = { Text("Choose and type any Claude model supported by Anthropic", fontSize = 11.sp) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("anthropic_model_input")
                                )
                            }

                            "OLLAMA" -> {
                                Text(
                                    text = "Ollama runs 100% locally on your home computer or private server. No API key needed! Use 'http://10.0.2.2:11434' for Android emulator, or your computer's local Wi-Fi IP (e.g. 'http://192.168.1.50:11434').",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = theme.textSecondary
                                )

                                OutlinedTextField(
                                    value = ollamaBaseUrl,
                                    onValueChange = {
                                        ollamaBaseUrl = it
                                        testResult = null
                                    },
                                    label = { Text("Ollama Base URL") },
                                    placeholder = { Text("http://10.0.2.2:11434") },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("ollama_url_input")
                                )

                                OutlinedTextField(
                                    value = ollamaModel,
                                    onValueChange = { ollamaModel = it },
                                    label = { Text("Local Model Tag") },
                                    placeholder = { Text("Write your local model tag (e.g. llama3.2, mistral)") },
                                    supportingText = { Text("Type any model tag you have pulled locally in ollama", fontSize = 11.sp) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("ollama_model_input")
                                )
                            }

                            "NONE" -> {
                                Surface(
                                    shape = fieldShape,
                                    color = theme.accentColor.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, theme.borderColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "100% Offline Mode Active",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = theme.textColor
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "No network calls will ever be made for AI. Pepper Reflection Chat remains locked until a BYOK provider is configured.",
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = theme.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedProvider != "NONE") {
                            LiquidOutlinedButton(
                                onClick = {
                                    isTesting = true
                                    testResult = null
                                    coroutineScope.launch {
                                        val activeKey = when (selectedProvider) {
                                            "GEMINI" -> geminiKey
                                            "ANTHROPIC" -> anthropicKey
                                            else -> ""
                                        }
                                        val activeModel = when (selectedProvider) {
                                            "GEMINI" -> geminiModel.trim()
                                            "ANTHROPIC" -> anthropicModel.trim()
                                            "OLLAMA" -> ollamaModel.trim()
                                            else -> ""
                                        }
                                        if (activeModel.isBlank()) {
                                            isTesting = false
                                            testSuccess = false
                                            testResult = "✗ Please write a model ID above before testing."
                                            return@launch
                                        }
                                        val res = MultiAiService.testConnection(
                                            provider = selectedProvider,
                                            apiKey = activeKey,
                                            baseUrl = ollamaBaseUrl,
                                            model = activeModel
                                        )
                                        isTesting = false
                                        if (res.isSuccess) {
                                            testSuccess = true
                                            testResult = "✓ Verified: ${res.getOrNull()}"
                                        } else {
                                            testSuccess = false
                                            testResult = "✗ Error: ${res.exceptionOrNull()?.message}"
                                        }
                                    }
                                },
                                enabled = !isTesting,
                                cornerRadius = 18.dp,
                                borderColor = theme.accentColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Testing connection...")
                                } else {
                                    Icon(imageVector = Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Test $selectedProvider Connection")
                                }
                            }

                            testResult?.let { msg ->
                                Text(
                                    text = msg,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (testSuccess) Color(0xFF10B981) else Color(0xFFEF4444)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GuideSection(
                            title = "WHAT IS BYOK (BRING YOUR OWN KEY)?",
                            content = "In standard corporate apps, your journal entries pass through a company backend server that logs, analyzes, and bills your usage. With Offgrid's BYOK architecture, there is NO intermediate server. You supply your own direct API key. Requests go 100% directly from your physical Android phone to the AI provider endpoint via encrypted HTTPS."
                        )

                        GuideSection(
                            title = "WHAT HAPPENS WHEN YOU USE AI?",
                            content = "• Only the specific prompt or the text excerpt you explicitly request Pepper to reflect upon is transmitted.\n• Your local journal database is NEVER uploaded or synced in the background.\n• When using Ollama, data NEVER leaves your private local Wi-Fi network.\n• Google Gemini and Anthropic Claude developer API agreements state that API-transmitted data is not used to train global public models."
                        )

                        GuideSection(
                            title = "HOW TO GET KEYS (STEP-BY-STEP)",
                            content = "1. Google Gemini: Visit ai.studio.google.com, sign in with your Google account, click 'Get API Key'. Free tier allows 15 requests/minute.\n\n2. Anthropic Claude: Visit console.anthropic.com, create an account, generate an API key under 'Settings'.\n\n3. Ollama: Download and run 'ollama' on your home Mac/PC/Linux machine (ollama.com). Run 'ollama run llama3.2'. Enter your computer's IP address in Offgrid. Zero cost, 100% private."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidOutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        cornerRadius = 18.dp,
                        borderColor = theme.borderColor.copy(alpha = 0.5f)
                    ) {
                        Text("Cancel", color = theme.textSecondary)
                    }

                    LiquidButton(
                        onClick = {
                            val key = when (selectedProvider) {
                                "GEMINI" -> geminiKey.trim()
                                "ANTHROPIC" -> anthropicKey.trim()
                                else -> ""
                            }
                            val model = when (selectedProvider) {
                                "GEMINI" -> geminiModel.trim()
                                "ANTHROPIC" -> anthropicModel.trim()
                                "OLLAMA" -> ollamaModel.trim()
                                else -> ""
                            }
                            val url = if (selectedProvider == "OLLAMA") ollamaBaseUrl.trim() else ""
                            onSaveConfig(selectedProvider, key, model, url)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("save_byok_button"),
                        cornerRadius = 18.dp
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Configuration", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideSection(title: String, content: String) {
    val theme = LocalOffgridTheme.current
    Surface(
        shape = SquircleShape(16.dp),
        color = if (theme.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFF8F9FA),
        border = BorderStroke(1.dp, if (theme.isDark) Color.White.copy(alpha = 0.14f) else theme.borderColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = theme.accentColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = content,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = theme.textColor.copy(alpha = 0.85f)
            )
        }
    }
}
