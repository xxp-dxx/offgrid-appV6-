package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class OffgridThemeSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val emoji: String,
    val isPremium: Boolean,
    val isDark: Boolean,
    val paperColor: Color,
    val paperVariant: Color,
    val accentColor: Color,
    val accentSecondary: Color,
    val textColor: Color,
    val textSecondary: Color,
    val borderColor: Color,
    val fontFamily: FontFamily = FontFamily.SansSerif,
    val monoFontFamily: FontFamily = FontFamily.Monospace,
    val cornerRadius: Dp = 24.dp,
    val isGlass: Boolean = true,
    val isLiquid: Boolean = isGlass,
    val isMosaic: Boolean = false,
    val mosaicTileColors: List<Color> = emptyList(),
    val glassAlpha: Float = 0.14f,
    val colorScheme: ColorScheme
)

object OffgridThemes {
    // --- FLAGSHIP LIQUID GLASS THEMES ---

    val LIQUID_GLASS = OffgridThemeSpec(
        id = "LIQUID_GLASS",
        name = "Liquid Glass",
        subtitle = "Fluid obsidian glass, luminous cyan & organic curves",
        emoji = "🫧",
        isPremium = false,
        isDark = true,
        paperColor = Color(0xFF0A0F1D),
        paperVariant = Color(0x1FFFFFFF),
        accentColor = Color(0xFF53A2FF),
        accentSecondary = Color(0xFFA78BFA),
        textColor = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF94A3B8),
        borderColor = Color(0x38FFFFFF),
        fontFamily = FontFamily.SansSerif,
        cornerRadius = 26.dp,
        isGlass = true,
        glassAlpha = 0.16f,
        colorScheme = darkColorScheme(
            primary = Color(0xFF53A2FF),
            onPrimary = Color(0xFF050A14),
            secondary = Color(0xFFA78BFA),
            background = Color(0xFF070B16),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF0E1526),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0x24FFFFFF),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0x38FFFFFF)
        )
    )

    val LIQUID_FROST = OffgridThemeSpec(
        id = "LIQUID_FROST",
        name = "Liquid Frost",
        subtitle = "Iridescent opal, frosted morning dew & pearl glass",
        emoji = "💎",
        isPremium = false,
        isDark = false,
        paperColor = Color(0xFFF0F4F8),
        paperVariant = Color(0xAAFFFFFF),
        accentColor = Color(0xFF2563EB),
        accentSecondary = Color(0xFF7C3AED),
        textColor = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        borderColor = Color(0x332563EB),
        fontFamily = FontFamily.SansSerif,
        cornerRadius = 26.dp,
        isGlass = true,
        glassAlpha = 0.70f,
        colorScheme = lightColorScheme(
            primary = Color(0xFF2563EB),
            onPrimary = Color.White,
            secondary = Color(0xFF7C3AED),
            background = Color(0xFFE2E8F0),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xCCFFFFFF),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0x332563EB)
        )
    )

    val WARM = OffgridThemeSpec(
        id = "WARM",
        name = "Warm Classic",
        subtitle = "Linen paper, terracotta leather & brass accents",
        emoji = "☀️",
        isPremium = false,
        isDark = false,
        paperColor = Color(0xFFFDF6EC),
        paperVariant = Color(0xFFF5ECD8),
        accentColor = Color(0xFFB5622A),
        accentSecondary = Color(0xFFD4874A),
        textColor = Color(0xFF2C1A0E),
        textSecondary = Color(0xFF6B4C35),
        borderColor = Color(0xFFDBC9A8),
        fontFamily = FontFamily.Serif,
        cornerRadius = 20.dp,
        isGlass = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFFB5622A),
            onPrimary = Color(0xFFFDF6EC),
            secondary = Color(0xFFD4874A),
            background = Color(0xFFF2E8D9),
            onBackground = Color(0xFF2C1A0E),
            surface = Color(0xFFFDF6EC),
            onSurface = Color(0xFF2C1A0E),
            surfaceVariant = Color(0xFFF5ECD8),
            onSurfaceVariant = Color(0xFF6B4C35),
            outline = Color(0xFFDBC9A8)
        )
    )

    val DARK = OffgridThemeSpec(
        id = "DARK",
        name = "Nocturne Dark",
        subtitle = "Espresso shadows and muted bronze",
        emoji = "🌙",
        isPremium = false,
        isDark = true,
        paperColor = Color(0xFF1E1408),
        paperVariant = Color(0xFF281C0D),
        accentColor = Color(0xFFD4874A),
        accentSecondary = Color(0xFFB5622A),
        textColor = Color(0xFFF2E8D9),
        textSecondary = Color(0xFFC4A882),
        borderColor = Color(0xFF3D2B18),
        fontFamily = FontFamily.Serif,
        cornerRadius = 20.dp,
        isGlass = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFFD4874A),
            onPrimary = Color(0xFF1E1408),
            secondary = Color(0xFFB5622A),
            background = Color(0xFF140D05),
            onBackground = Color(0xFFF2E8D9),
            surface = Color(0xFF1E1408),
            onSurface = Color(0xFFF2E8D9),
            surfaceVariant = Color(0xFF281C0D),
            onSurfaceVariant = Color(0xFFC4A882),
            outline = Color(0xFF3D2B18)
        )
    )

    val SEPIA = OffgridThemeSpec(
        id = "SEPIA",
        name = "Sepia Antique",
        subtitle = "Warm library archive and aged ink",
        emoji = "📜",
        isPremium = false,
        isDark = false,
        paperColor = Color(0xFFFFF8EF),
        paperVariant = Color(0xFFF0E2CF),
        accentColor = Color(0xFF9D5B2B),
        accentSecondary = Color(0xFFC17842),
        textColor = Color(0xFF2F2117),
        textSecondary = Color(0xFF6D5744),
        borderColor = Color(0xFFE2D4BC),
        fontFamily = FontFamily.Serif,
        cornerRadius = 20.dp,
        isGlass = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFF9D5B2B),
            onPrimary = Color.White,
            secondary = Color(0xFFC17842),
            background = Color(0xFFF6EFE4),
            onBackground = Color(0xFF2F2117),
            surface = Color(0xFFFFF8EF),
            onSurface = Color(0xFF2F2117),
            surfaceVariant = Color(0xFFF0E2CF),
            onSurfaceVariant = Color(0xFF6D5744),
            outline = Color(0xFFE2D4BC)
        )
    )

    val FOREST = OffgridThemeSpec(
        id = "FOREST",
        name = "Forest Pine",
        subtitle = "Deep moss and woodland stillness",
        emoji = "🌿",
        isPremium = false,
        isDark = false,
        paperColor = Color(0xFFF3F8EF),
        paperVariant = Color(0xFFD8E8CC),
        accentColor = Color(0xFF3D6B2A),
        accentSecondary = Color(0xFF5A8C40),
        textColor = Color(0xFF1C2E15),
        textSecondary = Color(0xFF4A6A3A),
        borderColor = Color(0xFFBECBB0),
        fontFamily = FontFamily.Serif,
        cornerRadius = 20.dp,
        isGlass = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFF3D6B2A),
            onPrimary = Color.White,
            secondary = Color(0xFF5A8C40),
            background = Color(0xFFE8EDDF),
            onBackground = Color(0xFF1C2E15),
            surface = Color(0xFFF3F8EF),
            onSurface = Color(0xFF1C2E15),
            surfaceVariant = Color(0xFFD8E8CC),
            onSurfaceVariant = Color(0xFF4A6A3A),
            outline = Color(0xFFBECBB0)
        )
    )

    val OCEAN = OffgridThemeSpec(
        id = "OCEAN",
        name = "Maritime Indigo",
        subtitle = "Harbor water and coastal slate",
        emoji = "🌊",
        isPremium = false,
        isDark = false,
        paperColor = Color(0xFFF0F8FF),
        paperVariant = Color(0xFFCCE0EC),
        accentColor = Color(0xFF1A6690),
        accentSecondary = Color(0xFF2A88BA),
        textColor = Color(0xFF0D2233),
        textSecondary = Color(0xFF2A5570),
        borderColor = Color(0xFFB0CCDC),
        fontFamily = FontFamily.Serif,
        cornerRadius = 20.dp,
        isGlass = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1A6690),
            onPrimary = Color.White,
            secondary = Color(0xFF2A88BA),
            background = Color(0xFFE0EDF5),
            onBackground = Color(0xFF0D2233),
            surface = Color(0xFFF0F8FF),
            onSurface = Color(0xFF0D2233),
            surfaceVariant = Color(0xFFCCE0EC),
            onSurfaceVariant = Color(0xFF2A5570),
            outline = Color(0xFFB0CCDC)
        )
    )

    val HACKER = OffgridThemeSpec(
        id = "HACKER",
        name = "Terminal Phosphor",
        subtitle = "Monochrome CRT green on black",
        emoji = "💻",
        isPremium = false,
        isDark = true,
        paperColor = Color(0xFF0A120A),
        paperVariant = Color(0xFF0D170D),
        accentColor = Color(0xFF00FF41),
        accentSecondary = Color(0xFF00CC33),
        textColor = Color(0xFF00FF41),
        textSecondary = Color(0xFF00CC33),
        borderColor = Color(0x6600CC33),
        fontFamily = FontFamily.Monospace,
        cornerRadius = 8.dp,
        isGlass = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFF00FF41),
            onPrimary = Color(0xFF050A05),
            secondary = Color(0xFF00CC33),
            background = Color(0xFF050A05),
            onBackground = Color(0xFF00FF41),
            surface = Color(0xFF0A120A),
            onSurface = Color(0xFF00FF41),
            surfaceVariant = Color(0xFF0D170D),
            onSurfaceVariant = Color(0xFF00CC33),
            outline = Color(0x6600CC33)
        )
    )

    val BLUEPRINT = OffgridThemeSpec(
        id = "BLUEPRINT",
        name = "Drafting Blueprint",
        subtitle = "Architectural navy grid and cyan lines",
        emoji = "📐",
        isPremium = false,
        isDark = true,
        paperColor = Color(0xFF0E1E38),
        paperVariant = Color(0xFF122246),
        accentColor = Color(0xFF4D8ED0),
        accentSecondary = Color(0xFF6AAAE0),
        textColor = Color(0xFFBDD0EE),
        textSecondary = Color(0xFF7099C8),
        borderColor = Color(0xFF1D3E7C),
        fontFamily = FontFamily.Monospace,
        cornerRadius = 8.dp,
        isGlass = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFF4D8ED0),
            onPrimary = Color(0xFF09152A),
            secondary = Color(0xFF6AAAE0),
            background = Color(0xFF09152A),
            onBackground = Color(0xFFBDD0EE),
            surface = Color(0xFF0E1E38),
            onSurface = Color(0xFFBDD0EE),
            surfaceVariant = Color(0xFF122246),
            onSurfaceVariant = Color(0xFF7099C8),
            outline = Color(0xFF1D3E7C)
        )
    )

    // --- PAID / PREMIUM THEMES ---

    val SAKURA = OffgridThemeSpec(
        id = "SAKURA",
        name = "Kyoto Sakura",
        subtitle = "Drifting cherry petals, blossom silk glass & plum ink",
        emoji = "🌸",
        isPremium = true,
        isDark = false,
        paperColor = Color(0xFFFFF6FA),
        paperVariant = Color(0xFFF9E6EE),
        accentColor = Color(0xFFC4517A),
        accentSecondary = Color(0xFFE07BA0),
        textColor = Color(0xFF2D0D1C),
        textSecondary = Color(0xFF7A3A55),
        borderColor = Color(0xFFF0CCDA),
        fontFamily = FontFamily.Serif,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 24.dp,
        isGlass = true,
        isLiquid = true,
        glassAlpha = 0.62f,
        colorScheme = lightColorScheme(
            primary = Color(0xFFC4517A),
            onPrimary = Color.White,
            secondary = Color(0xFFE07BA0),
            background = Color(0xFFFDF0F5),
            onBackground = Color(0xFF2D0D1C),
            surface = Color(0xFFFFF6FA),
            onSurface = Color(0xFF2D0D1C),
            surfaceVariant = Color(0xFFF9E6EE),
            onSurfaceVariant = Color(0xFF7A3A55),
            outline = Color(0xFFF0CCDA)
        )
    )

    val AUTUMN = OffgridThemeSpec(
        id = "AUTUMN",
        name = "Autumn Ember",
        subtitle = "Warm hearth embers, roasted chestnut & maple amber",
        emoji = "🍂",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF22150A),
        paperVariant = Color(0xFF2F1D0E),
        accentColor = Color(0xFFEB7D24),
        accentSecondary = Color(0xFFF5A642),
        textColor = Color(0xFFF5E2C4),
        textSecondary = Color(0xFFD4A870),
        borderColor = Color(0xFF7A4A1A),
        fontFamily = FontFamily.Serif,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 22.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFFEB7D24),
            onPrimary = Color(0xFF22150A),
            secondary = Color(0xFFF5A642),
            background = Color(0xFF1A0F06),
            onBackground = Color(0xFFF5E2C4),
            surface = Color(0xFF22150A),
            onSurface = Color(0xFFF5E2C4),
            surfaceVariant = Color(0xFF2F1D0E),
            onSurfaceVariant = Color(0xFFD4A870),
            outline = Color(0xFF7A4A1A)
        )
    )

    val MATCHA = OffgridThemeSpec(
        id = "MATCHA",
        name = "Matcha Ceremony",
        subtitle = "Washi paper grain, chawan water ripples & stone tea",
        emoji = "🍵",
        isPremium = true,
        isDark = false,
        paperColor = Color(0xFFF5FBF3),
        paperVariant = Color(0xFFE1F0DC),
        accentColor = Color(0xFF437A3C),
        accentSecondary = Color(0xFF68A860),
        textColor = Color(0xFF0E200C),
        textSecondary = Color(0xFF3E5E38),
        borderColor = Color(0xFFBFD8B6),
        fontFamily = FontFamily.Serif,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 22.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFF437A3C),
            onPrimary = Color.White,
            secondary = Color(0xFF68A860),
            background = Color(0xFFEAF4E8),
            onBackground = Color(0xFF0E200C),
            surface = Color(0xFFF5FBF3),
            onSurface = Color(0xFF0E200C),
            surfaceVariant = Color(0xFFE1F0DC),
            onSurfaceVariant = Color(0xFF3E5E38),
            outline = Color(0xFFBFD8B6)
        )
    )

    val ASTRO = OffgridThemeSpec(
        id = "ASTRO",
        name = "Midnight Astro",
        subtitle = "Deep cosmos velvet, twinkling starfield & nebula",
        emoji = "🌌",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF040712),
        paperVariant = Color(0xFF0C1329),
        accentColor = Color(0xFF7B9BFF),
        accentSecondary = Color(0xFFC084FC),
        textColor = Color(0xFFE2EDFF),
        textSecondary = Color(0xFF8AA8E0),
        borderColor = Color(0xFF283E7A),
        fontFamily = SpaceGroteskFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 24.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFF7B9BFF),
            onPrimary = Color(0xFF040712),
            secondary = Color(0xFFC084FC),
            background = Color(0xFF040712),
            onBackground = Color(0xFFE2EDFF),
            surface = Color(0xFF0C1329),
            onSurface = Color(0xFFE2EDFF),
            surfaceVariant = Color(0xFF141E3D),
            onSurfaceVariant = Color(0xFF8AA8E0),
            outline = Color(0xFF283E7A)
        )
    )

    val NORDIC = OffgridThemeSpec(
        id = "NORDIC",
        name = "Nordic Frost",
        subtitle = "Glacial fjords, aurora mist & crisp alpine slate",
        emoji = "❄️",
        isPremium = true,
        isDark = false,
        paperColor = Color(0xFFF3F7FC),
        paperVariant = Color(0xFFE2EBF4),
        accentColor = Color(0xFF2B5F83),
        accentSecondary = Color(0xFF4CA8A0),
        textColor = Color(0xFF101B29),
        textSecondary = Color(0xFF3E5573),
        borderColor = Color(0xFFBBD0E2),
        fontFamily = SpaceGroteskFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 20.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = lightColorScheme(
            primary = Color(0xFF2B5F83),
            onPrimary = Color.White,
            secondary = Color(0xFF4CA8A0),
            background = Color(0xFFE8EFF7),
            onBackground = Color(0xFF101B29),
            surface = Color(0xFFF3F7FC),
            onSurface = Color(0xFF101B29),
            surfaceVariant = Color(0xFFE2EBF4),
            onSurfaceVariant = Color(0xFF3E5573),
            outline = Color(0xFFBBD0E2)
        )
    )

    val BRUTALIST_1 = OffgridThemeSpec(
        id = "BRUTALIST_1",
        name = "Brutalist Noir",
        subtitle = "Zero-radius architectural drafting grid & raw ink",
        emoji = "⬛",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF0C0C0C),
        paperVariant = Color(0xFF161616),
        accentColor = Color(0xFFFFFFFF),
        accentSecondary = Color(0xFFA3A3A3),
        textColor = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF9CA3AF),
        borderColor = Color(0xFFFFFFFF),
        fontFamily = JetBrainsMonoFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 0.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            secondary = Color(0xFFA3A3A3),
            background = Color(0xFF080808),
            onBackground = Color.White,
            surface = Color(0xFF121212),
            onSurface = Color.White,
            surfaceVariant = Color(0xFF1A1A1A),
            onSurfaceVariant = Color(0xFF9CA3AF),
            outline = Color.White
        )
    )

    val BRUTALIST_2 = OffgridThemeSpec(
        id = "BRUTALIST_2",
        name = "Brutalist Industrial",
        subtitle = "Tactile raw concrete & constructivist safety orange",
        emoji = "🟥",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF1F1F1D),
        paperVariant = Color(0xFF2A2A27),
        accentColor = Color(0xFFFF4D00),
        accentSecondary = Color(0xFFFF8A33),
        textColor = Color(0xFFF5F0E8),
        textSecondary = Color(0xFFC8C2B4),
        borderColor = Color(0xFFFF4D00),
        fontFamily = JetBrainsMonoFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 0.dp,
        isGlass = false,
        isLiquid = false,
        colorScheme = darkColorScheme(
            primary = Color(0xFFFF4D00),
            onPrimary = Color.White,
            secondary = Color(0xFFFF8A33),
            background = Color(0xFF171715),
            onBackground = Color(0xFFF5F0E8),
            surface = Color(0xFF1F1F1D),
            onSurface = Color(0xFFF5F0E8),
            surfaceVariant = Color(0xFF2A2A27),
            onSurfaceVariant = Color(0xFFC8C2B4),
            outline = Color(0xFFFF4D00)
        )
    )

    val LIQUID_BRUTALIST_NOIR = OffgridThemeSpec(
        id = "LIQUID_BRUTALIST_NOIR",
        name = "Liquid Glass Brutalist Noir",
        subtitle = "Obsidian smoked glass, calm gray raycasts & Space Grotesk",
        emoji = "◼️",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF07080A),
        paperVariant = Color(0xCC111318),
        accentColor = Color(0xFFD6DCE5),
        accentSecondary = Color(0xFF7B8391),
        textColor = Color(0xFFF3F5F8),
        textSecondary = Color(0xFF8C93A0),
        borderColor = Color(0x4ADCE2EC),
        fontFamily = SpaceGroteskFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 18.dp,
        isGlass = true,
        isLiquid = true,
        glassAlpha = 0.22f,
        colorScheme = darkColorScheme(
            primary = Color(0xFFD6DCE5),
            onPrimary = Color(0xFF07080A),
            secondary = Color(0xFF7B8391),
            background = Color(0xFF050608),
            onBackground = Color(0xFFF3F5F8),
            surface = Color(0xFF0E1015),
            onSurface = Color(0xFFF3F5F8),
            surfaceVariant = Color(0xFF171A21),
            onSurfaceVariant = Color(0xFF8C93A0),
            outline = Color(0x4ADCE2EC)
        )
    )

    private val MOSAIC_DAY_TILES = listOf(
        Color(0xFF2563EB), // Cobalt glass
        Color(0xFFD97706), // Amber gold glass
        Color(0xFF059669), // Emerald glass
        Color(0xFFE11D48), // Rose ruby glass
        Color(0xFF7C3AED), // Amethyst glass
        Color(0xFF0891B2), // Cerulean cyan glass
        Color(0xFFEA580C)  // Terracotta coral glass
    )

    private val MOSAIC_NIGHT_TILES = listOf(
        Color(0xFF3B82F6), // Moonlight cobalt
        Color(0xFFF59E0B), // Moonlit amber
        Color(0xFF10B981), // Nocturne jade
        Color(0xFFF43F5E), // Twilight rose
        Color(0xFFA855F7), // Midnight amethyst
        Color(0xFF06B6D4), // Silver teal
        Color(0xFF6366F1)  // Starlight indigo
    )

    val COLOR_GLASS_MOSAIC = OffgridThemeSpec(
        id = "COLOR_GLASS_MOSAIC",
        name = "Color Glass Mosaic",
        subtitle = "Multi-hued liquid glass tiles with 3D parallax reflections over textured plastic",
        emoji = "🪟",
        isPremium = true,
        isDark = false,
        paperColor = Color(0xFFDFE4EC),
        paperVariant = Color(0xCCFFFFFF),
        accentColor = Color(0xFF2563EB),
        accentSecondary = Color(0xFFE11D48),
        textColor = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        borderColor = Color(0x99FFFFFF),
        fontFamily = SpaceGroteskFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 20.dp,
        isGlass = true,
        isLiquid = true,
        isMosaic = true,
        mosaicTileColors = MOSAIC_DAY_TILES,
        glassAlpha = 0.56f,
        colorScheme = lightColorScheme(
            primary = Color(0xFF2563EB),
            onPrimary = Color.White,
            secondary = Color(0xFFE11D48),
            background = Color(0xFFDFE4EC),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xE0F1F5F9),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0x99FFFFFF)
        )
    )

    val COLOR_GLASS_MOSAIC_NIGHT = OffgridThemeSpec(
        id = "COLOR_GLASS_MOSAIC",
        name = "Color Glass Mosaic",
        subtitle = "Multi-hued liquid glass tiles with 3D moonlight reflections on dark plastic",
        emoji = "🌙",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF101522),
        paperVariant = Color(0xAA161D2E),
        accentColor = Color(0xFF60A5FA),
        accentSecondary = Color(0xFFC084FC),
        textColor = Color(0xFFF1F5F9),
        textSecondary = Color(0xFFA3B3CA),
        borderColor = Color(0x529AB8EA),
        fontFamily = SpaceGroteskFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 20.dp,
        isGlass = true,
        isLiquid = true,
        isMosaic = true,
        mosaicTileColors = MOSAIC_NIGHT_TILES,
        glassAlpha = 0.42f,
        colorScheme = darkColorScheme(
            primary = Color(0xFF60A5FA),
            onPrimary = Color(0xFF090E18),
            secondary = Color(0xFFC084FC),
            background = Color(0xFF101522),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF161D2E),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1D273B),
            onSurfaceVariant = Color(0xFFA3B3CA),
            outline = Color(0x529AB8EA)
        )
    )

    val ANCIENT_GREECE = OffgridThemeSpec(
        id = "ANCIENT_GREECE",
        name = "Ancient Greece",
        subtitle = "Sunlit Pentelic marble, Aegean cobalt glass & antique bronze",
        emoji = "🏛️",
        isPremium = true,
        isDark = false,
        paperColor = Color(0xFFFAF6EE),
        paperVariant = Color(0xFFEFE7D6),
        accentColor = Color(0xFF1D4E89),
        accentSecondary = Color(0xFFB8863B),
        textColor = Color(0xFF1F1C18),
        textSecondary = Color(0xFF5C5245),
        borderColor = Color(0xFFD6C7AC),
        fontFamily = EbGaramondFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 18.dp,
        isGlass = true,
        isLiquid = true,
        glassAlpha = 0.60f,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1D4E89),
            onPrimary = Color.White,
            secondary = Color(0xFFB8863B),
            background = Color(0xFFF3ECE0),
            onBackground = Color(0xFF1F1C18),
            surface = Color(0xFFFAF6EE),
            onSurface = Color(0xFF1F1C18),
            surfaceVariant = Color(0xFFEFE7D6),
            onSurfaceVariant = Color(0xFF5C5245),
            outline = Color(0xFFD6C7AC)
        )
    )

    val ANCIENT_CHINA = OffgridThemeSpec(
        id = "ANCIENT_CHINA",
        name = "Ancient China",
        subtitle = "Xuan inkstone mist, celadon jade liquid glass & vermilion seal",
        emoji = "🏯",
        isPremium = true,
        isDark = true,
        paperColor = Color(0xFF0D1412),
        paperVariant = Color(0xFF16211E),
        accentColor = Color(0xFF5AC8A8),
        accentSecondary = Color(0xFFDF5448),
        textColor = Color(0xFFF2ECE0),
        textSecondary = Color(0xFFA7B5AE),
        borderColor = Color(0x525AC8A8),
        fontFamily = SpectralFontFamily,
        monoFontFamily = JetBrainsMonoFontFamily,
        cornerRadius = 20.dp,
        isGlass = true,
        isLiquid = true,
        glassAlpha = 0.34f,
        colorScheme = darkColorScheme(
            primary = Color(0xFF5AC8A8),
            onPrimary = Color(0xFF08100E),
            secondary = Color(0xFFDF5448),
            background = Color(0xFF090F0D),
            onBackground = Color(0xFFF2ECE0),
            surface = Color(0xFF0D1412),
            onSurface = Color(0xFFF2ECE0),
            surfaceVariant = Color(0xFF16211E),
            onSurfaceVariant = Color(0xFFA7B5AE),
            outline = Color(0x525AC8A8)
        )
    )

    val allThemes = listOf(
        LIQUID_GLASS, LIQUID_FROST, WARM, DARK, SEPIA, FOREST, OCEAN, HACKER, BLUEPRINT,
        COLOR_GLASS_MOSAIC, ANCIENT_GREECE, ANCIENT_CHINA, LIQUID_BRUTALIST_NOIR, SAKURA, AUTUMN, MATCHA, ASTRO, NORDIC, BRUTALIST_1, BRUTALIST_2
    )

    val freeThemes = allThemes.filter { !it.isPremium }
    val premiumThemes = allThemes.filter { it.isPremium }

    fun getThemeById(id: String, isNightForMosaic: Boolean = false): OffgridThemeSpec {
        if (id.equals("COLOR_GLASS_MOSAIC", ignoreCase = true)) {
            return if (isNightForMosaic) COLOR_GLASS_MOSAIC_NIGHT else COLOR_GLASS_MOSAIC
        }
        return allThemes.find { it.id.equals(id, ignoreCase = true) } ?: LIQUID_GLASS
    }
}
