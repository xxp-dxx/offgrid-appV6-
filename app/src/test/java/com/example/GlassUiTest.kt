package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassStage
import com.example.ui.components.SquircleShape
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.OffgridThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlassUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun squircleShape_generatesValidBoundsAcrossEdgeSizes() {
        val density = Density(2f)
        val shape = SquircleShape(24.dp)

        // Zero size safely returns empty rectangle outline
        val zeroOutline = shape.createOutline(Size.Zero, LayoutDirection.Ltr, density)
        assertTrue(zeroOutline is Outline.Rectangle)

        // Normal size generates non-empty generic superellipse path matching bounds
        val normalSize = Size(400f, 180f)
        val outline = shape.createOutline(normalSize, LayoutDirection.Ltr, density)
        assertTrue(outline is Outline.Generic)
        val bounds = (outline as Outline.Generic).path.getBounds()
        assertFalse(bounds.isEmpty)
        assertEquals(0f, bounds.left, 1f)
        assertEquals(0f, bounds.top, 1f)
        assertEquals(400f, bounds.right, 1f)
        assertEquals(180f, bounds.bottom, 1f)

        // Tiny pill size clamps corner radius safely without NaN
        val tinySize = Size(20f, 20f)
        val tinyOutline = shape.createOutline(tinySize, LayoutDirection.Ltr, density) as Outline.Generic
        val tinyBounds = tinyOutline.path.getBounds()
        assertFalse(tinyBounds.isEmpty)
        assertTrue(tinyBounds.width in 18f..21f)
        assertTrue(tinyBounds.height in 18f..21f)
    }

    @Test
    fun squircleShape_equalityAndHashCode() {
        assertEquals(SquircleShape(18.dp), SquircleShape(18.dp))
        assertEquals(SquircleShape(18.dp).hashCode(), SquircleShape(18.dp).hashCode())
        assertNotEquals(SquircleShape(18.dp), SquircleShape(24.dp))
        assertEquals(Rect(0f, 0f, 0f, 0f), (SquircleShape(10.dp).createOutline(Size.Zero, LayoutDirection.Ltr, Density(1f)) as Outline.Rectangle).rect)
    }

    @Test
    fun liquidGlassStage_rendersForegroundBackdropAndInteractiveControls() {
        var fabClicks = 0
        var btnClicks = 0
        val glassTheme = OffgridThemes.allThemes.first { it.isGlass }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides glassTheme) {
                LiquidGlassStage(
                    theme = glassTheme,
                    backdropContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GlassSurface(
                                modifier = Modifier
                                    .padding(24.dp)
                                    .testTag("backdrop_glass_card")
                            ) {
                                Text("Diary Entry Behind Glass", modifier = Modifier.padding(16.dp))
                            }
                        }
                    },
                    overlayContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GlassSurface(
                                useForegroundBackdrop = true,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .testTag("floating_glass_header")
                            ) {
                                LiquidButton(
                                    onClick = { btnClicks++ },
                                    modifier = Modifier.testTag("liquid_action_btn")
                                ) {
                                    Text("Action")
                                }
                            }
                            LiquidGlassButton(
                                onClick = { fabClicks++ },
                                useForegroundBackdrop = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .testTag("floating_glass_fab")
                            ) {
                                Text("Write Today")
                            }
                        }
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("backdrop_glass_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("floating_glass_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("liquid_action_btn").performClick()
        composeTestRule.onNodeWithTag("floating_glass_fab").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, btnClicks)
        assertEquals(1, fabClicks)
    }

    @Test
    fun brutalistNoirTheme_existsWithCustomFontsAndMonochromeGlassSpec() {
        val noir = OffgridThemes.getThemeById("LIQUID_BRUTALIST_NOIR")
        assertEquals("LIQUID_BRUTALIST_NOIR", noir.id)
        assertEquals("Liquid Glass Brutalist Noir", noir.name)
        assertTrue(noir.isPremium)
        assertTrue(noir.isDark)
        assertTrue(noir.isGlass)
        assertEquals(com.example.ui.theme.SpaceGroteskFontFamily, noir.fontFamily)
        assertEquals(com.example.ui.theme.JetBrainsMonoFontFamily, noir.monoFontFamily)
        assertTrue(OffgridThemes.premiumThemes.any { it.id == "LIQUID_BRUTALIST_NOIR" })
    }

    @Test
    fun groqProvider_isCompletelyRemovedFromSettingsAndMultiAiService() {
        val providerNames = com.example.data.AiProviderType.entries.map { it.name }
        assertFalse("GROQ should be removed from AiProviderType", providerNames.contains("GROQ"))

        val legacyGroqSettings = com.example.data.AppSettings(
            aiProvider = "GROQ",
            groqApiKey = "gsk_legacy_key",
            groqModel = "llama-3.3-70b-versatile"
        )
        assertFalse("Legacy GROQ setting must not report BYOK configured", legacyGroqSettings.isByokConfigured)
        assertEquals("Not Configured", legacyGroqSettings.activeProviderLabel)
    }

    @Test
    fun pepperSheet_whenNoByok_blocksChatAndShowsNoFalseGemini35Claim() {
        val unconfigured = com.example.data.AppSettings(
            aiProvider = "NONE",
            geminiApiKey = ""
        )
        var openByokClicks = 0
        var sendAttempts = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_BRUTALIST_NOIR) {
                com.example.ui.PepperSheetContent(
                    settings = unconfigured,
                    messages = emptyList(),
                    coaching = emptyList(),
                    isThinking = false,
                    onOpenByok = { openByokClicks++ },
                    onSendMessage = { sendAttempts++ },
                    onAnalyzeProse = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // False Gemini 3.5 Flash claim must NOT appear
        assertTrue(
            "Must not claim Gemini 3.5 Flash (BYOK Active) when unconfigured",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("3.5", substring = true)).fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("pepper_byok_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pepper_byok_required_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pepper_chat_input").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("pepper_send_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("pepper_setup_byok_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, openByokClicks)
        assertEquals(0, sendAttempts)
    }

    @Test
    fun byokDialog_doesNotRenderGroqOption() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                com.example.ui.components.ByokDialog(
                    currentSettings = com.example.data.AppSettings(),
                    onSaveConfig = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        assertTrue(
            "ByokDialog must not display Groq anywhere",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Groq", substring = true, ignoreCase = true))
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun dialogContainerColor_isHighOpacityEvenOnGlassThemes() {
        val darkGlassBg = com.example.ui.components.offgridDialogContainerColor(OffgridThemes.LIQUID_GLASS)
        val lightGlassBg = com.example.ui.components.offgridDialogContainerColor(OffgridThemes.LIQUID_FROST)
        val noirGlassBg = com.example.ui.components.offgridDialogContainerColor(OffgridThemes.LIQUID_BRUTALIST_NOIR)

        assertTrue(darkGlassBg.alpha >= 0.90f)
        assertTrue(lightGlassBg.alpha >= 0.90f)
        assertTrue(noirGlassBg.alpha >= 0.90f)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                com.example.ui.NewDiaryDialog(
                    onDismiss = {},
                    onCreate = { _, _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_diary_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_diary_confirm_button").assertIsDisplayed()
    }

    @Test
    fun themeSelectionCard_activeBadgeNeverWrapsVertically() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.LIQUID_GLASS) {
                com.example.ui.ThemeSelectionCard(
                    themeSpec = OffgridThemes.LIQUID_GLASS,
                    isActive = true,
                    isUnlocked = true,
                    onSelect = {},
                    onPreview = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val activeNode = composeTestRule.onNode(androidx.compose.ui.test.hasText("Active ✓"))
        activeNode.assertIsDisplayed()
        val bounds = activeNode.fetchSemanticsNode().boundsInRoot
        assertTrue("Active ✓ pill should be wider than tall (single line), was ${bounds.width}x${bounds.height}", bounds.width > bounds.height)
    }

    @Test
    fun midnightAstro_hasNoGlassAndNoGlassBadge() {
        val astro = OffgridThemes.getThemeById("ASTRO")
        assertFalse("Midnight Astro must NOT have glass", astro.isGlass)
        assertFalse("Midnight Astro must NOT be liquid", astro.isLiquid)
        assertTrue("Midnight Astro must remain premium", astro.isPremium)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides astro) {
                com.example.ui.ThemeSelectionCard(
                    themeSpec = astro,
                    isActive = true,
                    isUnlocked = true,
                    onSelect = {},
                    onPreview = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        assertTrue(
            "Midnight Astro card must NOT display a GLASS badge",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("GLASS"))
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun colorGlassMosaic_isLiquidGlassWithMultiHueTiles() {
        val dayMosaic = OffgridThemes.getThemeById("COLOR_GLASS_MOSAIC", isNightForMosaic = false)
        val nightMosaic = OffgridThemes.getThemeById("COLOR_GLASS_MOSAIC", isNightForMosaic = true)

        assertEquals("Color Glass Mosaic", dayMosaic.name)
        assertTrue(dayMosaic.isPremium)
        assertTrue("Color Glass Mosaic must be glass", dayMosaic.isGlass)
        assertTrue("Color Glass Mosaic must use liquid glass rendering", dayMosaic.isLiquid)
        assertTrue(dayMosaic.isMosaic)
        assertTrue(dayMosaic.mosaicTileColors.distinct().size >= 5)

        assertTrue("Night mosaic must remain dark & reflective", nightMosaic.isDark)
        assertTrue(nightMosaic.isGlass)
        assertTrue("Night mosaic must use liquid glass rendering", nightMosaic.isLiquid)
        assertTrue(nightMosaic.isMosaic)
    }

    @Test
    fun solarLocationEngine_resolvesItalyEntryDetectionRandomFallbackAndMoonlight() {
        // Explicit "Italy" resolves to Europe/Rome
        val italyDay = com.example.data.SolarLocationEngine.computeSolarState("Italy", hourOverride = 13.0f)
        assertEquals("Italy", italyDay.locationLabel)
        assertEquals("Europe/Rome", italyDay.zoneId)
        assertFalse(italyDay.isRandomLocation)
        assertFalse(italyDay.isNight)
        assertEquals("Daylight Sun", italyDay.phaseLabel)

        // Nighttime switches to Moonlight with darker plastic base
        val italyNight = com.example.data.SolarLocationEngine.computeSolarState("Italy", hourOverride = 23.0f)
        assertTrue(italyNight.isNight)
        assertEquals("Moonlight", italyNight.phaseLabel)
        assertTrue(
            "Moonlight plastic base should be darker than daylight plastic",
            italyNight.plasticBaseColor.red < italyDay.plasticBaseColor.red
        )

        // Blank location uses a random fallback location
        val randomSolar = com.example.data.SolarLocationEngine.computeSolarState("", hourOverride = 13.0f)
        assertTrue(randomSolar.isRandomLocation)
        assertTrue(randomSolar.locationLabel.isNotBlank())

        // Journal entry mentioning "I live in Italy" auto-detects Italy
        val detected = com.example.data.SolarLocationEngine.detectLocationFromEntries(
            listOf(
                com.example.data.DiaryEntry(
                    diaryId = 1L,
                    date = "2026-11-14",
                    title = "Morning espresso",
                    content = "I live in Italy and the light this morning feels golden."
                )
            )
        )
        assertEquals("Italy", detected)
    }

    @Test
    fun colorGlassMosaic_rendersMultiColoredLiquidGlassAnd3DCastersInDayAndMoonlight() {
        val dayMosaic = OffgridThemes.getThemeById("COLOR_GLASS_MOSAIC", isNightForMosaic = false)
        val nightSolar = com.example.data.SolarLocationEngine.computeSolarState("Italy", hourOverride = 23.0f)
        var hasBackdropLayer = false
        var hasForegroundLayer = false
        var capturedRegistry: com.example.ui.components.MosaicCasterRegistry? = null

        composeTestRule.setContent {
            com.example.ui.theme.OffgridTheme(
                themeSpec = dayMosaic,
                solarLightState = nightSolar,
                mosaicLightAngleDeg = 135f
            ) {
                LiquidGlassStage(
                    theme = dayMosaic,
                    backdropContent = {
                        hasBackdropLayer = com.example.ui.components.LocalBackdropGlassLayer.current != null
                        hasForegroundLayer = com.example.ui.components.LocalForegroundGlassLayer.current != null
                        capturedRegistry = com.example.ui.components.LocalMosaicCasterRegistry.current

                        androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                            GlassSurface(
                                mosaicSlot = 0,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .testTag("mosaic_card_0")
                            ) {
                                Text("Cobalt Liquid Tile", modifier = Modifier.padding(16.dp))
                            }
                            GlassSurface(
                                mosaicSlot = 3,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .testTag("mosaic_card_3")
                            ) {
                                Text("Rose Liquid Tile", modifier = Modifier.padding(16.dp))
                            }
                            com.example.ui.components.GlassPillChip(
                                mosaicSlot = 2,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .testTag("mosaic_chip_2")
                            ) {
                                Text("Emerald Chip")
                            }
                        }
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mosaic_card_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mosaic_card_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mosaic_chip_2").assertIsDisplayed()
        val capturedCasterCount = capturedRegistry?.topVisibleCasters(
            hostOrigin = androidx.compose.ui.geometry.Offset.Zero,
            viewportWidth = 1080f,
            viewportHeight = 2400f
        )?.size ?: 0
        assertTrue("LocalBackdropGlassLayer must be provided for body cards", hasBackdropLayer)
        assertTrue("LocalForegroundGlassLayer must be provided for floating overlays", hasForegroundLayer)
        assertTrue("Visible mosaic tiles should register as 3D reflection casters (found $capturedCasterCount)", capturedCasterCount >= 2)
    }

    @Test
    fun colorGlassMosaic_foregroundOverlayDoesNotRegisterAsBackdropCaster() {
        val dayMosaic = OffgridThemes.getThemeById("COLOR_GLASS_MOSAIC", isNightForMosaic = false)
        var capturedRegistry: com.example.ui.components.MosaicCasterRegistry? = null
        var overlayClicks = 0

        composeTestRule.setContent {
            com.example.ui.theme.OffgridTheme(themeSpec = dayMosaic) {
                LiquidGlassStage(
                    theme = dayMosaic,
                    backdropContent = {
                        capturedRegistry = com.example.ui.components.LocalMosaicCasterRegistry.current
                        GlassSurface(
                            mosaicSlot = 0,
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("body_diary_tile")
                        ) {
                            Text("Body Diary Card", modifier = Modifier.padding(16.dp))
                        }
                    },
                    overlayContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LiquidGlassButton(
                                onClick = { overlayClicks++ },
                                useForegroundBackdrop = true,
                                mosaicSlot = 3,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp)
                                    .testTag("overlay_write_button")
                            ) {
                                Text("Write Today")
                            }
                        }
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        val casters = capturedRegistry?.topVisibleCasters(
            hostOrigin = androidx.compose.ui.geometry.Offset.Zero,
            viewportWidth = 1080f,
            viewportHeight = 2400f
        ).orEmpty()
        assertEquals("Only body card should register as a backdrop caster, never foreground overlay", 1, casters.size)
        val expectedBodyTint = dayMosaic.mosaicTileColors[0]
        assertEquals(expectedBodyTint, casters.first().color)

        composeTestRule.onNodeWithTag("overlay_write_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, overlayClicks)
    }

    @Test
    fun mosaicCasterRegistry_tracksScrollMovementReactivelyAndBoundsHolderDeduplicates() {
        val registry = com.example.ui.components.MosaicCasterRegistry()
        val boundsHolder = com.example.ui.components.LiquidBoundsHolder()
        val key = Any()
        val red = androidx.compose.ui.graphics.Color.Red

        assertEquals(0, registry.version)
        registry.update(key, Rect(0f, 100f, 400f, 300f), red, 1.0f)
        assertEquals(1, registry.version)

        // Sub-pixel jitter below threshold does not spam redraws
        registry.update(key, Rect(0.1f, 100.2f, 400.1f, 300.2f), red, 1.0f)
        assertEquals(1, registry.version)

        // Real scroll offset bumps version so backdrop slices re-render in lockstep
        registry.update(key, Rect(0f, 60f, 400f, 260f), red, 1.0f)
        assertEquals(2, registry.version)

        boundsHolder.update(Rect(0f, 60f, 400f, 260f))
        assertEquals(60f, boundsHolder.boundsInRoot.top, 0.01f)
    }

    @Test
    fun ancientGreeceAndAncientChinaThemes_haveSignatureFontsAndLiquidGlass() {
        val greece = OffgridThemes.getThemeById("ANCIENT_GREECE")
        assertEquals("Ancient Greece", greece.name)
        assertTrue(greece.isPremium)
        assertFalse(greece.isDark)
        assertTrue(greece.isGlass)
        assertTrue(greece.isLiquid)
        assertEquals(com.example.ui.theme.EbGaramondFontFamily, greece.fontFamily)

        val china = OffgridThemes.getThemeById("ANCIENT_CHINA")
        assertEquals("Ancient China", china.name)
        assertTrue(china.isPremium)
        assertTrue(china.isDark)
        assertTrue(china.isGlass)
        assertTrue(china.isLiquid)
        assertEquals(com.example.ui.theme.SpectralFontFamily, china.fontFamily)

        assertTrue(OffgridThemes.allThemes.size >= 20)
        assertTrue(OffgridThemes.premiumThemes.any { it.id == "ANCIENT_GREECE" })
        assertTrue(OffgridThemes.premiumThemes.any { it.id == "ANCIENT_CHINA" })
    }

    @Test
    fun topBar_displaysV71CldBadge() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.ANCIENT_CHINA) {
                com.example.ui.components.OffgridTopHeader(
                    onOpenSearch = {},
                    onOpenThemeStudio = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("V7.1 CLD")).assertIsDisplayed()
    }

    @Test
    fun monthlyZineDialog_rendersWithAncientGreeceGlassBackdrop() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalOffgridTheme provides OffgridThemes.ANCIENT_GREECE) {
                com.example.ui.components.MonthlyZineDialog(
                    diary = com.example.data.Diary(id = 1L, name = "Aegean Notes", colorHex = "#1D4E89"),
                    allEntries = listOf(
                        com.example.data.DiaryEntry(
                            diaryId = 1L,
                            date = "2026-11-18",
                            title = "Parthenon Morning",
                            content = "Sunlight across Pentelic marble pillars."
                        )
                    ),
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("monthly_zine_dialog").assertIsDisplayed()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("OFFGRID LITERARY PRESS")).assertIsDisplayed()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Parthenon Morning")).performScrollTo().assertIsDisplayed()
    }
}

