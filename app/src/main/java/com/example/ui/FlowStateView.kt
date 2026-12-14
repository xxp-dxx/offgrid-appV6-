package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassStage
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel

@Composable
fun FlowStateView(
    viewModel: OffgridViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current
    val selectedDiary by viewModel.selectedDiary.collectAsState()
    val entryTitle by viewModel.entryTitle.collectAsState()
    val entryContent by viewModel.entryContent.collectAsState()

    val wordCount = remember(entryContent, entryTitle) {
        (entryTitle + " " + entryContent).trim().split("\\s+".toRegex()).filter { it.isNotBlank() }.size
    }

    val flowFontFamily = remember(selectedDiary?.fontStyle, theme.fontFamily, theme.monoFontFamily) {
        when (selectedDiary?.fontStyle) {
            "Space Grotesk" -> SpaceGroteskFontFamily
            "Monospace" -> theme.monoFontFamily
            "Sans" -> FontFamily.SansSerif
            else -> theme.fontFamily
        }
    }

    LiquidGlassStage(
        theme = theme,
        modifier = modifier,
        backdropContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 100.dp, bottom = 120.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Centered Title
                BasicTextField(
                    value = entryTitle,
                    onValueChange = { viewModel.updateTitle(it) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    textStyle = TextStyle(
                        fontFamily = flowFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                        color = theme.textColor,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flow_title_input"),
                    decorationBox = { innerTextField ->
                        if (entryTitle.isEmpty()) {
                            Text(
                                text = "Title...",
                                fontFamily = flowFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 28.sp,
                                color = theme.textSecondary.copy(alpha = 0.35f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(36.dp))

                // Large content textarea
                BasicTextField(
                    value = entryContent,
                    onValueChange = { viewModel.updateContent(it) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    textStyle = TextStyle(
                        fontFamily = flowFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 19.sp,
                        lineHeight = 34.sp,
                        color = theme.textColor
                    ),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 120.dp)
                        .testTag("flow_content_input"),
                    decorationBox = { innerTextField ->
                        if (entryContent.isEmpty()) {
                            Text(
                                text = "Only you and the page.\n\nType uninterrupted...",
                                fontFamily = flowFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 19.sp,
                                lineHeight = 34.sp,
                                color = theme.textSecondary.copy(alpha = 0.35f)
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(140.dp))
            }
        },
        overlayContent = {
            // Floating Liquid Glass Squircle Exit button
            LiquidGlassButton(
                onClick = { viewModel.navigateTo(AppScreen.EDITOR) },
                cornerRadius = 16.dp,
                useForegroundBackdrop = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 20.dp)
                    .testTag("exit_flow_state_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Exit Flow State",
                    tint = theme.textColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Word count glass pill badge in bottom center
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .widthIn(max = 180.dp),
                cornerRadius = 16.dp,
                refractStrength = 28f,
                blurRadius = 10f,
                useForegroundBackdrop = true
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$wordCount words",
                        fontFamily = theme.monoFontFamily,
                        fontSize = 12.sp,
                        color = theme.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    )
}

