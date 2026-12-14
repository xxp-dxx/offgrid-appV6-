package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassPillChip
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidIconButton
import com.example.ui.components.LiquidOutlinedButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.components.offgridOutlinedTextFieldColors
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemeSpec
import com.example.ui.theme.OffgridThemes
import com.example.viewmodel.OffgridViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioSheet(
    viewModel: OffgridViewModel,
    onDismiss: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    val activity = remember(context) { context.findBillingActivity() }
    val settings by viewModel.appSettings.collectAsState()
    val currentTheme by viewModel.currentTheme.collectAsState()
    val previewTheme by viewModel.previewTheme.collectAsState()
    val secondsLeft by viewModel.previewSecondsRemaining.collectAsState()
    val solarState by viewModel.solarState.collectAsState()
    val billingState by viewModel.billingUiState.collectAsState()

    var selectedTab by remember { mutableStateOf(if (currentTheme.isPremium) 1 else 0) } // 0 = Free, 1 = Premium

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = offgridDialogContainerColor(theme),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SquircleShape(30.dp),
        dragHandle = {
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            LiquidGlassBackground(theme = theme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            offgridDialogContainerColor(theme).copy(
                                alpha = if (theme.isGlass) 0.42f else 0.72f
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 20.dp)
                ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Theme Studio",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = theme.textColor
                        )
                        Text("🎨", fontSize = 18.sp)
                    }
                    Text(
                        text = "${OffgridThemes.allThemes.size} Handcrafted Aesthetic Environments",
                        fontSize = 12.sp,
                        color = theme.textSecondary
                    )
                }

                LiquidIconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                }
            }

            // Preview active alert banner if previewing
            if (previewTheme != null) {
                Surface(
                    color = theme.accentColor,
                    shape = SquircleShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Previewing ${previewTheme?.name} (${secondsLeft}s left)",
                            color = if (theme.isDark) Color(0xFF050A14) else Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LiquidTextButton(
                            onClick = { viewModel.cancelThemePreview() },
                            contentColor = if (theme.isDark) Color(0xFF050A14) else Color.White
                        ) {
                            Text("Revert", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Tabs: Free vs Premium (Squircle Glass Pill Switch)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = SquircleShape(20.dp),
                color = if (theme.isDark) Color.White.copy(alpha = 0.06f) else theme.paperVariant.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    if (theme.isDark) Color.White.copy(alpha = 0.12f) else theme.borderColor.copy(alpha = 0.4f)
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
                            .background(if (selectedTab == 0) theme.accentColor else Color.Transparent)
                            .clickable(
                                interactionSource = tab0Interaction,
                                indication = ripple(),
                                onClick = { selectedTab = 0 }
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Free Themes (${OffgridThemes.freeThemes.size})",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (selectedTab == 0) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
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
                            .background(if (selectedTab == 1) theme.accentColor else Color.Transparent)
                            .clickable(
                                interactionSource = tab1Interaction,
                                indication = ripple(),
                                onClick = { selectedTab = 1 }
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Premium (${OffgridThemes.premiumThemes.size})",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (selectedTab == 1) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor
                            )
                            if (settings.isPremiumUnlocked) {
                                Text("✓", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Premium status unlock banner (Google Play Billing)
            if (selectedTab == 1 && !settings.isPremiumUnlocked) {
                Surface(
                    color = if (theme.isDark) Color(0xFF161F33) else theme.paperVariant,
                    shape = SquircleShape(22.dp),
                    border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "⭐ Offgrid Premium Pass",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = theme.textColor
                                )
                                Text(
                                    text = if (billingState.hasPendingPurchase) {
                                        "Payment pending confirmation in Google Play."
                                    } else {
                                        "One-time Google Play purchase. Unlocks Kyoto Sakura, Autumn Ember, Astro, Brutalist & more."
                                    },
                                    fontSize = 11.5.sp,
                                    color = theme.textSecondary
                                )
                            }

                            LiquidButton(
                                onClick = {
                                    activity?.let { viewModel.launchPremiumPurchase(it) }
                                },
                                enabled = !billingState.isPurchasing && !billingState.hasPendingPurchase,
                                cornerRadius = 15.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("theme_studio_unlock_btn")
                            ) {
                                val priceText = billingState.formattedPrice
                                Text(
                                    text = when {
                                        billingState.isPurchasing -> "Opening Play..."
                                        billingState.hasPendingPurchase -> "Pending..."
                                        !priceText.isNullOrBlank() -> "Unlock • $priceText"
                                        else -> "Buy on Play"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Already bought Offgrid Premium?",
                                fontSize = 11.sp,
                                color = theme.textSecondary
                            )
                            LiquidTextButton(
                                onClick = { viewModel.restorePlayPurchases() },
                                modifier = Modifier.testTag("theme_studio_restore_btn")
                            ) {
                                Text(
                                    text = "Restore Purchases",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = theme.accentColor
                                )
                            }
                        }
                    }
                }
            }

            // Theme Cards List
            val listToShow = if (selectedTab == 0) OffgridThemes.freeThemes else OffgridThemes.premiumThemes
            val showMosaicControls = currentTheme.isMosaic || (previewTheme?.isMosaic == true)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showMosaicControls) {
                    item(key = "mosaic_light_controls") {
                        MosaicLightingControlCard(
                            userLocation = settings.userLocation,
                            lightAngleDeg = settings.mosaicLightAngleDeg,
                            solarState = solarState,
                            onSaveLocation = { viewModel.updateUserLocation(it) },
                            onChangeAngle = { viewModel.updateMosaicLightAngle(it) }
                        )
                    }
                }

                items(listToShow, key = { it.id }) { itemTheme ->
                    val resolvedSpec = if (itemTheme.isMosaic) {
                        OffgridThemes.getThemeById(itemTheme.id, isNightForMosaic = solarState.isNight)
                    } else {
                        itemTheme
                    }
                    ThemeSelectionCard(
                        themeSpec = resolvedSpec,
                        isActive = currentTheme.id == itemTheme.id,
                        isUnlocked = !itemTheme.isPremium || settings.isPremiumUnlocked,
                        onSelect = { viewModel.selectTheme(resolvedSpec) },
                        onPreview = { viewModel.startThemePreview(resolvedSpec) }
                    )
                }
            }
        }
            }
        }
    }
}

