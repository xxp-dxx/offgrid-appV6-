package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

import com.example.data.SolarLightState
import com.example.data.SolarLocationEngine

val LocalOffgridTheme = staticCompositionLocalOf { OffgridThemes.LIQUID_GLASS }
val LocalSolarLightState = staticCompositionLocalOf {
    SolarLocationEngine.computeSolarState("", hourOverride = 13.0f)
}
val LocalMosaicLightAngleDeg = staticCompositionLocalOf { 315f }

@Composable
fun OffgridTheme(
    themeSpec: OffgridThemeSpec = OffgridThemes.LIQUID_GLASS,
    solarLightState: SolarLightState = SolarLocationEngine.computeSolarState(""),
    mosaicLightAngleDeg: Float = 315f,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalOffgridTheme provides themeSpec,
        LocalSolarLightState provides solarLightState,
        LocalMosaicLightAngleDeg provides mosaicLightAngleDeg
    ) {
        MaterialTheme(
            colorScheme = themeSpec.colorScheme,
            typography = typographyForTheme(themeSpec),
            content = content
        )
    }
}

// Backward compatibility for existing tests
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    OffgridTheme(
        themeSpec = if (darkTheme) OffgridThemes.DARK else OffgridThemes.WARM,
        content = content
    )
}
