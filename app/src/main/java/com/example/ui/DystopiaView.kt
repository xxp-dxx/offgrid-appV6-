package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel

@Composable
fun DystopiaView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val game by viewModel.dystopiaGame.collectAsState()
    val draftText by viewModel.dystopiaDraft.collectAsState()
    val isScanning by viewModel.isDystopiaScanning.collectAsState()
    val scanMessage by viewModel.dystopiaScanMessage.collectAsState()
    val statusText by viewModel.dystopiaStatus.collectAsState()

    val currentTheme = LocalOffgridTheme.current

    val wordCount = remember(draftText) {
        draftText.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }.size
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0A0A0A),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
                    .border(width = 1.dp, color = Color.White.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DAY ${game.day}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                        Text(
                            text = "•",
                            color = Color(0xFF555555)
                        )
                        Text(
                            text = if (game.isGameOver) "DETENTION" else statusText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (game.isGameOver) Color(0xFFFF3333) else Color(0xFF4EFF91)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Toggle Brutalist I and II
                        TextButton(
                            onClick = {
                                val nextTheme = if (currentTheme.id == "BRUTALIST_1") OffgridThemes.BRUTALIST_2 else OffgridThemes.BRUTALIST_1
                                viewModel.selectTheme(nextTheme)
                            }
                        ) {
                            Text(
                                text = if (currentTheme.id == "BRUTALIST_2") "STYLE: II" else "STYLE: I",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color(0xFF888888)
                            )
                        }

                        TextButton(onClick = { viewModel.navigateTo(AppScreen.LIBRARY) }) {
                            Text(
                                text = "← EXIT",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color(0xFF888888)
                            )
                        }
                    }
                }

                // 30 Days Tracker Dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (d in 1..30) {
                        val dotColor = when {
                            d < game.day -> Color(0xFF4EFF91)
                            d == game.day && game.isGameOver -> Color(0xFFFF3333)
                            d == game.day -> Color.White
                            else -> Color(0xFF252525)
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0A0A0A))
        ) {
            if (game.isGameOver) {
                // Game Over Screen
                GameOverSection(
                    day = game.day,
                    reason = game.currentDirective,
                    onRetry = { viewModel.startDystopia() }
                )
            } else if (game.hasWon) {
                // Victory Screen
                VictorySection(
                    onPlayAgain = { viewModel.startDystopia() }
                )
            } else {
                // Active Game Area
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    // Regime Directive Box
                    Surface(
                        color = Color(0xFF111111),
                        shape = RoundedCornerShape(0.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333333)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "REGIME DIRECTIVE — MANDATORY DISCOURSE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = Color(0xFF888888)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = game.currentDirective,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = Color(0xFFCCCCCC)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Textarea Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141414))
                            .border(1.dp, Color(0xFF333333))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY LOG SUBMISSION",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = Color(0xFF888888)
                        )

                        Text(
                            text = "$wordCount / 40 WORDS",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (wordCount >= 40) Color(0xFF4EFF91) else Color(0xFF888888)
                        )
                    }

                    // Input Textarea
                    BasicTextField(
                        value = draftText,
                        onValueChange = { viewModel.updateDystopiaDraft(it) },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 24.sp,
                            color = Color.White
                        ),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 160.dp)
                            .border(1.dp, Color(0xFF333333))
                            .background(Color(0xFF0D0D0D))
                            .padding(16.dp)
                            .testTag("dystopia_text_input"),
                        decorationBox = { innerTextField ->
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "Begin your daily report, citizen...\n\nStay in character. Do not use prohibited words.\nSubmit at least 40 words of compliant reflection.",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    lineHeight = 22.sp,
                                    color = Color(0xFF333333)
                                )
                            }
                            innerTextField()
                        }
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Submit Button
                    Button(
                        onClick = { viewModel.submitDystopiaReport(draftText) },
                        enabled = wordCount >= 40 && !isScanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                            disabledContainerColor = Color(0xFF222222),
                            disabledContentColor = Color(0xFF555555)
                        ),
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("submit_dystopia_report")
                    ) {
                        Text(
                            text = if (isScanning) "ANALYZING REPORT..." else "TRANSMIT LOG TO REGIME →",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            // Scanning Overlay
            if (isScanning) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = scanMessage,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 2.sp,
                            color = Color.White
                        )
                        LinearProgressIndicator(
                            color = Color.White,
                            trackColor = Color(0xFF222222),
                            modifier = Modifier.width(220.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameOverSection(
    day: Int,
    reason: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "GAME OVER",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            letterSpacing = 4.sp,
            color = Color(0xFFFF3333)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "YOU SURVIVED ${day - 1} DAYS",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            color = Color(0xFF777777)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = reason,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 22.sp,
            color = Color(0xFFBBBBBB),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3333), contentColor = Color.White),
            shape = RoundedCornerShape(0.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("TRY AGAIN", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VictorySection(onPlayAgain: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "YOU SURVIVED",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            letterSpacing = 3.sp,
            color = Color(0xFF4EFF91)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "30 DAYS UNDER THE REGIME",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            color = Color(0xFFCCCCCC)
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Against all odds, you kept your private inner voice intact while the Regime scrutinized every word. You are free.",
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 22.sp,
            color = Color(0xFF888888),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onPlayAgain,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4EFF91), contentColor = Color.Black),
            shape = RoundedCornerShape(0.dp)
        ) {
            Text("PLAY AGAIN", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
    }
}