@Composable
private fun MosaicLightingControlCard(
    userLocation: String,
    lightAngleDeg: Float,
    solarState: com.example.data.SolarLightState,
    onSaveLocation: (String) -> Unit,
    onChangeAngle: (Float) -> Unit
) {
    val theme = LocalOffgridTheme.current
    var locationDraft by remember(userLocation) { mutableStateOf(userLocation) }
    val statusPrefix = if (solarState.isRandomLocation) "Random: ${solarState.locationLabel}" else solarState.locationLabel

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mosaic_lighting_controls"),
        cornerRadius = 22.dp,
        mosaicSlot = 1
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (solarState.isNight) Icons.Default.DarkMode else Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = solarState.sunColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Mosaic Sun/Moon & Light",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = theme.textColor
                    )
                }

                GlassPillChip(cornerRadius = 12.dp, mosaicSlot = 4) {
                    Text(
                        text = "$statusPrefix • ${solarState.localTimeFormatted} • ${solarState.phaseLabel}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.textColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = locationDraft,
                    onValueChange = { locationDraft = it },
                    label = { Text("Location (e.g. Italy, Tokyo, or blank = auto)") },
                    singleLine = true,
                    shape = SquircleShape(14.dp),
                    colors = offgridOutlinedTextFieldColors(theme),
                    leadingIcon = {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = theme.accentColor, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mosaic_location_input")
                )

                LiquidButton(
                    onClick = { onSaveLocation(locationDraft) },
                    cornerRadius = 14.dp,
                    mosaicSlot = 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mosaic_location_apply_btn")
                ) {
                    Text("Set", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Light Direction",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.textColor
                    )
                    Text(
                        text = "${lightAngleDeg.toInt()}°",
                        fontFamily = theme.monoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.accentColor
                    )
                }

                Slider(
                    value = lightAngleDeg,
                    onValueChange = onChangeAngle,
                    valueRange = 0f..360f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mosaic_light_angle_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = theme.accentColor,
                        activeTrackColor = theme.accentColor
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets = listOf(315f to "↖ NW", 45f to "↗ NE", 135f to "↘ SE", 225f to "↙ SW")
                    presets.forEachIndexed { idx, (deg, label) ->
                        GlassPillChip(
                            cornerRadius = 12.dp,
                            mosaicSlot = idx + 2,
                            onClick = { onChangeAngle(deg) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (kotlin.math.abs(lightAngleDeg - deg) < 15f) FontWeight.Bold else FontWeight.Medium,
                                color = theme.textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThemeSelectionCard(
    themeSpec: OffgridThemeSpec,
    isActive: Boolean,
    isUnlocked: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    val activeTheme = LocalOffgridTheme.current
    val cardShape = remember { SquircleShape(24.dp) }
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
                onClick = onSelect
            ),
        shape = cardShape,
        color = themeSpec.paperColor,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) activeTheme.accentColor else themeSpec.borderColor.copy(alpha = 0.6f)
        )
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(text = themeSpec.emoji, fontSize = 22.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = themeSpec.name,
                                fontFamily = themeSpec.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                color = themeSpec.textColor,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (themeSpec.isGlass) {
                                Surface(
                                    shape = SquircleShape(9.dp),
                                    color = themeSpec.accentColor.copy(alpha = 0.20f)
                                ) {
                                    Text(
                                        text = "GLASS",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = themeSpec.accentColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = themeSpec.subtitle,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = themeSpec.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Status chip (never wraps vertically)
                if (isActive) {
                    Surface(
                        color = themeSpec.accentColor,
                        shape = SquircleShape(12.dp)
                    ) {
                        Text(
                            text = "Active ✓",
                            color = if (themeSpec.isDark) Color(0xFF050A14) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                } else if (!isUnlocked) {
                    Surface(
                        color = themeSpec.borderColor.copy(alpha = 0.5f),
                        shape = SquircleShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = themeSpec.textColor, modifier = Modifier.size(12.dp))
                            Text(
                                text = "Premium",
                                color = themeSpec.textColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Color Palette Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (themeSpec.isMosaic && themeSpec.mosaicTileColors.isNotEmpty()) {
                        themeSpec.mosaicTileColors.take(5).forEachIndexed { idx, tileCol ->
                            ColorChip(tileCol, "Mosaic $idx")
                        }
                    } else {
                        ColorChip(themeSpec.paperColor, "Paper")
                        ColorChip(themeSpec.paperVariant, "Surface")
                        ColorChip(themeSpec.accentColor, "Accent")
                        ColorChip(themeSpec.textColor, "Ink")
                        ColorChip(themeSpec.borderColor, "Border")
                    }
                }

                if (!isUnlocked) {
                    LiquidOutlinedButton(
                        onClick = onPreview,
                        cornerRadius = 13.dp,
                        borderColor = themeSpec.accentColor,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("10s Preview", fontSize = 11.5.sp, color = themeSpec.accentColor)
                    }
                } else if (!isActive) {
                    LiquidButton(
                        onClick = onSelect,
                        cornerRadius = 13.dp,
                        containerColor = themeSpec.accentColor,
                        contentColor = if (themeSpec.isDark) Color(0xFF050A14) else Color.White,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Apply", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChip(color: Color, label: String) {
    val chipShape = remember { SquircleShape(8.dp) }
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(chipShape)
            .background(color)
            .border(1.dp, Color.Black.copy(alpha = 0.2f), chipShape)
    )
}

private tailrec fun Context.findBillingActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findBillingActivity()
    else -> null
}
