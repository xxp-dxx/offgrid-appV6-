package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOffgridTheme

@Composable
fun OffgridTopHeader(
    onOpenSearch: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: (() -> Unit)? = null,
    activeAccountUsername: String? = null,
    onOpenDystopia: (() -> Unit)? = null,
    onOpenByok: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        cornerRadius = 26.dp,
        refractStrength = 40f,
        blurRadius = 11f,
        lensZoom = 0.065f,
        useForegroundBackdrop = true,
        mosaicSlot = 0
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Offgrid",
                        fontFamily = theme.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.5).sp,
                        color = theme.accentColor,
                        modifier = Modifier.testTag("app_brand_title")
                    )
                    Surface(
                        shape = SquircleShape(9.dp),
                        color = theme.accentColor.copy(alpha = 0.15f),
                        border = BorderStroke(0.5.dp, theme.accentColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "V7.1 CLD",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp,
                            color = theme.accentColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (activeAccountUsername != null) "@$activeAccountUsername • vault synced" else "your private sanctuary",
                    fontFamily = FontFamily.Serif,
                    fontSize = 11.sp,
                    color = theme.textSecondary.copy(alpha = 0.85f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenAccount != null) {
                    LiquidIconButton(
                        onClick = onOpenAccount,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("account_button")
                    ) {
                        Icon(
                            imageVector = if (activeAccountUsername != null) Icons.Default.VerifiedUser else Icons.Default.AccountCircle,
                            contentDescription = "Offline Account & Vault",
                            tint = if (activeAccountUsername != null) Color(0xFF10B981) else theme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                LiquidIconButton(
                    onClick = onOpenSearch,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search entries",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                LiquidIconButton(
                    onClick = onOpenThemeStudio,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("theme_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Theme Studio",
                        tint = theme.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                LiquidIconButton(
                    onClick = onOpenSettings,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = theme.textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PreviewBanner(
    themeName: String,
    secondsLeft: Int,
    onCancel: () -> Unit,
    onUnlock: () -> Unit,
    priceLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalOffgridTheme.current

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        cornerRadius = 22.dp,
        refractStrength = 34f,
        blurRadius = 11f,
        useForegroundBackdrop = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Previewing $themeName",
                    fontFamily = theme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = theme.textColor
                )
                Text(
                    text = "Reverts in ${secondsLeft}s",
                    fontFamily = theme.monoFontFamily,
                    fontSize = 11.sp,
                    color = theme.accentColor
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidTextButton(
                    onClick = onCancel,
                    cornerRadius = 14.dp,
                    contentColor = theme.textSecondary
                ) {
                    Text("Exit", fontSize = 12.sp)
                }

                LiquidButton(
                    onClick = onUnlock,
                    cornerRadius = 16.dp,
                    containerColor = theme.accentColor,
                    contentColor = if (theme.isDark) Color(0xFF050A14) else Color.White,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = if (!priceLabel.isNullOrBlank()) "Unlock • $priceLabel" else "Unlock ⭐",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

