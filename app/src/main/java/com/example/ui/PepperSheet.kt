package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.ui.components.GlassPillChip
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.theme.LocalOffgridTheme
import com.example.viewmodel.ChatMessage
import com.example.viewmodel.CoachingFeedback
import com.example.viewmodel.OffgridViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PepperModalSheet(
    viewModel: OffgridViewModel,
    onDismiss: () -> Unit
) {
    val messages by viewModel.pepperMessages.collectAsState()
    val coaching by viewModel.pepperCoaching.collectAsState()
    val isThinking by viewModel.isPepperThinking.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = offgridDialogContainerColor(LocalOffgridTheme.current),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SquircleShape(30.dp),
        dragHandle = {
            val theme = LocalOffgridTheme.current
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(SquircleShape(4.dp))
                    .background(theme.textSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        PepperSheetContent(
            settings = settings,
            messages = messages,
            coaching = coaching,
            isThinking = isThinking,
            onOpenByok = { viewModel.showByokDialog.value = true },
            onSendMessage = { viewModel.sendPepperMessage(it) },
            onAnalyzeProse = { viewModel.analyzeCurrentWritingWithPepper() },
            onDismiss = onDismiss
        )
    }
}

@Composable
fun PepperSheetContent(
    settings: AppSettings,
    messages: List<ChatMessage>,
    coaching: List<CoachingFeedback>,
    isThinking: Boolean,
    onOpenByok: () -> Unit,
    onSendMessage: (String) -> Unit,
    onAnalyzeProse: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val hasByok = settings.isByokConfigured

    var activeTab by remember { mutableStateOf(0) } // 0 = Chat, 1 = Coach
    var inputPrompt by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
    ) {
        LiquidGlassBackground(theme = theme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        offgridDialogContainerColor(theme).copy(
                            alpha = if (theme.isGlass) 0.44f else 0.72f
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 16.dp)
            ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(SquircleShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(theme.accentColor, theme.accentSecondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✦", color = if (theme.isDark) Color(0xFF070A10) else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(
                        text = "Pepper",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = theme.textColor
                    )
                    Text(
                        text = if (hasByok) {
                            val modelSuffix = settings.activeModelLabel.takeIf { it.isNotBlank() }?.let { " • $it" } ?: " (BYOK Active)"
                            "${settings.activeProviderLabel}$modelSuffix"
                        } else {
                            "BYOK Required • Set up an AI key to chat"
                        },
                        fontSize = 12.sp,
                        color = if (hasByok) Color(0xFF10B981) else Color(0xFFF59E0B),
                        modifier = Modifier.testTag("pepper_byok_status")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidIconButton(
                    onClick = onOpenByok,
                    modifier = Modifier.testTag("pepper_byok_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "Configure BYOK AI Key",
                        tint = if (hasByok) theme.accentColor else theme.textSecondary
                    )
                }

                LiquidIconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                }
            }
        }

        // Tab selector: Chat vs Coach (Squircle Liquid Glass style)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            shape = SquircleShape(20.dp),
            color = if (theme.isDark) Color.White.copy(alpha = 0.06f) else theme.paperVariant.copy(alpha = 0.65f),
            border = BorderStroke(
                1.dp,
                if (theme.isDark) Color.White.copy(alpha = 0.14f) else theme.borderColor.copy(alpha = 0.45f)
            )
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                val tab0Interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidSpringPress(
                            interactionSource = tab0Interaction,
                            pressedScale = 0.94f,
                            hoveredScale = 1.03f
                        )
                        .clip(SquircleShape(16.dp))
                        .background(if (activeTab == 0) theme.accentColor else Color.Transparent)
                        .clickable(
                            interactionSource = tab0Interaction,
                            indication = ripple(),
                            onClick = { activeTab = 0 }
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reflection Chat",
                        fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = if (activeTab == 0) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
                    )
                }

                val tab1Interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidSpringPress(
                            interactionSource = tab1Interaction,
                            pressedScale = 0.94f,
                            hoveredScale = 1.03f
                        )
                        .clip(SquircleShape(16.dp))
                        .background(if (activeTab == 1) theme.accentColor else Color.Transparent)
                        .clickable(
                            interactionSource = tab1Interaction,
                            indication = ripple(),
                            onClick = { activeTab = 1 }
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Prose Coach",
                        fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = if (activeTab == 1) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
                    )
                }
            }
        }

        if (activeTab == 0) {
            if (!hasByok) {
                // Strictly block Reflection Chat when no BYOK provider is configured
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pepper_byok_required_card"),
                        cornerRadius = 24.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(SquircleShape(14.dp))
                                    .background(theme.accentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "BYOK Required",
                                    tint = theme.accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = "BYOK Setup Required",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = theme.textColor
                            )

                            Text(
                                text = "Pepper Reflection Chat only speaks directly with your chosen AI provider (Gemini, Claude, or local Ollama). Configure your own API key to unlock chat.",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = theme.textSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            LiquidButton(
                                onClick = onOpenByok,
                                cornerRadius = 18.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("pepper_setup_byok_button")
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Set up BYOK", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            } else {
                // Active BYOK Chat Tab
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { msg ->
                        GlassChatBubble(message = msg)
                    }

                    if (isThinking) {
                        item {
                            Surface(
                                shape = SquircleShape(16.dp),
                                color = theme.accentColor.copy(alpha = 0.12f),
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 2.dp,
                                        color = theme.accentColor
                                    )
                                    Text(
                                        text = "Pepper is reflecting...",
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 12.sp,
                                        color = theme.accentColor
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Prompt suggestions (Squircle Glass Chips)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPillChip(
                        cornerRadius = 14.dp,
                        onClick = { onSendMessage("Reflect deeply on what I have written in my journal today.") }
                    ) {
                        Text("✦ Reflect on today", fontSize = 11.5.sp, color = theme.textColor)
                    }
                    GlassPillChip(
                        cornerRadius = 14.dp,
                        onClick = { onSendMessage("Give me an introspective question to explore my inner clarity.") }
                    ) {
                        Text("✦ Untie my pen", fontSize = 11.5.sp, color = theme.textColor)
                    }
                }
            }

            // Input bar (Locked/disabled when BYOK is not configured)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = if (hasByok) inputPrompt else "",
                    onValueChange = { if (hasByok) inputPrompt = it },
                    enabled = hasByok,
                    placeholder = {
                        Text(
                            text = if (hasByok) "Ask Pepper anything..." else "Configure BYOK (🔑) to unlock chat...",
                            fontSize = 13.sp,
                            color = theme.textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pepper_chat_input"),
                    shape = SquircleShape(18.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.accentColor,
                        unfocusedBorderColor = if (theme.isDark) Color.White.copy(alpha = 0.16f) else theme.borderColor.copy(alpha = 0.5f),
                        disabledBorderColor = if (theme.isDark) Color.White.copy(alpha = 0.10f) else theme.borderColor.copy(alpha = 0.3f),
                        focusedContainerColor = if (theme.isDark) Color.White.copy(alpha = 0.06f) else Color.White,
                        unfocusedContainerColor = if (theme.isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.8f),
                        disabledContainerColor = if (theme.isDark) Color.White.copy(alpha = 0.02f) else Color.White.copy(alpha = 0.45f),
                        focusedTextColor = theme.textColor,
                        unfocusedTextColor = theme.textColor
                    )
                )

                val sendEnabled = hasByok && inputPrompt.isNotBlank() && !isThinking
                val sendInteraction = remember { MutableInteractionSource() }
                val sendShape = remember { SquircleShape(16.dp) }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .let { mod ->
                            if (sendEnabled) {
                                mod.liquidSpringPress(
                                    interactionSource = sendInteraction,
                                    pressedScale = 0.84f,
                                    hoveredScale = 1.09f
                                )
                            } else mod
                        }
                        .clip(sendShape)
                        .background(
                            if (sendEnabled) theme.accentColor else theme.borderColor.copy(alpha = 0.4f)
                        )
                        .clickable(
                            enabled = sendEnabled,
                            interactionSource = sendInteraction,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = {
                                onSendMessage(inputPrompt)
                                inputPrompt = ""
                            }
                        )
                        .testTag("pepper_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (theme.isDark) Color(0xFF050A14) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            // Writing Coach Tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                LiquidButton(
                    onClick = onAnalyzeProse,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("analyze_prose_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasByok) "✦ Analyze Prose (${settings.activeProviderLabel})" else "✦ Analyze Prose (Local Heuristics)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isThinking) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = theme.accentColor
                            )
                            Text(
                                text = "Reading your words with care...",
                                fontStyle = FontStyle.Italic,
                                color = theme.textSecondary
                            )
                        }
                    }
                } else if (coaching.isEmpty()) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("✍️", fontSize = 28.sp)
                            Text(
                                text = "Tap 'Analyze Prose' above to receive constructive observations on your cadence, sensory depth, rhythm, and emotional resonance.",
                                fontStyle = FontStyle.Italic,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = theme.textSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(coaching) { item ->
                            GlassCoachingCard(feedback = item)
                        }
                    }
                }
            }
        }
    }
        }
    }
}

@Composable
private fun GlassChatBubble(message: ChatMessage) {
    val theme = LocalOffgridTheme.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = SquircleShape(18.dp),
            color = if (message.isUser) {
                theme.accentColor
            } else {
                if (theme.isDark) Color(0xFF141C2E).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.90f)
            },
            contentColor = if (message.isUser) {
                if (theme.isDark) Color(0xFF050A14) else Color.White
            } else {
                theme.textColor
            },
            border = if (!message.isUser) {
                BorderStroke(
                    1.dp,
                    if (theme.isDark) Color.White.copy(alpha = 0.15f) else theme.borderColor.copy(alpha = 0.4f)
                )
            } else null,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Text(
                text = message.text,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                fontFamily = if (message.isUser) FontFamily.SansSerif else theme.fontFamily,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun GlassCoachingCard(feedback: CoachingFeedback) {
    val theme = LocalOffgridTheme.current

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = SquircleShape(10.dp),
                    color = theme.accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = feedback.type.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = theme.accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = feedback.suggestion,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = theme.textColor
                )
            }

            if (feedback.original.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "“${feedback.original}”",
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.sp,
                    color = theme.textSecondary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = feedback.explanation,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = theme.textColor
            )
        }
    }
}
