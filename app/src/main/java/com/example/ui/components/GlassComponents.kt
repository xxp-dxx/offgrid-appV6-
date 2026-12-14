package com.example.ui.components

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.SolarLightState
import com.example.data.SolarLocationEngine
import com.example.ui.theme.LocalMosaicLightAngleDeg
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.LocalSolarLightState
import com.example.ui.theme.OffgridThemeSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private object MosaicSlotSequencer {
    private val counter = AtomicInteger(0)
    fun next(): Int = counter.getAndIncrement()
}

internal fun mosaicTileTintForSlot(theme: OffgridThemeSpec, slot: Int?): Color? {
    if (!theme.isMosaic || theme.mosaicTileColors.isEmpty()) return null
    val idx = (((slot ?: 0) % theme.mosaicTileColors.size) + theme.mosaicTileColors.size) % theme.mosaicTileColors.size
    return theme.mosaicTileColors[idx]
}

private fun themeModeCode(theme: OffgridThemeSpec): Float {
    return when (theme.id) {
        "ASTRO" -> 1f
        "SAKURA" -> 2f
        "AUTUMN" -> 3f
        "MATCHA" -> 4f
        "NORDIC" -> 5f
        "BRUTALIST_1" -> 6f
        "BRUTALIST_2" -> 7f
        "ANCIENT_GREECE" -> 8f
        "ANCIENT_CHINA" -> 9f
        else -> 0f
    }
}

/**
 * Snapshot-backed draw-phase state holders so animated clocks, scroll positions,
 * and 3D mosaic caster bounds invalidate ONLY the Draw/GraphicsLayer phases
 * without triggering Compose recomposition.
 */
class LiquidHostState {
    var origin: Offset by mutableStateOf(Offset.Zero)
    var viewport: Offset by mutableStateOf(Offset(1080f, 2400f))

    fun updateLayout(newOrigin: Offset, newViewport: Offset) {
        if (abs(newOrigin.x - origin.x) > 0.25f || abs(newOrigin.y - origin.y) > 0.25f) {
            origin = newOrigin
        }
        if (abs(newViewport.x - viewport.x) > 0.5f || abs(newViewport.y - viewport.y) > 0.5f) {
            viewport = newViewport
        }
    }
}

class LiquidBoundsHolder {
    var boundsInRoot: Rect by mutableStateOf(Rect.Zero)

    fun update(newBounds: Rect) {
        val old = boundsInRoot
        if (abs(newBounds.left - old.left) > 0.25f ||
            abs(newBounds.top - old.top) > 0.25f ||
            abs(newBounds.width - old.width) > 0.25f ||
            abs(newBounds.height - old.height) > 0.25f
        ) {
            boundsInRoot = newBounds
        }
    }
}

data class MosaicCasterEntry(
    val boundsInRoot: Rect,
    val color: Color,
    val elevation: Float = 1.0f
)

class MosaicCasterRegistry {
    private val entries = LinkedHashMap<Any, MosaicCasterEntry>()
    var version: Int by mutableIntStateOf(0)
        private set

    fun update(key: Any, boundsInRoot: Rect, color: Color, elevation: Float) {
        val prev = entries[key]
        if (prev == null ||
            prev.color != color ||
            abs(prev.elevation - elevation) > 0.01f ||
            abs(prev.boundsInRoot.left - boundsInRoot.left) > 0.5f ||
            abs(prev.boundsInRoot.top - boundsInRoot.top) > 0.5f ||
            abs(prev.boundsInRoot.width - boundsInRoot.width) > 0.5f ||
            abs(prev.boundsInRoot.height - boundsInRoot.height) > 0.5f
        ) {
            entries[key] = MosaicCasterEntry(boundsInRoot, color, elevation)
            version++
        }
    }

    fun remove(key: Any) {
        if (entries.remove(key) != null) {
            version++
        }
    }

    fun topVisibleCasters(
        hostOrigin: Offset,
        viewportWidth: Float,
        viewportHeight: Float,
        maxCount: Int = 6
    ): List<MosaicCasterEntry> {
        if (entries.isEmpty()) return emptyList()
        return entries.values
            .filter { e ->
                val b = e.boundsInRoot
                val w = b.width
                val h = b.height
                if (w < 36f || h < 24f) return@filter false
                val cx = b.left - hostOrigin.x + w * 0.5f
                val cy = b.top - hostOrigin.y + h * 0.5f
                cx + w * 0.5f > -60f &&
                    cx - w * 0.5f < viewportWidth + 60f &&
                    cy + h * 0.5f > -60f &&
                    cy - h * 0.5f < viewportHeight + 60f
            }
            .sortedByDescending { e ->
                e.elevation * 1_000_000f + e.boundsInRoot.width * e.boundsInRoot.height
            }
            .take(maxCount)
    }
}

class MosaicParallaxHolder {
    var tiltX: Float = 0f
    var tiltY: Float = 0f
}

val LocalLiquidTimeState = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }
val LocalBackdropGlassLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalForegroundGlassLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalLiquidHostState = compositionLocalOf { LiquidHostState() }
val LocalMosaicCasterRegistry = compositionLocalOf { MosaicCasterRegistry() }
val LocalMosaicParallaxHolder = compositionLocalOf { MosaicParallaxHolder() }

fun offgridDialogContainerColor(theme: OffgridThemeSpec): Color {
    return when {
        theme.id == "LIQUID_BRUTALIST_NOIR" -> Color(0xF60F1116)
        theme.isDark && theme.isGlass -> Color(0xF50E1526)
        theme.isDark -> theme.paperColor.copy(alpha = 0.98f)
        theme.isGlass -> Color(0xF8F7FAFE)
        else -> theme.paperColor.copy(alpha = 0.98f)
    }
}

fun offgridDialogBorder(theme: OffgridThemeSpec): BorderStroke {
    return if (theme.isGlass) {
        BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    if (theme.isDark) Color.White.copy(alpha = 0.38f) else Color.White,
                    theme.accentColor.copy(alpha = 0.36f),
                    theme.accentSecondary.copy(alpha = 0.24f)
                )
            )
        )
    } else {
        BorderStroke(1.dp, theme.borderColor)
    }
}

@Composable
fun offgridOutlinedTextFieldColors(theme: OffgridThemeSpec): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = theme.accentColor,
        unfocusedBorderColor = if (theme.isDark) Color.White.copy(alpha = 0.22f) else theme.borderColor.copy(alpha = 0.72f),
        focusedContainerColor = if (theme.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.92f),
        unfocusedContainerColor = if (theme.isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.76f),
        focusedTextColor = theme.textColor,
        unfocusedTextColor = theme.textColor,
        focusedLabelColor = theme.accentColor,
        unfocusedLabelColor = theme.textSecondary,
        focusedPlaceholderColor = theme.textSecondary.copy(alpha = 0.65f),
        unfocusedPlaceholderColor = theme.textSecondary.copy(alpha = 0.65f),
        cursorColor = theme.accentColor
    )
}

/**
 * Continuous-curvature Apple-style Squircle Shape.
 * Replaces sharp circular corners with smooth superellipse-like G2 transitions.
 */
class SquircleShape(
    private val cornerRadius: Dp,
    private val exponent: Float = 3.4f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect(0f, 0f, w, h))

        val rPx = with(density) { cornerRadius.toPx() }
        val rx = min(rPx * 1.18f, w * 0.5f)
        val ry = min(rPx * 1.18f, h * 0.5f)
        val r = min(rx, ry)

        val path = Path()
        val steps = 10
        val invExp = 2f / exponent

        fun cornerPoint(cx: Float, cy: Float, sx: Float, sy: Float, theta: Float): Offset {
            val ct = cos(theta)
            val st = sin(theta)
            val dx = r * sign(ct) * abs(ct).pow(invExp)
            val dy = r * sign(st) * abs(st).pow(invExp)
            return Offset(cx + sx * abs(dx), cy + sy * abs(dy))
        }

        path.moveTo(r, 0f)
        path.lineTo(w - r, 0f)

        for (i in 0..steps) {
            val t = (PI / 2.0 * i / steps).toFloat()
            val pt = cornerPoint(w - r, r, 1f, -1f, (PI / 2.0 - t).toFloat())
            path.lineTo(pt.x, pt.y)
        }

        path.lineTo(w, h - r)

        for (i in 0..steps) {
            val t = (PI / 2.0 * i / steps).toFloat()
            val pt = cornerPoint(w - r, h - r, 1f, 1f, t)
            path.lineTo(pt.x, pt.y)
        }

        path.lineTo(r, h)

        for (i in 0..steps) {
            val t = (PI / 2.0 * i / steps).toFloat()
            val pt = cornerPoint(r, h - r, -1f, 1f, (PI / 2.0 - t).toFloat())
            path.lineTo(pt.x, pt.y)
        }

        path.lineTo(0f, r)

        for (i in 0..steps) {
            val t = (PI / 2.0 * i / steps).toFloat()
            val pt = cornerPoint(r, r, -1f, -1f, t)
            path.lineTo(pt.x, pt.y)
        }

        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleShape) return false
        return cornerRadius == other.cornerRadius && exponent == other.exponent
    }

    override fun hashCode(): Int = 31 * cornerRadius.hashCode() + exponent.hashCode()
}

/**
 * Shared physics state driving viscoelastic shape-changing jelly fluid deformation.
 * Tracks normalized pointer location inside the surface plus velocity-driven slosh recoil
 * so LiquidJellyShape contours, borders, and glass refraction morph seamlessly together.
 */
@Stable
class JellyMorphState {
    val pointerNormX = Animatable(0f)
    val pointerNormY = Animatable(0f)
    val sloshX = Animatable(0f)
    val sloshY = Animatable(0f)
    val pressWeight = Animatable(0f)
    val gleamAlpha = Animatable(0f)
    val fluidScale = Animatable(1f)
}

@Composable
fun rememberJellyMorphState(): JellyMorphState = remember { JellyMorphState() }

/**
 * Dynamic Bezier superellipse / jelly-fluid Shape.
 * At rest it renders a clean Apple-style Squircle. When hovered, pressed, or dragged across,
 * corners facing the finger swell into soft meniscus lobes, trailing flanks neck smoothly inward,
 * and edges slosh with underdamped surface tension strictly inside component bounds [0..w, 0..h].
 */
class LiquidJellyShape(
    private val cornerRadius: Dp,
    private val jellyState: JellyMorphState,
    private val isRigid: Boolean = false,
    private val morphIntensity: Float = 1f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect(0f, 0f, w, h))

        val rPx = with(density) { cornerRadius.toPx() }
        if (isRigid || rPx <= 0.5f) {
            return Outline.Rectangle(Rect(0f, 0f, w, h))
        }

        val weight = jellyState.pressWeight.value.coerceIn(0f, 1.25f)
        val px = jellyState.pointerNormX.value.coerceIn(-1.25f, 1.25f)
        val py = jellyState.pointerNormY.value.coerceIn(-1.25f, 1.25f)
        val sx = jellyState.sloshX.value.coerceIn(-1.35f, 1.35f)
        val sy = jellyState.sloshY.value.coerceIn(-1.35f, 1.35f)
        val motionAmp = max(weight, min(1.25f, (abs(sx) + abs(sy)) * 0.9f))

        if (motionAmp <= 0.002f) {
            return SquircleShape(cornerRadius).createOutline(size, layoutDirection, density)
        }

        val minDim = min(w, h)
        val baseR = min(rPx * 1.12f, minDim * 0.46f)

        val fx = (px * 0.68f + sx * 0.92f).coerceIn(-1.35f, 1.35f)
        val fy = (py * 0.68f + sy * 0.92f).coerceIn(-1.35f, 1.35f)

        val maxDeflect = min(minDim * 0.082f, 15f * density.density) * motionAmp * morphIntensity

        // Far edges recede slightly inward as fluid gathers toward the finger
        val topPull = ((fy.coerceAtLeast(0f) * 0.85f + abs(fx) * 0.30f) * maxDeflect).coerceIn(0f, h * 0.16f)
        val botPull = (((-fy).coerceAtLeast(0f) * 0.85f + abs(fx) * 0.30f) * maxDeflect).coerceIn(0f, h * 0.16f)
        val leftPull = ((fx.coerceAtLeast(0f) * 0.85f + abs(fy) * 0.30f) * maxDeflect).coerceIn(0f, w * 0.16f)
        val rightPull = (((-fx).coerceAtLeast(0f) * 0.85f + abs(fy) * 0.30f) * maxDeflect).coerceIn(0f, w * 0.16f)

        val topShear = sx * min(w * 0.09f, 16f * density.density) * morphIntensity
        val botShear = -sx * min(w * 0.07f, 12f * density.density) * morphIntensity
        val leftShear = sy * min(h * 0.09f, 14f * density.density) * morphIntensity
        val rightShear = -sy * min(h * 0.07f, 10f * density.density) * morphIntensity

        fun cornerInsetX(cxSign: Float): Float =
            ((-cxSign * fx).coerceAtLeast(0f) * 0.34f * maxDeflect).coerceIn(0f, w * 0.10f)

        fun cornerInsetY(cySign: Float): Float =
            ((-cySign * fy).coerceAtLeast(0f) * 0.34f * maxDeflect).coerceIn(0f, h * 0.10f)

        val xTL = cornerInsetX(-1f)
        val yTL = cornerInsetY(-1f)
        val xTR = w - cornerInsetX(1f)
        val yTR = cornerInsetY(-1f)
        val xBR = w - cornerInsetX(1f)
        val yBR = h - cornerInsetY(1f)
        val xBL = cornerInsetX(-1f)
        val yBL = h - cornerInsetY(1f)

        fun cornerRadiusFor(cxSign: Float, cySign: Float): Float {
            val align = ((cxSign * fx + cySign * fy) * 0.5f).coerceIn(-1.25f, 1.25f)
            val swell = 1f + align * 0.56f * motionAmp * morphIntensity
            return (baseR * swell).coerceIn(minDim * 0.08f, minDim * 0.49f)
        }

        var rTL = cornerRadiusFor(-1f, -1f)
        var rTR = cornerRadiusFor(1f, -1f)
        var rBR = cornerRadiusFor(1f, 1f)
        var rBL = cornerRadiusFor(-1f, 1f)

        // Normalize adjacent corner pairs so segments never invert on small pills/icon buttons
        val topSpan = (xTR - xTL).coerceAtLeast(2f)
        val botSpan = (xBR - xBL).coerceAtLeast(2f)
        val rightSpan = (yBR - yTR).coerceAtLeast(2f)
        val leftSpan = (yBL - yTL).coerceAtLeast(2f)

        val kTop = min(1f, (topSpan * 0.92f) / max(1f, rTL + rTR))
        val kBot = min(1f, (botSpan * 0.92f) / max(1f, rBL + rBR))
        val kRight = min(1f, (rightSpan * 0.92f) / max(1f, rTR + rBR))
        val kLeft = min(1f, (leftSpan * 0.92f) / max(1f, rTL + rBL))

        rTL *= min(kTop, kLeft)
        rTR *= min(kTop, kRight)
        rBR *= min(kBot, kRight)
        rBL *= min(kBot, kLeft)

        val topMidX = (w * 0.5f + topShear).coerceIn(xTL + rTL + 0.5f, xTR - rTR - 0.5f)
        val topMidY = topPull.coerceIn(0f, h * 0.25f)

        val botMidX = (w * 0.5f + botShear).coerceIn(xBL + rBL + 0.5f, xBR - rBR - 0.5f)
        val botMidY = (h - botPull).coerceIn(h * 0.75f, h)

        val rightMidX = (w - rightPull).coerceIn(w * 0.75f, w)
        val rightMidY = (h * 0.5f + rightShear).coerceIn(yTR + rTR + 0.5f, yBR - rBR - 0.5f)

        val leftMidX = leftPull.coerceIn(0f, w * 0.25f)
        val leftMidY = (h * 0.5f + leftShear).coerceIn(yTL + rTL + 0.5f, yBL - rBL - 0.5f)

        val kappa = 0.62f
        val oneMinusK = 1f - kappa
        val edgeK = 0.45f

        val path = Path()

        // Start after TL corner on top edge
        val pTopStart = Offset(xTL + rTL, yTL)
        val pTopEnd = Offset(xTR - rTR, yTR)
        val pRightStart = Offset(xTR, yTR + rTR)
        val pRightEnd = Offset(xBR, yBR - rBR)
        val pBotStart = Offset(xBR - rBR, yBR)
        val pBotEnd = Offset(xBL + rBL, yBL)
        val pLeftStart = Offset(xBL, yBL - rBL)
        val pLeftEnd = Offset(xTL, yTL + rTL)

        path.moveTo(pTopStart.x, pTopStart.y)

        // Top edge (two smooth halves through topMid)
        path.cubicTo(
            pTopStart.x + (topMidX - pTopStart.x) * edgeK, pTopStart.y,
            topMidX - (topMidX - pTopStart.x) * edgeK, topMidY,
            topMidX, topMidY
        )
        path.cubicTo(
            topMidX + (pTopEnd.x - topMidX) * edgeK, topMidY,
            pTopEnd.x - (pTopEnd.x - topMidX) * edgeK, pTopEnd.y,
            pTopEnd.x, pTopEnd.y
        )

        // Top-Right corner
        path.cubicTo(
            xTR - rTR * oneMinusK, yTR,
            xTR, yTR + rTR * oneMinusK,
            pRightStart.x, pRightStart.y
        )

        // Right edge
        path.cubicTo(
            pRightStart.x, pRightStart.y + (rightMidY - pRightStart.y) * edgeK,
            rightMidX, rightMidY - (rightMidY - pRightStart.y) * edgeK,
            rightMidX, rightMidY
        )
        path.cubicTo(
            rightMidX, rightMidY + (pRightEnd.y - rightMidY) * edgeK,
            pRightEnd.x, pRightEnd.y - (pRightEnd.y - rightMidY) * edgeK,
            pRightEnd.x, pRightEnd.y
        )

        // Bottom-Right corner
        path.cubicTo(
            xBR, yBR - rBR * oneMinusK,
            xBR - rBR * oneMinusK, yBR,
            pBotStart.x, pBotStart.y
        )

        // Bottom edge
        path.cubicTo(
            pBotStart.x + (botMidX - pBotStart.x) * edgeK, pBotStart.y,
            botMidX - (botMidX - pBotStart.x) * edgeK, botMidY,
            botMidX, botMidY
        )
        path.cubicTo(
            botMidX + (pBotEnd.x - botMidX) * edgeK, botMidY,
            pBotEnd.x - (pBotEnd.x - botMidX) * edgeK, pBotEnd.y,
            pBotEnd.x, pBotEnd.y
        )

        // Bottom-Left corner
        path.cubicTo(
            xBL + rBL * oneMinusK, yBL,
            xBL, yBL - rBL * oneMinusK,
            pLeftStart.x, pLeftStart.y
        )

        // Left edge
        path.cubicTo(
            pLeftStart.x, pLeftStart.y + (leftMidY - pLeftStart.y) * edgeK,
            leftMidX, leftMidY - (leftMidY - pLeftStart.y) * edgeK,
            leftMidX, leftMidY
        )
        path.cubicTo(
            leftMidX, leftMidY + (pLeftEnd.y - leftMidY) * edgeK,
            pLeftEnd.x, pLeftEnd.y - (pLeftEnd.y - leftMidY) * edgeK,
            pLeftEnd.x, pLeftEnd.y
        )

        // Top-Left corner back to start
        path.cubicTo(
            xTL, yTL + rTL * oneMinusK,
            xTL + rTL * oneMinusK, yTL,
            pTopStart.x, pTopStart.y
        )

        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidJellyShape) return false
        return cornerRadius == other.cornerRadius &&
            jellyState === other.jellyState &&
            isRigid == other.isRigid &&
            morphIntensity == other.morphIntensity
    }

    override fun hashCode(): Int {
        var result = cornerRadius.hashCode()
        result = 31 * result + System.identityHashCode(jellyState)
        result = 31 * result + isRigid.hashCode()
        result = 31 * result + morphIntensity.hashCode()
        return result
    }
}

/**
 * Calm volumetric dark-gray raycast backdrop shader (AGSL):
 * - Renders subtle, soothing diagonal/radial dark-gray raycast shafts across ANY theme
 * - Purely ambient motion without touch-triggered distraction
 * - Deepens into architectural monochrome obsidian rays in Liquid Glass Brutalist Noir
 */
private const val FLUID_RAYCAST_AGSL = """
uniform float2 resolution;
uniform float time;
uniform float4 baseColor;
uniform float4 accentA;
uniform float4 accentB;
uniform float isDark;
uniform float isGlass;
uniform float isBrutalistNoir;
uniform float themeMode;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float starLayer(float2 uv, float scale, float seedShift, float t) {
    float2 gv = fract(uv * scale) - 0.5;
    float2 id = floor(uv * scale) + seedShift;
    float n = hash21(id);
    if (n < 0.84) return 0.0;
    float2 offset = float2(hash21(id + 11.3), hash21(id + 27.9)) - 0.5;
    float d = length(gv - offset * 0.65);
    float twinkle = 0.55 + 0.45 * sin(t * (2.4 + n * 4.0) + n * 40.0);
    float core = smoothstep(0.11, 0.01, d);
    return core * twinkle * (0.45 + 0.55 * fract(n * 19.3));
}

half4 main(float2 fragCoord) {
    float2 res = max(resolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 aspUv = float2(uv.x * aspect, uv.y);
    float t = time * 0.32;

    // Ambient Volumetric Raycast Source
    float2 rayOrigin = float2(0.24 + 0.09 * sin(t * 0.55), -0.14);
    float2 rayDelta = (uv - rayOrigin) * float2(aspect, 1.0);
    float rayLen = length(rayDelta);
    float ang = atan(rayDelta.y, rayDelta.x);

    float mistNoise = valueNoise(float2(ang * 3.2 + t * 0.16, rayLen * 1.4 - t * 0.12));
    float beam1 = pow(clamp(sin(ang * 6.0 + t * 0.24 + mistNoise * 0.85) * 0.5 + 0.5, 0.0, 1.0), 2.8);
    float beam2 = pow(clamp(sin(ang * 10.5 - t * 0.18 + 1.3) * 0.5 + 0.5, 0.0, 1.0), 3.4);
    float beam3 = pow(clamp(cos(ang * 15.0 + t * 0.12 + mistNoise * 1.2) * 0.5 + 0.5, 0.0, 1.0), 4.2);

    float attenuation = exp(-rayLen * 0.88) * smoothstep(0.02, 0.30, rayLen);
    float raycastField = (beam1 * 0.54 + beam2 * 0.34 + beam3 * 0.22) * attenuation;

    float2 rayOrigin2 = float2(0.86 + 0.06 * cos(t * 0.4), 1.12);
    float2 rayDelta2 = (uv - rayOrigin2) * float2(aspect, 1.0);
    float ang2 = atan(rayDelta2.y, rayDelta2.x);
    float rayLen2 = length(rayDelta2);
    float subRay = pow(clamp(sin(ang2 * 7.0 - t * 0.2) * 0.5 + 0.5, 0.0, 1.0), 3.2) * exp(-rayLen2 * 1.05);

    float3 col = baseColor.rgb;
    float3 darkGrayRay = isDark > 0.5 ? float3(0.30, 0.33, 0.38) : float3(0.42, 0.45, 0.50);
    float3 deepSlateRay = isDark > 0.5 ? float3(0.18, 0.20, 0.24) : float3(0.55, 0.58, 0.63);

    if (themeMode > 0.5 && themeMode < 1.5) {
        // 1 = Midnight Astro: Cosmic Nebula + Twinkling Starfield + Constellation Sheen (NO GLASS)
        float neb1 = valueNoise(aspUv * 2.3 + float2(t * 0.06, -t * 0.04));
        float neb2 = valueNoise(aspUv * 4.8 - float2(t * 0.09, t * 0.05));
        float milkyBand = exp(-pow((uv.y - (0.36 + 0.22 * uv.x)) * 3.1, 2.0));
        col = mix(col, float3(0.08, 0.12, 0.26), milkyBand * 0.65 * neb1);
        col = mix(col, accentB.rgb * 0.42, milkyBand * neb2 * 0.36);
        float stars = starLayer(aspUv, 14.0, 3.0, time) + starLayer(aspUv + 0.37, 26.0, 17.0, time) * 0.72;
        col += mix(float3(0.85, 0.91, 1.0), accentA.rgb, 0.35) * stars * 0.95;
        float meteorCycle = fract(t * 0.14);
        float2 meteorPos = float2(0.15 + meteorCycle * 1.1, 0.18 + meteorCycle * 0.32);
        float2 mDelta = uv - meteorPos;
        float meteor = exp(-abs(mDelta.y - mDelta.x * 0.29) * 180.0) * smoothstep(0.14, 0.0, length(mDelta)) * smoothstep(0.0, 0.2, meteorCycle) * smoothstep(0.75, 0.25, meteorCycle);
        col += float3(0.82, 0.90, 1.0) * meteor * 0.55;
    } else if (themeMode > 1.5 && themeMode < 2.5) {
        // 2 = Kyoto Sakura: Soft Silk Blush Wash + Drifting Blossom Petals
        float silk = valueNoise(uv * 3.0 + float2(t * 0.15, -t * 0.08));
        col = mix(col, float3(0.99, 0.87, 0.92), clamp(silk * 0.45 + raycastField * 0.12, 0.0, 0.6));
        float2 drift = aspUv + float2(-t * 0.18, -t * 0.28);
        float petalCell = starLayer(drift, 8.5, 5.0, time * 0.5);
        float petalSoft = starLayer(aspUv + float2(-t * 0.11, -t * 0.19), 5.0, 19.0, time * 0.4);
        col = mix(col, float3(0.96, 0.54, 0.71), clamp((petalCell * 0.45 + petalSoft * 0.38), 0.0, 0.55));
    } else if (themeMode > 2.5 && themeMode < 3.5) {
        // 3 = Autumn Ember: Warm Hearth Fire Glow + Rising Glowing Embers
        float hearth = exp(-pow((1.05 - uv.y) * 1.85, 2.0));
        float flicker = 0.82 + 0.18 * sin(time * 2.7 + valueNoise(aspUv * 5.0) * 4.0);
        col = mix(col, float3(0.38, 0.14, 0.03), hearth * 0.62 * flicker);
        float2 emberUv = aspUv + float2(sin(uv.y * 5.0 + t) * 0.04, t * 0.34);
        float embers = starLayer(emberUv, 10.0, 9.0, time * 1.1) + starLayer(emberUv * 1.4, 15.0, 22.0, time * 0.9) * 0.6;
        col += float3(1.0, 0.55, 0.16) * embers * (0.45 + 0.55 * (1.0 - uv.y));
    } else if (themeMode > 3.5 && themeMode < 4.5) {
        // 4 = Matcha Ceremony: Organic Washi Paper Fibers + Serene Chawan Tea Ripples
        float fiberX = valueNoise(float2(fragCoord.x * 0.045, fragCoord.y * 0.22));
        float fiberY = valueNoise(float2(fragCoord.x * 0.20, fragCoord.y * 0.05));
        float washi = (fiberX * 0.5 + fiberY * 0.5) - 0.5;
        col += float3(-0.025, 0.015, -0.020) * washi * 1.8;
        float2 bowlCenter = float2(0.5 * aspect, 0.38);
        float bowlDist = length(aspUv - bowlCenter);
        float chawanWave = sin(bowlDist * 26.0 - t * 2.2) * exp(-bowlDist * 2.6);
        col = mix(col, float3(0.76, 0.88, 0.74), clamp(abs(chawanWave) * 0.32 + raycastField * 0.08, 0.0, 0.38));
    } else if (themeMode > 4.5 && themeMode < 5.5) {
        // 5 = Nordic Frost: Crisp Alpine Ice + Shimmering Boreal Aurora Veil
        float wave = sin(uv.x * 4.5 + t * 0.45 + valueNoise(aspUv * 3.0) * 1.6);
        float auroraBand = exp(-pow((uv.y - (0.18 + 0.07 * wave)) * 6.5, 2.0));
        col = mix(col, float3(0.68, 0.90, 0.88), auroraBand * 0.36);
        col = mix(col, float3(0.72, 0.83, 0.96), clamp(raycastField * 0.18, 0.0, 0.28));
        float frostSparkle = starLayer(aspUv, 18.0, 31.0, time * 0.7) * 0.35;
        col += float3(0.85, 0.95, 1.0) * frostSparkle;
    } else if (themeMode > 5.5 && themeMode < 6.5) {
        // 6 = Brutalist Noir: Architectural Drafting Grid + Coordinate Crosshairs
        float2 gridPx = mod(fragCoord, 56.0);
        float line = (gridPx.x < 1.0 || gridPx.y < 1.0) ? 1.0 : 0.0;
        float2 majorPx = mod(fragCoord, 224.0);
        float cross = ((majorPx.x < 1.5 && abs(majorPx.y - 112.0) < 8.0) || (majorPx.y < 1.5 && abs(majorPx.x - 112.0) < 8.0)) ? 1.0 : 0.0;
        col = mix(col, float3(0.16, 0.16, 0.18), line * 0.45);
        col = mix(col, float3(0.38, 0.38, 0.42), cross * 0.65);
        col = mix(col, darkGrayRay, clamp(raycastField * 0.26, 0.0, 0.26));
    } else if (themeMode > 6.5 && themeMode < 7.5) {
        // 7 = Brutalist Industrial: Raw Concrete Grain + Constructivist Orange Spotlight
        float concreteFine = hash21(floor(fragCoord * 0.5)) * 0.055 - 0.027;
        float concreteMacro = valueNoise(fragCoord * 0.025) * 0.065 - 0.032;
        col += float3(concreteFine + concreteMacro);
        float stripe = smoothstep(0.08, 0.0, abs((uv.x * 0.7 + uv.y * 0.3) - 0.82));
        col = mix(col, accentA.rgb * 0.35, stripe * 0.32);
        col = mix(col, darkGrayRay, clamp(raycastField * 0.25, 0.0, 0.25));
    } else if (themeMode > 7.5 && themeMode < 8.5) {
        // 8 = Ancient Greece: Pentelic Marble Veining, Sunlit Doric Shafts & Aegean Cobalt Caustics
        float v1 = valueNoise(aspUv * 3.8 + float2(t * 0.03, -t * 0.02));
        float v2 = valueNoise(aspUv * 9.5 + float2(v1 * 1.4, -v1 * 1.1));
        float vein = exp(-abs(sin(aspUv.x * 2.6 + aspUv.y * 1.9 + v2 * 2.8)) * 9.5);
        col = mix(col, float3(0.89, 0.85, 0.77), vein * 0.32);
        // Subtle fluted colonnade sunlight shafts descending across limestone
        float flute = pow(clamp(sin(uv.x * 22.0 + t * 0.14) * 0.5 + 0.5, 0.0, 1.0), 4.0);
        float templeSun = flute * exp(-uv.y * 1.4) * 0.16;
        col = mix(col, float3(0.99, 0.94, 0.83), clamp(templeSun + raycastField * 0.14, 0.0, 0.26));
        // Aegean cobalt liquid glass shimmer in upper sanctuary
        float2 aegeanCenter = float2(0.80 + 0.08 * sin(t * 0.45), 0.16 + 0.06 * cos(t * 0.35));
        float aegeanGlow = exp(-dot((uv - aegeanCenter) * float2(aspect, 1.0), (uv - aegeanCenter) * float2(aspect, 1.0)) * 4.5);
        col = mix(col, accentA.rgb, clamp(aegeanGlow * 0.16, 0.0, 0.20));
    } else if (themeMode > 8.5 && themeMode < 9.5) {
        // 9 = Ancient China: Xuan Inkstone Mist, Shan-Shui Mountain Silhouettes & Floating Lantern Embers
        float moonAura = exp(-dot((uv - float2(0.76, 0.16)) * float2(aspect, 1.0), (uv - float2(0.76, 0.16)) * float2(aspect, 1.0)) * 5.2);
        col = mix(col, accentA.rgb * 0.34, moonAura * 0.48);
        // Layered ink-wash Shan-Shui peaks
        float mFar = 0.44 + 0.08 * sin(uv.x * 4.2 + 0.4) + 0.05 * valueNoise(float2(uv.x * 6.0, 1.2));
        float mMid = 0.58 + 0.07 * sin(uv.x * 5.5 + 2.1) + 0.04 * valueNoise(float2(uv.x * 8.5, 4.7));
        float mNear = 0.72 + 0.06 * sin(uv.x * 3.8 + 4.3) + 0.04 * valueNoise(float2(uv.x * 11.0, 8.3));
        if (uv.y > mFar) col = mix(col, float3(0.09, 0.15, 0.13), 0.55);
        if (uv.y > mMid) col = mix(col, float3(0.06, 0.11, 0.10), 0.68);
        if (uv.y > mNear) col = mix(col, float3(0.04, 0.07, 0.06), 0.80);
        // Atmospheric silk mist ribbon & drifting lantern embers
        float mistBand = exp(-pow((uv.y - (0.54 + 0.04 * sin(uv.x * 3.0 + t * 0.3))) * 8.0, 2.0));
        col = mix(col, accentA.rgb * 0.25, mistBand * 0.32);
        float2 lanternUv = aspUv + float2(sin(uv.y * 4.0 + t * 0.5) * 0.03, t * 0.22);
        float lanterns = starLayer(lanternUv, 7.5, 13.0, time * 0.65);
        col += mix(accentB.rgb, float3(1.0, 0.78, 0.42), 0.5) * lanterns * 0.62;
    } else if (isBrutalistNoir > 0.5) {
        // Liquid Glass Brutalist Noir: Calm monochrome architectural dark-gray volumetric rays
        float haze = valueNoise(uv * 2.4 + float2(t * 0.18, -t * 0.14)) * 0.14;
        col = mix(col, float3(0.11, 0.12, 0.14), clamp(haze + subRay * 0.35, 0.0, 0.65));
        col = mix(col, float3(0.28, 0.30, 0.34), clamp(raycastField * 0.72, 0.0, 0.68));
    } else if (isGlass > 0.5) {
        // Liquid glass caustics harmonized with calm dark-gray raycasts
        float2 c1 = float2(0.18 + 0.12 * sin(t * 0.7), 0.16 + 0.09 * cos(t * 0.5));
        float2 c2 = float2(0.84 + 0.10 * cos(t * 0.55), 0.50 + 0.12 * sin(t * 0.45));
        float2 d1 = (uv - c1) * float2(aspect, 1.0);
        float2 d2 = (uv - c2) * float2(aspect, 1.0);
        float glow1 = exp(-dot(d1, d1) * 4.8);
        float glow2 = exp(-dot(d2, d2) * 5.2);

        float amp = isDark > 0.5 ? 0.42 : 0.32;
        col = mix(col, accentA.rgb, clamp(glow1 * amp, 0.0, 0.58));
        col = mix(col, accentB.rgb, clamp(glow2 * amp * 0.9, 0.0, 0.52));
        col = mix(col, darkGrayRay, clamp(raycastField * (isDark > 0.5 ? 0.38 : 0.18) + subRay * 0.14, 0.0, 0.46));
    } else {
        // Free non-glass themes: universal calm, low-contrast dark-gray raycast shafts
        float subtleStrength = isDark > 0.5 ? 0.24 : 0.10;
        col = mix(col, deepSlateRay, clamp(subRay * subtleStrength * 0.75, 0.0, 0.22));
        col = mix(col, darkGrayRay, clamp(raycastField * subtleStrength, 0.0, 0.25));
    }

    return half4(half3(col), 1.0);
}
"""

/**
 * Photorealistic 3D Parallax Molded Matte Plastic Backdrop Shader for "Color Glass Mosaic":
 * - Procedural ABS / polycarbonate pebble normal map via central finite differences
 * - Blinn-Phong micro-facet specular + satin polymer lobe aligned to adjustable lightDir & 3D parallax view
 * - Real-time 3D parallax colored caustic reflections & soft contact shadows cast onto the plastic
 *   from live floating liquid-glass UI tiles above it
 * - Smooth transition between location-aware Sunlight & darker reflective Moonlight
 */
private const val MOSAIC_PLASTIC_AGSL = """
uniform float2 resolution;
uniform float time;
uniform float4 plasticBase;
uniform float4 sunColor;
uniform float4 secondaryLight;
uniform float2 lightDir;
uniform float elevation;
uniform float isNight;
uniform float2 parallaxOffset;
uniform float4 cRect0;
uniform float4 cRect1;
uniform float4 cRect2;
uniform float4 cRect3;
uniform float4 cRect4;
uniform float4 cRect5;
uniform float4 cColor0;
uniform float4 cColor1;
uniform float4 cColor2;
uniform float4 cColor3;
uniform float4 cColor4;
uniform float4 cColor5;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float plasticHeight(float2 p) {
    float coarse = valueNoise(p * 0.09);
    float pebble = valueNoise(p * 0.34 + float2(7.3, 19.1));
    float grain = valueNoise(p * 0.88 - float2(3.1, 11.7));
    return coarse * 0.42 + pebble * 0.40 + grain * 0.18;
}

float tileSdf(float2 fragCoord, float4 rect) {
    if (rect.z <= 1.0 || rect.w <= 1.0) return 1e5;
    float2 halfInner = max(rect.zw - float2(18.0), float2(4.0));
    float2 q = abs(fragCoord - rect.xy) - halfInner;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 18.0;
}

float3 applyTileReflection(
    float3 acc,
    float2 fragCoord,
    float4 rect,
    float4 colZ,
    float2 dir,
    float2 parallax,
    float ndl,
    float ndh,
    float isNightFlag,
    float inSelf,
    float inAnyTile
) {
    if (rect.z <= 1.0 || rect.w <= 1.0) return acc;
    float z = colZ.a;
    // Prevent tile A's projected reflection/shadow from bleeding inside tile B's glass interior
    float inOtherTile = clamp(inAnyTile - inSelf, 0.0, 1.0);
    float floorMask = 1.0 - inOtherTile;

    // 1. Soft 3D contact occlusion shadow directly beneath the hovering glass tile
    float2 underCenter = rect.xy + parallax * (8.0 * z) - dir * (7.0 * z);
    float2 halfUnder = max(rect.zw - float2(14.0), float2(4.0));
    float2 qU = abs(fragCoord - underCenter) - halfUnder;
    float dUnder = length(max(qU, 0.0)) + min(max(qU.x, qU.y), 0.0) - 14.0;
    float underShadow = smoothstep(26.0, -8.0, dUnder) * floorMask;
    acc *= (1.0 - underShadow * (isNightFlag > 0.5 ? 0.28 : 0.12));

    // 2. Soft stained-glass transmitted glow only behind THIS tile's own glass footprint
    if (inSelf > 0.001) {
        float transmitStrength = isNightFlag > 0.5 ? 0.22 : 0.16;
        acc += colZ.rgb * (inSelf * transmitStrength * (0.65 + 0.35 * ndl));
    }

    // 3. 3D Parallax Projected Jewel Reflection + Refracted Edge Caustic on exposed plastic around the tile
    float2 projCenter = rect.xy + (-dir * 32.0 + parallax * 22.0) * z;
    float2 halfProj = max(rect.zw + float2(4.0 * z) - float2(16.0), float2(4.0));
    float2 qP = abs(fragCoord - projCenter) - halfProj;
    float dProj = length(max(qP, 0.0)) + min(max(qP.x, qP.y), 0.0) - 16.0;

    float exteriorOnly = clamp(1.0 - inAnyTile, 0.0, 1.0);
    float pool = smoothstep(52.0, -10.0, dProj) * exteriorOnly;
    float edgeCaustic = exp(-abs(dProj - 2.0) * 0.072) * exteriorOnly;
    float pebbleBounce = 0.58 + 0.42 * ndl + pow(ndh, 10.0) * 1.15;

    float amp = isNightFlag > 0.5 ? 0.42 : 0.36;
    acc += colZ.rgb * (pool * 0.42 + edgeCaustic * 0.72) * pebbleBounce * amp;

    // Subtle localized chromatic bounce across nearby exposed plastic texture
    float wideBounce = exp(-max(dProj, 0.0) * 0.032) * exteriorOnly;
    acc += colZ.rgb * wideBounce * (0.12 + pow(ndh, 14.0) * 0.32) * (isNightFlag > 0.5 ? 0.62 : 0.48);
    return acc;
}

half4 main(float2 fragCoord) {
    float2 res = max(resolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;

    // 3D normal perturbation from matte plastic micro-pebbles
    float eps = 1.6;
    float hL = plasticHeight(fragCoord - float2(eps, 0.0));
    float hR = plasticHeight(fragCoord + float2(eps, 0.0));
    float hD = plasticHeight(fragCoord - float2(0.0, eps));
    float hU = plasticHeight(fragCoord + float2(0.0, eps));
    float bumpStrength = isNight > 0.5 ? 0.60 : 0.50;
    float3 N = normalize(float3((hL - hR) * bumpStrength, (hD - hU) * bumpStrength, 1.0));

    // Directional 3D light source driven by user-controlled lightDir + solar/lunar elevation
    float2 dir = length(lightDir) > 0.001 ? normalize(lightDir) : normalize(float2(-0.7, -0.7));
    float zHeight = mix(0.45, 0.95, clamp(elevation, 0.0, 1.0));
    float3 L = normalize(float3(-dir.x * 0.85, -dir.y * 0.85, zHeight));
    float3 V = normalize(float3(parallaxOffset.x * 0.24, parallaxOffset.y * 0.24, 1.0));
    float3 H = normalize(L + V);

    float2 lightOriginUv = float2(0.5, 0.5) + dir * 0.62;
    float2 lightVec = (uv - lightOriginUv) * float2(aspect, 1.0);
    float lightFalloff = exp(-dot(lightVec, lightVec) * 1.15);

    float ndl = max(dot(N, L), 0.0);
    float ndh = max(dot(N, H), 0.0);
    float specBroad = pow(ndh, 7.0) * (isNight > 0.5 ? 0.24 : 0.18);
    float specCrisp = pow(ndh, 42.0) * (isNight > 0.5 ? 0.56 : 0.36);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2) * (isNight > 0.5 ? 0.30 : 0.22);

    float3 baseCol = plasticBase.rgb;
    float ambient = isNight > 0.5 ? 0.52 : 0.82;
    float diffuseBoost = isNight > 0.5 ? 0.50 : 0.25;
    float3 litPlastic = baseCol * (ambient + ndl * diffuseBoost * (0.45 + 0.55 * lightFalloff));

    // Ambient stained-glass caustic ribbons along lightDir with subtle 3D parallax drift
    float2 parallaxUv = uv + parallaxOffset * 0.025;
    float2 perp = float2(-dir.y, dir.x);
    float across = dot((parallaxUv - 0.5) * float2(aspect, 1.0), perp);
    float along = dot((uv - lightOriginUv) * float2(aspect, 1.0), -dir);
    float beamEnv = smoothstep(-0.35, 1.4, along);

    float cWave1 = pow(sin(across * 5.2 + valueNoise(parallaxUv * 2.5) * 0.9) * 0.5 + 0.5, 3.0);
    float cWave2 = pow(sin(across * 7.8 + 1.8) * 0.5 + 0.5, 3.5);
    float cWave3 = pow(cos(across * 6.4 - 0.9) * 0.5 + 0.5, 3.5);

    float3 prismCobalt = float3(0.20, 0.46, 0.96);
    float3 prismAmber = float3(0.95, 0.62, 0.16);
    float3 prismRose = float3(0.90, 0.20, 0.42);
    float3 prismJade = float3(0.12, 0.72, 0.52);

    float3 causticCol = mix(prismCobalt, prismAmber, cWave1) * 0.45 + mix(prismRose, prismJade, cWave2) * 0.40 + secondaryLight.rgb * cWave3 * 0.25;
    causticCol *= mix(float3(1.0), sunColor.rgb, 0.55);

    float causticMask = (cWave1 * 0.45 + cWave2 * 0.35 + cWave3 * 0.20) * beamEnv * lightFalloff;
    float causticAmp = isNight > 0.5 ? 0.13 : 0.14;
    litPlastic = mix(litPlastic, causticCol, clamp(causticMask * causticAmp * (0.6 + 0.4 * ndl), 0.0, 0.26));

    // Compute per-tile occupancy so each glass element never receives reflections from other tiles
    float in0 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect0));
    float in1 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect1));
    float in2 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect2));
    float in3 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect3));
    float in4 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect4));
    float in5 = smoothstep(5.0, -5.0, tileSdf(fragCoord, cRect5));
    float inAnyTile = clamp(max(max(max(in0, in1), max(in2, in3)), max(in4, in5)), 0.0, 1.0);

    // Real 3D Parallax Colored Reflections cast from live mosaic tiles
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect0, cColor0, dir, parallaxOffset, ndl, ndh, isNight, in0, inAnyTile);
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect1, cColor1, dir, parallaxOffset, ndl, ndh, isNight, in1, inAnyTile);
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect2, cColor2, dir, parallaxOffset, ndl, ndh, isNight, in2, inAnyTile);
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect3, cColor3, dir, parallaxOffset, ndl, ndh, isNight, in3, inAnyTile);
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect4, cColor4, dir, parallaxOffset, ndl, ndh, isNight, in4, inAnyTile);
    litPlastic = applyTileReflection(litPlastic, fragCoord, cRect5, cColor5, dir, parallaxOffset, ndl, ndh, isNight, in5, inAnyTile);

    // Specular plastic reflections tinted by solar or moonlight color
    litPlastic += sunColor.rgb * (specBroad + specCrisp) * (0.45 + 0.55 * lightFalloff);
    litPlastic += mix(sunColor.rgb, secondaryLight.rgb, 0.4) * fresnel * lightFalloff;

    // Tactile micro-pebble grain variation
    float microTint = (hR - 0.5) * (isNight > 0.5 ? 0.048 : 0.035);
    litPlastic += float3(microTint);

    return half4(half3(clamp(litPlastic, 0.0, 1.0)), 1.0);
}
"""

/**
 * Apple-style optical Liquid Glass lens shader:
 * - Convex center magnification
 * - Squircle meniscus edge refraction
 * - Chromatic RGB dispersion along curved rim
 * - Directional Fresnel specular highlight
 */
private const val LIQUID_GLASS_LENS_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float cornerRadius;
uniform float time;
uniform float refractStrength;
uniform float lensZoom;
uniform float isDark;

half4 main(float2 fragCoord) {
    float2 safeSize = max(size, float2(2.0, 2.0));
    float2 halfSize = safeSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = min(cornerRadius * 1.18, min(halfSize.x, halfSize.y));
    float2 innerHalf = max(halfSize - float2(r), float2(0.0));
    float2 q = abs(p) - innerHalf;

    float2 qPos = max(q, float2(0.0));
    float superDist = pow(pow(qPos.x, 3.2) + pow(qPos.y, 3.2), 1.0 / 3.2);
    float sdf = superDist + min(max(q.x, q.y), 0.0) - r;

    float edgeBand = min(54.0, min(halfSize.x, halfSize.y) * 0.72);
    float edgeFactor = clamp(1.0 + sdf / max(edgeBand, 1.0), 0.0, 1.0);
    float lensCurve = pow(edgeFactor, 1.85);

    float2 gradDir = float2(0.0, -1.0);
    if (q.x > 0.0 && q.y > 0.0) {
        float2 g = float2(pow(q.x + 0.001, 2.2), pow(q.y + 0.001, 2.2));
        gradDir = normalize(g) * float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    } else if (q.x > q.y) {
        gradDir = float2(p.x >= 0.0 ? 1.0 : -1.0, 0.0);
    } else {
        gradDir = float2(0.0, p.y >= 0.0 ? 1.0 : -1.0);
    }

    float2 centeredUv = p / max(halfSize, float2(1.0));
    float radial2 = dot(centeredUv, centeredUv);
    float2 magnifierOffset = p * (lensZoom * (1.0 - clamp(radial2 * 0.35, 0.0, 0.7)));

    float rippleX = sin(fragCoord.y * 0.025 + time * 1.1) * 1.8;
    float rippleY = cos(fragCoord.x * 0.022 - time * 0.95) * 1.8;

    float2 disp = gradDir * (lensCurve * refractStrength) + magnifierOffset + float2(rippleX, rippleY);

    float chromaSpread = 0.22 * edgeFactor + 0.025;
    float2 uvR = clamp(fragCoord - disp * (1.0 + chromaSpread), float2(0.0), safeSize);
    float2 uvG = clamp(fragCoord - disp, float2(0.0), safeSize);
    float2 uvB = clamp(fragCoord - disp * (1.0 - chromaSpread), float2(0.0), safeSize);

    half4 cR = composable.eval(uvR);
    half4 cG = composable.eval(uvG);
    half4 cB = composable.eval(uvB);

    half4 refracted = half4(cR.r, cG.g, cB.b, cG.a);

    float topLeftAlign = clamp(dot(-gradDir, normalize(float2(-0.62, -0.88))), 0.0, 1.0);
    float bottomRightAlign = clamp(dot(-gradDir, normalize(float2(0.62, 0.88))), 0.0, 1.0);
    float fresnel = pow(edgeFactor, 2.5) * (0.28 + 0.72 * topLeftAlign);
    float bounceRim = pow(edgeFactor, 3.2) * bottomRightAlign * 0.45;

    half3 specularColor = isDark > 0.5 ? half3(0.88, 0.93, 1.0) : half3(1.0, 1.0, 1.0);
    refracted.rgb = mix(refracted.rgb, specularColor, fresnel * (isDark > 0.5 ? 0.34 : 0.52));
    refracted.rgb += specularColor * bounceRim * (isDark > 0.5 ? 0.20 : 0.28);

    return refracted;
}
"""

private fun safeCreateRuntimeShader(source: String): RuntimeShader? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return try {
        RuntimeShader(source)
    } catch (_: Throwable) {
        null
    }
}

@Composable
private fun rememberMosaicParallaxHolder(enabled: Boolean): MosaicParallaxHolder {
    val holder = remember { MosaicParallaxHolder() }
    val context = LocalContext.current

    DisposableEffect(enabled, context) {
        if (!enabled) {
            holder.tiltX = 0f
            holder.tiltY = 0f
            return@DisposableEffect onDispose {}
        }

        val sensorManager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Throwable) {
            null
        }
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size >= 2) {
                    val normX = (-event.values[0] / 5.5f).coerceIn(-1f, 1f)
                    val normY = ((event.values[1] - 4.2f) / 5.5f).coerceIn(-1f, 1f)
                    holder.tiltX = holder.tiltX * 0.84f + normX * 0.16f
                    holder.tiltY = holder.tiltY * 0.84f + normY * 0.16f
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        try {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        } catch (_: Throwable) {
            // Safe fallback on headless/sensorless environments
        }

        onDispose {
            try {
                sensorManager.unregisterListener(listener)
            } catch (_: Throwable) {
            }
        }
    }

    return holder
}

/**
 * Dual-layer optical Liquid Glass stage:
 * - Captures ONLY the animated shader backdrop into `LocalBackdropGlassLayer` so all body cards
 *   (`useForegroundBackdrop = false`) render real optical blur + liquid refraction with zero recursion.
 * - Captures backdrop + scrolling cards into `LocalForegroundGlassLayer` so floating chrome
 *   (`useForegroundBackdrop = true`) refracts scrolling content directly underneath!
 */
@Composable
fun LiquidGlassStage(
    theme: OffgridThemeSpec,
    modifier: Modifier = Modifier,
    backdropContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "LiquidStageRaycastClock")
    val liquidTimeState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 62.8318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 56000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "LiquidStageTimeUniform"
    )

    val hostState = remember { LiquidHostState() }
    val casterRegistry = remember { MosaicCasterRegistry() }
    val parallaxHolder = rememberMosaicParallaxHolder(enabled = theme.isMosaic)
    val backdropLayer = rememberGraphicsLayer()
    val foregroundLayer = rememberGraphicsLayer()

    CompositionLocalProvider(
        LocalLiquidTimeState provides liquidTimeState,
        LocalLiquidHostState provides hostState,
        LocalMosaicCasterRegistry provides casterRegistry,
        LocalMosaicParallaxHolder provides parallaxHolder,
        LocalBackdropGlassLayer provides backdropLayer,
        LocalForegroundGlassLayer provides foregroundLayer
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val s = coords.size
                    val vp = if (s.width > 0 && s.height > 0) Offset(s.width.toFloat(), s.height.toFloat()) else hostState.viewport
                    hostState.updateLayout(coords.boundsInRoot().topLeft, vp)
                }
        ) {
            // 1. Sibling Backdrop Canvas recorded cleanly into backdropLayer (zero nested record)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        // Track live time, stage origin, and mosaic caster positions for per-frame scroll sync
                        liquidTimeState.value
                        hostState.origin
                        if (theme.isMosaic) casterRegistry.version
                        if (size.width >= 1f && size.height >= 1f) {
                            try {
                                backdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                            } catch (_: Throwable) {
                                drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                LiquidRaycastBackdropCanvas(
                    theme = theme,
                    liquidTimeState = liquidTimeState
                )
            }

            // 2. Foreground Recorded Layer: composites backdropLayer + scrollable UI into foregroundLayer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        liquidTimeState.value
                        hostState.origin
                        if (theme.isMosaic) casterRegistry.version
                        if (size.width >= 1f && size.height >= 1f) {
                            try {
                                foregroundLayer.record {
                                    drawLayer(backdropLayer)
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(foregroundLayer)
                            } catch (_: Throwable) {
                                try {
                                    drawLayer(backdropLayer)
                                } catch (_: Throwable) {
                                }
                                drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                backdropContent()
            }

            // 3. Floating Glass Overlay Layer: Samples & refracts the live scene above!
            overlayContent()
        }
    }
}

@Composable
private fun LiquidRaycastBackdropCanvas(
    theme: OffgridThemeSpec,
    liquidTimeState: State<Float>
) {
    val raycastShader = remember { safeCreateRuntimeShader(FLUID_RAYCAST_AGSL) }
    val mosaicPlasticShader = remember { safeCreateRuntimeShader(MOSAIC_PLASTIC_AGSL) }
    val solarState = LocalSolarLightState.current
    val lightAngleDeg = LocalMosaicLightAngleDeg.current
    val hostState = LocalLiquidHostState.current
    val casterRegistry = LocalMosaicCasterRegistry.current
    val parallaxHolder = LocalMosaicParallaxHolder.current
    val isBrutalistNoir = theme.id == "LIQUID_BRUTALIST_NOIR"
    val modeCode = themeModeCode(theme)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(if (theme.isMosaic) solarState.plasticBaseColor else theme.paperColor)
    ) {
        val t = liquidTimeState.value
        val hostOrigin = hostState.origin
        val (lx, ly) = SolarLocationEngine.angleDegToUnitVector(lightAngleDeg)
        val px = (parallaxHolder.tiltX * 0.72f + sin(t * 0.45f) * 0.30f).coerceIn(-1f, 1f)
        val py = (parallaxHolder.tiltY * 0.72f + cos(t * 0.35f) * 0.24f).coerceIn(-1f, 1f)

        val activeCasters = if (theme.isMosaic) {
            // Read snapshot version inside draw scope so scrolled tiles stay locked 1:1 with backdrop
            casterRegistry.version
            casterRegistry.topVisibleCasters(
                hostOrigin = hostOrigin,
                viewportWidth = size.width,
                viewportHeight = size.height,
                maxCount = 6
            )
        } else {
            emptyList()
        }

        if (theme.isMosaic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && mosaicPlasticShader != null) {
            try {
                mosaicPlasticShader.setFloatUniform("resolution", size.width, size.height)
                mosaicPlasticShader.setFloatUniform("time", t)
                mosaicPlasticShader.setFloatUniform(
                    "plasticBase",
                    solarState.plasticBaseColor.red,
                    solarState.plasticBaseColor.green,
                    solarState.plasticBaseColor.blue,
                    1f
                )
                mosaicPlasticShader.setFloatUniform(
                    "sunColor",
                    solarState.sunColor.red,
                    solarState.sunColor.green,
                    solarState.sunColor.blue,
                    1f
                )
                mosaicPlasticShader.setFloatUniform(
                    "secondaryLight",
                    solarState.secondaryLightColor.red,
                    solarState.secondaryLightColor.green,
                    solarState.secondaryLightColor.blue,
                    1f
                )
                mosaicPlasticShader.setFloatUniform("lightDir", lx, ly)
                mosaicPlasticShader.setFloatUniform("elevation", solarState.elevation)
                mosaicPlasticShader.setFloatUniform("isNight", if (solarState.isNight) 1f else 0f)
                mosaicPlasticShader.setFloatUniform("parallaxOffset", px, py)

                for (i in 0 until 6) {
                    val caster = activeCasters.getOrNull(i)
                    if (caster != null) {
                        val b = caster.boundsInRoot
                        val cx = b.left - hostState.origin.x + b.width * 0.5f
                        val cy = b.top - hostState.origin.y + b.height * 0.5f
                        mosaicPlasticShader.setFloatUniform(
                            "cRect$i",
                            cx,
                            cy,
                            b.width * 0.5f,
                            b.height * 0.5f
                        )
                        mosaicPlasticShader.setFloatUniform(
                            "cColor$i",
                            caster.color.red,
                            caster.color.green,
                            caster.color.blue,
                            caster.elevation
                        )
                    } else {
                        mosaicPlasticShader.setFloatUniform("cRect$i", 0f, 0f, 0f, 0f)
                        mosaicPlasticShader.setFloatUniform("cColor$i", 0f, 0f, 0f, 1f)
                    }
                }

                drawRect(brush = ShaderBrush(mosaicPlasticShader))
            } catch (_: Throwable) {
                drawRect(color = solarState.plasticBaseColor)
            }
        } else if (!theme.isMosaic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && raycastShader != null) {
            try {
                raycastShader.setFloatUniform("resolution", size.width, size.height)
                raycastShader.setFloatUniform("time", t)
                raycastShader.setFloatUniform("baseColor", theme.paperColor.red, theme.paperColor.green, theme.paperColor.blue, theme.paperColor.alpha)
                raycastShader.setFloatUniform("accentA", theme.accentColor.red, theme.accentColor.green, theme.accentColor.blue, theme.accentColor.alpha)
                raycastShader.setFloatUniform("accentB", theme.accentSecondary.red, theme.accentSecondary.green, theme.accentSecondary.blue, theme.accentSecondary.alpha)
                raycastShader.setFloatUniform("isDark", if (theme.isDark) 1f else 0f)
                raycastShader.setFloatUniform("isGlass", if (theme.isGlass) 1f else 0f)
                raycastShader.setFloatUniform("isBrutalistNoir", if (isBrutalistNoir) 1f else 0f)
                raycastShader.setFloatUniform("themeMode", modeCode)
                drawRect(brush = ShaderBrush(raycastShader))
            } catch (_: Throwable) {
                drawRect(color = theme.paperColor)
            }
        } else if (theme.isMosaic) {
            // Canvas fallback for Color Glass Mosaic (API < 33 or Robolectric): textured polymer + 3D parallax reflections
            val w = size.width
            val h = size.height
            drawRect(color = solarState.plasticBaseColor)
            val lightOrigin = Offset(w * (0.5f + lx * 0.55f), h * (0.5f + ly * 0.55f))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        solarState.sunColor.copy(alpha = if (solarState.isNight) 0.24f else 0.42f),
                        solarState.secondaryLightColor.copy(alpha = if (solarState.isNight) 0.10f else 0.14f),
                        Color.Transparent
                    ),
                    center = lightOrigin,
                    radius = maxOf(w, h) * 0.9f
                )
            )

            // 3D parallax colored reflections cast by live mosaic UI tiles (tightly anchored to avoid bleed)
            activeCasters.forEach { caster ->
                val b = caster.boundsInRoot
                val z = caster.elevation
                val cx = b.left - hostOrigin.x + b.width * 0.5f
                val cy = b.top - hostOrigin.y + b.height * 0.5f
                val shiftX = (-lx * 32f + px * 22f) * z
                val shiftY = (-ly * 32f + py * 22f) * z
                val projCenter = Offset(cx + shiftX, cy + shiftY)
                val projRadius = maxOf(b.width, b.height) * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            caster.color.copy(alpha = if (solarState.isNight) 0.28f else 0.22f),
                            caster.color.copy(alpha = if (solarState.isNight) 0.10f else 0.07f),
                            Color.Transparent
                        ),
                        center = projCenter,
                        radius = projRadius
                    ),
                    center = projCenter,
                    radius = projRadius
                )
            }

            // Projected stained-glass caustic ribbons along the light direction
            theme.mosaicTileColors.take(4).forEachIndexed { idx, tileCol ->
                val shift = (idx - 1.5f) * 0.16f
                val targetX = w * (0.5f - lx * 0.45f + shift + px * 0.03f)
                val targetY = h * (0.5f - ly * 0.45f + shift * 0.5f + py * 0.03f)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(tileCol.copy(alpha = if (solarState.isNight) 0.10f else 0.14f), Color.Transparent),
                        start = lightOrigin,
                        end = Offset(targetX, targetY)
                    ),
                    start = lightOrigin,
                    end = Offset(targetX, targetY),
                    strokeWidth = w * 0.22f
                )
            }
        } else {
            // Fast draw-phase volumetric & atmospheric fallback (API < 33 / Robolectric)
            drawRect(color = theme.paperColor)
            val w = size.width
            val h = size.height

            when (theme.id) {
                "ASTRO" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(w * 0.65f, h * 0.34f),
                            radius = w * 0.65f
                        ),
                        center = Offset(w * 0.65f, h * 0.34f),
                        radius = w * 0.65f
                    )
                    for (i in 0..36) {
                        val sx = ((i * 197 + 43) % 100) / 100f * w
                        val sy = ((i * 313 + 71) % 100) / 100f * h
                        val twinkle = 0.35f + 0.55f * (0.5f + 0.5f * sin(t * 2.2f + i * 1.7f))
                        drawCircle(
                            color = Color(0xFFDCE8FF).copy(alpha = twinkle),
                            radius = if (i % 5 == 0) 2.6f else 1.5f,
                            center = Offset(sx, sy)
                        )
                    }
                }
                "SAKURA" -> {
                    for (i in 0..14) {
                        val pxS = ((i * 131 + t * 18f) % w.coerceAtLeast(1f))
                        val pyS = ((i * 211 + t * 26f) % h.coerceAtLeast(1f))
                        drawCircle(
                            color = Color(0xFFE87CA2).copy(alpha = 0.28f),
                            radius = 7f + (i % 4) * 2.5f,
                            center = Offset(pxS, pyS)
                        )
                    }
                }
                "AUTUMN" -> {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF8C3608).copy(alpha = 0.32f))
                        )
                    )
                    for (i in 0..16) {
                        val ex = ((i * 173 + sin(t + i) * 20f) % w.coerceAtLeast(1f))
                        val ey = h - ((i * 149 + t * 32f) % h.coerceAtLeast(1f))
                        drawCircle(
                            color = Color(0xFFFF8C2B).copy(alpha = 0.42f),
                            radius = 3.2f,
                            center = Offset(ex, ey)
                        )
                    }
                }
                "MATCHA" -> {
                    val center = Offset(w * 0.5f, h * 0.38f)
                    for (r in 1..4) {
                        drawCircle(
                            color = theme.accentColor.copy(alpha = 0.09f),
                            radius = w * 0.16f * r + (t * 8f % 28f),
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
                        )
                    }
                }
                "NORDIC" -> {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF4CA8A0).copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
                }
                "BRUTALIST_1" -> {
                    val step = 64f
                    var x = 0f
                    while (x < w) {
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        y += step
                    }
                }
                "BRUTALIST_2" -> {
                    drawLine(
                        color = theme.accentColor.copy(alpha = 0.22f),
                        start = Offset(w * 0.85f, 0f),
                        end = Offset(w * 0.45f, h),
                        strokeWidth = 38f
                    )
                }
                "ANCIENT_GREECE" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentColor.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(w * 0.82f, h * 0.16f),
                            radius = w * 0.62f
                        ),
                        center = Offset(w * 0.82f, h * 0.16f),
                        radius = w * 0.62f
                    )
                    for (colIdx in 0..4) {
                        val xPos = w * (0.12f + colIdx * 0.20f)
                        drawLine(
                            color = theme.accentSecondary.copy(alpha = 0.08f),
                            start = Offset(xPos, 0f),
                            end = Offset(xPos + w * 0.08f, h * 0.75f),
                            strokeWidth = 28f
                        )
                    }
                }
                "ANCIENT_CHINA" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentColor.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(w * 0.76f, h * 0.16f),
                            radius = w * 0.55f
                        ),
                        center = Offset(w * 0.76f, h * 0.16f),
                        radius = w * 0.55f
                    )
                    val mountainPath = Path().apply {
                        moveTo(0f, h)
                        lineTo(0f, h * 0.58f)
                        lineTo(w * 0.26f, h * 0.47f)
                        lineTo(w * 0.54f, h * 0.60f)
                        lineTo(w * 0.80f, h * 0.44f)
                        lineTo(w, h * 0.56f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(mountainPath, color = Color(0xFF0A1210).copy(alpha = 0.65f))
                    for (i in 0..8) {
                        val lx = ((i * 157 + sin(t + i) * 16f) % w.coerceAtLeast(1f))
                        val ly = h - ((i * 181 + t * 22f) % h.coerceAtLeast(1f))
                        drawCircle(
                            color = theme.accentSecondary.copy(alpha = 0.36f),
                            radius = 3.5f,
                            center = Offset(lx, ly)
                        )
                    }
                }
            }

            val originX = w * (0.22f + 0.08f * sin(t * 0.25f))
            val originY = -h * 0.08f
            val rayAlpha = when {
                isBrutalistNoir -> 0.14f
                theme.isGlass && theme.isDark -> 0.08f
                theme.isDark -> 0.06f
                else -> 0.04f
            }
            val rayColor = if (theme.isDark) Color(0xFF6B7280) else Color(0xFF4B5563)

            for (i in 0..4) {
                val spread = 0.22f + i * 0.17f + sin(t * 0.18f + i) * 0.04f
                val path = Path().apply {
                    moveTo(originX, originY)
                    lineTo(w * (spread - 0.14f), h * 1.1f)
                    lineTo(w * (spread + 0.10f), h * 1.1f)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            rayColor.copy(alpha = rayAlpha),
                            rayColor.copy(alpha = rayAlpha * 0.35f),
                            Color.Transparent
                        )
                    )
                )
            }
        }
    }
}

@Composable
fun LiquidGlassBackground(
    theme: OffgridThemeSpec,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "LiquidRaycastClock")
    val liquidTimeState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 62.8318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 56000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "LiquidTimeUniform"
    )

    val hostState = remember { LiquidHostState() }
    val casterRegistry = remember { MosaicCasterRegistry() }
    val parallaxHolder = rememberMosaicParallaxHolder(enabled = theme.isMosaic)
    val backdropLayer = rememberGraphicsLayer()

    CompositionLocalProvider(
        LocalLiquidTimeState provides liquidTimeState,
        LocalLiquidHostState provides hostState,
        LocalMosaicCasterRegistry provides casterRegistry,
        LocalMosaicParallaxHolder provides parallaxHolder,
        LocalBackdropGlassLayer provides backdropLayer
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val s = coords.size
                    val vp = if (s.width > 0 && s.height > 0) Offset(s.width.toFloat(), s.height.toFloat()) else hostState.viewport
                    hostState.updateLayout(coords.boundsInRoot().topLeft, vp)
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        liquidTimeState.value
                        hostState.origin
                        if (theme.isMosaic) casterRegistry.version
                        if (size.width >= 1f && size.height >= 1f) {
                            try {
                                backdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdropLayer)
                            } catch (_: Throwable) {
                                drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                LiquidRaycastBackdropCanvas(
                    theme = theme,
                    liquidTimeState = liquidTimeState
                )
            }
            content()
        }
    }
}

/**
 * Interactive viscoelastic jelly-fluid physics modifier for Glass surfaces, buttons, and chips:
 * - Finger movement & hover generate directional velocity slosh and underdamped spring wobble
 * - Combined with LiquidJellyShape so real corners swell and trailing edges neck smoothly inward
 * - Anchors TransformOrigin opposite the finger pull instead of rigid magnet translation
 * - Click-stop release fires an incompressible droplet rebound with surface-tension snap
 */
fun Modifier.liquidSpringPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.915f,
    hoveredScale: Float = 1.045f,
    jellyState: JellyMorphState? = null
): Modifier = composed {
    val theme = LocalOffgridTheme.current
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val isFluidTheme = theme.isGlass || theme.isLiquid || !isBrutalistRigid

    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current

    val state = jellyState ?: rememberJellyMorphState()
    var componentSize by remember { mutableStateOf(IntSize(100, 100)) }
    val pointerNormX = state.pointerNormX
    val pointerNormY = state.pointerNormY
    val sloshX = state.sloshX
    val sloshY = state.sloshY
    val pressWeight = state.pressWeight
    val gleamAlpha = state.gleamAlpha
    val fluidScale = state.fluidScale
    var wasPressedForBounce by remember { mutableStateOf(false) }
    var prevPressedForHaptic by remember { mutableStateOf(false) }
    var isPointerDown by remember { mutableStateOf(false) }
    var isPointerHovering by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val pressAmp = if (pressedScale < 1f) (1f - pressedScale) else (pressedScale - 1f)
    val expandedPressScale = if (isBrutalistRigid) {
        0.985f
    } else {
        (1f + pressAmp * 0.72f).coerceIn(1.024f, 1.13f)
    }
    val effectiveHoveredScale = if (isBrutalistRigid) minOf(hoveredScale, 1.015f) else hoveredScale

    LaunchedEffect(isPressed, isFluidTheme) {
        if (isFluidTheme && isPressed != prevPressedForHaptic) {
            try {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } catch (_: Throwable) {
            }
        }
        prevPressedForHaptic = isPressed
    }

    LaunchedEffect(isPressed, isHovered, isPointerHovering, isBrutalistRigid, expandedPressScale) {
        val hoverActive = isHovered || isPointerHovering
        if (isPressed) {
            wasPressedForBounce = true
            launch {
                pressWeight.animateTo(
                    targetValue = if (isBrutalistRigid) 0f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f)
                )
            }
            fluidScale.animateTo(
                targetValue = expandedPressScale,
                animationSpec = spring(
                    dampingRatio = if (isBrutalistRigid) 0.85f else 0.70f,
                    stiffness = if (isBrutalistRigid) 480f else 285f
                )
            )
        } else if (wasPressedForBounce) {
            wasPressedForBounce = false
            val targetRest = if (hoverActive) effectiveHoveredScale else 1f
            launch {
                pressWeight.animateTo(
                    targetValue = if (isBrutalistRigid || !hoverActive) 0f else 0.82f,
                    animationSpec = spring(dampingRatio = 0.34f, stiffness = 195f)
                )
            }
            if (isBrutalistRigid) {
                fluidScale.animateTo(
                    targetValue = targetRest,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                )
            } else {
                val reboundImpulse = -(pressAmp * 16.0f).coerceIn(0.75f, 1.95f)
                fluidScale.animateTo(
                    targetValue = targetRest,
                    animationSpec = spring(
                        dampingRatio = 0.38f,
                        stiffness = 200f
                    ),
                    initialVelocity = reboundImpulse
                )
            }
        } else {
            val restTarget = if (hoverActive) effectiveHoveredScale else 1f
            launch {
                pressWeight.animateTo(
                    targetValue = if (isBrutalistRigid || !hoverActive) 0f else 0.82f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = 220f)
                )
            }
            fluidScale.animateTo(
                targetValue = restTarget,
                animationSpec = spring(
                    dampingRatio = if (isBrutalistRigid) 0.82f else 0.46f,
                    stiffness = 235f
                )
            )
        }
    }

    val pressFactor by animateFloatAsState(
        targetValue = when {
            isPressed -> 1f
            isHovered || isPointerHovering -> 0.85f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = if (isBrutalistRigid) 0.80f else 0.36f,
            stiffness = 215f
        ),
        label = "LiquidTiltWeight"
    )

    // Safety net: ensure gleam, pointer offset, and slosh ALWAYS settle back cleanly after interaction
    LaunchedEffect(isPressed, isHovered, isPointerDown, isPointerHovering) {
        val hoverActive = isHovered || isPointerHovering
        if (!isPointerDown && !isPressed) {
            val targetGleam = if (hoverActive) 0.55f else 0f
            if (gleamAlpha.targetValue != targetGleam || (!gleamAlpha.isRunning && abs(gleamAlpha.value - targetGleam) > 0.005f)) {
                coroutineScope.launch {
                    gleamAlpha.animateTo(targetGleam, tween(durationMillis = 190))
                }
            }
            if (!hoverActive) {
                if (pointerNormX.targetValue != 0f || (!pointerNormX.isRunning && abs(pointerNormX.value) > 0.005f)) {
                    coroutineScope.launch {
                        pointerNormX.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 195f))
                    }
                }
                if (pointerNormY.targetValue != 0f || (!pointerNormY.isRunning && abs(pointerNormY.value) > 0.005f)) {
                    coroutineScope.launch {
                        pointerNormY.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 195f))
                    }
                }
                if (sloshX.targetValue != 0f || (!sloshX.isRunning && abs(sloshX.value) > 0.005f)) {
                    coroutineScope.launch {
                        sloshX.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 165f))
                    }
                }
                if (sloshY.targetValue != 0f || (!sloshY.isRunning && abs(sloshY.value) > 0.005f)) {
                    coroutineScope.launch {
                        sloshY.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 165f))
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isPointerDown = false
            isPointerHovering = false
        }
    }

    this
        .onSizeChanged { componentSize = it }
        .pointerInput(interactionSource, isBrutalistRigid) {
            var activeAnimJob: Job? = null
            var sloshJobX: Job? = null
            var sloshJobY: Job? = null
            var wasActive = false
            var prevNx = 0f
            var prevNy = 0f
            var hasPrevPointer = false

            fun triggerSlosh(dx: Float, dy: Float, gain: Float) {
                if (isBrutalistRigid) return
                if (abs(dx) > 0.006f) {
                    val kickX = (dx * gain).coerceIn(-4.2f, 4.2f)
                    val targetPeekX = (dx * 1.35f).coerceIn(-0.95f, 0.95f)
                    sloshJobX?.cancel()
                    sloshJobX = coroutineScope.launch {
                        sloshX.animateTo(
                            targetValue = targetPeekX,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                            initialVelocity = kickX
                        )
                        sloshX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.26f, stiffness = 160f)
                        )
                    }
                }
                if (abs(dy) > 0.006f) {
                    val kickY = (dy * gain).coerceIn(-4.2f, 4.2f)
                    val targetPeekY = (dy * 1.35f).coerceIn(-0.95f, 0.95f)
                    sloshJobY?.cancel()
                    sloshJobY = coroutineScope.launch {
                        sloshY.animateTo(
                            targetValue = targetPeekY,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                            initialVelocity = kickY
                        )
                        sloshY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.26f, stiffness = 160f)
                        )
                    }
                }
            }

            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.any { it.pressed }
                        val change = event.changes.firstOrNull()
                        val hasSize = componentSize.width > 0 && componentSize.height > 0

                        if (active && change != null && hasSize) {
                            wasActive = true
                            isPointerDown = true
                            val halfW = componentSize.width * 0.5f
                            val halfH = componentSize.height * 0.5f
                            val nx = ((change.position.x - halfW) / halfW).coerceIn(-1f, 1f)
                            val ny = ((change.position.y - halfH) / halfH).coerceIn(-1f, 1f)
                            if (hasPrevPointer) {
                                triggerSlosh(nx - prevNx, ny - prevNy, gain = 7.2f)
                            } else {
                                triggerSlosh(nx * 0.45f, ny * 0.45f, gain = 5.4f)
                            }
                            prevNx = nx
                            prevNy = ny
                            hasPrevPointer = true
                            activeAnimJob?.cancel()
                            activeAnimJob = coroutineScope.launch {
                                launch { pointerNormX.snapTo(nx) }
                                launch { pointerNormY.snapTo(ny) }
                                launch { gleamAlpha.snapTo(1f) }
                                if (!isBrutalistRigid) {
                                    launch { pressWeight.snapTo(1f) }
                                }
                            }
                        } else if (wasActive) {
                            wasActive = false
                            isPointerDown = false
                            hasPrevPointer = false
                            activeAnimJob?.cancel()
                            val keepHover = isHovered || isPointerHovering
                            if (!isBrutalistRigid) {
                                sloshJobX?.cancel()
                                sloshJobX = coroutineScope.launch {
                                    sloshX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.24f, stiffness = 168f),
                                        initialVelocity = -prevNx * 3.8f
                                    )
                                }
                                sloshJobY?.cancel()
                                sloshJobY = coroutineScope.launch {
                                    sloshY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.24f, stiffness = 168f),
                                        initialVelocity = -prevNy * 3.8f
                                    )
                                }
                            }
                            activeAnimJob = coroutineScope.launch {
                                launch { gleamAlpha.animateTo(if (keepHover) 0.55f else 0f, tween(durationMillis = 190)) }
                                if (!keepHover) {
                                    launch { pointerNormX.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 195f)) }
                                    launch { pointerNormY.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 195f)) }
                                    launch { pressWeight.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 195f)) }
                                }
                            }
                        } else if (event.type == PointerEventType.Exit) {
                            isPointerHovering = false
                            hasPrevPointer = false
                            activeAnimJob?.cancel()
                            activeAnimJob = coroutineScope.launch {
                                launch { gleamAlpha.animateTo(0f, tween(durationMillis = 190)) }
                                launch { pointerNormX.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 195f)) }
                                launch { pointerNormY.animateTo(0f, spring(dampingRatio = 0.30f, stiffness = 195f)) }
                                launch { pressWeight.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 195f)) }
                            }
                        } else if ((event.type == PointerEventType.Enter || event.type == PointerEventType.Move) &&
                            change != null && hasSize
                        ) {
                            isPointerHovering = true
                            val halfW = componentSize.width * 0.5f
                            val halfH = componentSize.height * 0.5f
                            val nx = ((change.position.x - halfW) / halfW).coerceIn(-1f, 1f)
                            val ny = ((change.position.y - halfH) / halfH).coerceIn(-1f, 1f)
                            if (hasPrevPointer) {
                                triggerSlosh(nx - prevNx, ny - prevNy, gain = 6.8f)
                            } else {
                                triggerSlosh(nx * 0.40f, ny * 0.40f, gain = 4.8f)
                            }
                            prevNx = nx
                            prevNy = ny
                            hasPrevPointer = true
                            activeAnimJob?.cancel()
                            activeAnimJob = coroutineScope.launch {
                                launch { pointerNormX.animateTo(nx, spring(dampingRatio = 0.58f, stiffness = 400f)) }
                                launch { pointerNormY.animateTo(ny, spring(dampingRatio = 0.58f, stiffness = 400f)) }
                                launch { gleamAlpha.animateTo(0.62f, tween(durationMillis = 90)) }
                                if (!isBrutalistRigid) {
                                    launch { pressWeight.animateTo(0.85f, spring(dampingRatio = 0.48f, stiffness = 280f)) }
                                }
                            }
                        }
                    }
                }
            } finally {
                isPointerDown = false
                isPointerHovering = false
                activeAnimJob?.cancel()
                sloshJobX?.cancel()
                sloshJobY?.cancel()
            }
        }
        .hoverable(interactionSource = interactionSource)
        .graphicsLayer {
            val nx = pointerNormX.value
            val ny = pointerNormY.value
            val sx = sloshX.value
            val sy = sloshY.value
            val baseScale = fluidScale.value
            val w = pressFactor
            if (isFluidTheme && !isBrutalistRigid) {
                // Anchor slightly away from the finger so jelly stretches organically toward the cursor
                transformOrigin = TransformOrigin(
                    pivotFractionX = (0.5f - nx * 0.18f).coerceIn(0.24f, 0.76f),
                    pivotFractionY = (0.5f - ny * 0.18f).coerceIn(0.24f, 0.76f)
                )
                // Area-conserving viscoelastic stretch along drag/slosh axis (not rigid magnet slide)
                val sloshStretchX = abs(sx) * 0.058f - abs(sy) * 0.036f
                val sloshStretchY = abs(sy) * 0.058f - abs(sx) * 0.036f
                val poissonDelta = (abs(ny) - abs(nx)) * 0.022f * w
                val directionalStretch = (abs(nx) - abs(ny)) * 0.024f * w

                scaleX = (baseScale + poissonDelta + directionalStretch + sloshStretchX).coerceIn(0.84f, 1.20f)
                scaleY = (baseScale - poissonDelta * 0.65f - directionalStretch * 0.5f + sloshStretchY).coerceIn(0.84f, 1.20f)

                val gentleDriftX = (componentSize.width * 0.024f).coerceIn(2f, 6f)
                val gentleDriftY = (componentSize.height * 0.030f).coerceIn(2f, 6f)
                rotationX = (-ny * 6.8f - sy * 5.2f) * w.coerceAtLeast(abs(sy) * 0.65f)
                rotationY = (nx * 6.8f + sx * 5.2f) * w.coerceAtLeast(abs(sx) * 0.65f)
                translationX = (nx * gentleDriftX * w) + (sx * gentleDriftX * 1.15f)
                translationY = (ny * gentleDriftY * w) + (sy * gentleDriftY * 1.15f)
                cameraDistance = 12f * density
            } else {
                scaleX = baseScale
                scaleY = baseScale
            }
        }
        .drawWithContent {
            drawContent()
            val gAlpha = gleamAlpha.value
            if (gAlpha > 0.01f && size.width > 1f && size.height > 1f) {
                val cx = size.width * (0.5f + (pointerNormX.value * 0.36f + sloshX.value * 0.14f).coerceIn(-0.48f, 0.48f))
                val cy = size.height * (0.5f + (pointerNormY.value * 0.36f + sloshY.value * 0.14f).coerceIn(-0.48f, 0.48f))
                val r = (minOf(size.width, size.height) * 0.72f).coerceAtLeast(32f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (if (theme.isGlass) 0.21f else 0.15f) * gAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    )
                )
            }
        }
}

/**
 * Apple-style optical Liquid Glass surface using Squircle geometry.
 *
 * - When [useForegroundBackdrop] is true (floating headers, FABs, toolbars),
 *   it samples the live foreground layer (`LocalForegroundGlassLayer`: backdrop + scrolling cards),
 *   blurs it, magnifies the center, and refracts edges with chromatic dispersion.
 * - When [useForegroundBackdrop] is false (body cards, lists, forms),
 *   it samples the live backdrop layer (`LocalBackdropGlassLayer`) with real `RenderEffect` blur
 *   and `LIQUID_GLASS_LENS_AGSL` refraction — zero recursion and consistent glass everywhere!
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    refractStrength: Float = 36f,
    blurRadius: Float = 14f,
    lensZoom: Float = 0.06f,
    useForegroundBackdrop: Boolean = false,
    mosaicSlot: Int? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val solarState = LocalSolarLightState.current
    val lightAngleDeg = LocalMosaicLightAngleDeg.current
    val autoSlot = remember { MosaicSlotSequencer.next() }
    val resolvedMosaicTint = mosaicTileTintForSlot(theme, mosaicSlot ?: autoSlot)

    val radius = if (theme.cornerRadius == 0.dp) 0.dp else (cornerRadius ?: theme.cornerRadius)
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(radius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = radius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 0.42f
        )
    }
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { radius.toPx() }
    val liquidTimeState = LocalLiquidTimeState.current
    val backdropLayer = LocalBackdropGlassLayer.current
    val foregroundLayer = LocalForegroundGlassLayer.current
    val targetGlassLayer = if (useForegroundBackdrop) foregroundLayer else (backdropLayer ?: foregroundLayer)
    val hostState = LocalLiquidHostState.current
    val casterRegistry = LocalMosaicCasterRegistry.current
    val casterKey = remember { Any() }

    DisposableEffect(theme.isMosaic, useForegroundBackdrop, casterRegistry) {
        if (useForegroundBackdrop) {
            casterRegistry.remove(casterKey)
        }
        onDispose { casterRegistry.remove(casterKey) }
    }

    val boundsHolder = remember { LiquidBoundsHolder() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bounceModifier = Modifier.liquidSpringPress(
        interactionSource = interactionSource,
        pressedScale = if (onClick != null) 0.955f else 0.992f,
        hoveredScale = if (onClick != null) 1.022f else 1.010f,
        jellyState = jellyState
    )

    val dynamicRefract by animateFloatAsState(
        targetValue = when {
            isPressed -> refractStrength * 1.48f
            isHovered -> refractStrength * 1.2f
            else -> refractStrength
        },
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 240f),
        label = "GlassRefractPulse"
    )
    val dynamicLensZoom by animateFloatAsState(
        targetValue = if (isPressed) lensZoom * 1.55f else if (isHovered) lensZoom * 1.18f else lensZoom,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 240f),
        label = "GlassZoomSwell"
    )

    val borderAlphaBoost by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.32f
            isHovered -> 1.2f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.5f),
        label = "GlassBorderGlow"
    )

    val (lx, ly) = SolarLocationEngine.angleDegToUnitVector(lightAngleDeg)

    val borderStroke = when {
        theme.isMosaic && resolvedMosaicTint != null -> {
            val lightHighlight = solarState.sunColor.copy(alpha = if (solarState.isNight) 0.78f else 0.98f)
            BorderStroke(
                width = 1.35.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        lightHighlight,
                        resolvedMosaicTint.copy(alpha = if (solarState.isNight) 0.68f else 0.60f),
                        if (solarState.isNight) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.55f),
                        resolvedMosaicTint.copy(alpha = if (solarState.isNight) 0.45f else 0.38f)
                    ),
                    start = Offset((0.5f + lx * 0.5f) * 420f, (0.5f + ly * 0.5f) * 260f),
                    end = Offset((0.5f - lx * 0.5f) * 420f, (0.5f - ly * 0.5f) * 260f)
                )
            )
        }
        theme.isGlass -> BorderStroke(
            width = 1.15.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    if (theme.isDark) Color(0xFFE5EEFA).copy(alpha = (0.58f * borderAlphaBoost).coerceAtMost(1f))
                    else Color.White.copy(alpha = 0.96f),
                    if (theme.isDark) theme.accentSecondary.copy(alpha = (0.32f * borderAlphaBoost).coerceAtMost(1f))
                    else theme.accentColor.copy(alpha = 0.34f),
                    if (theme.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.42f),
                    if (theme.isDark) theme.accentColor.copy(alpha = (0.40f * borderAlphaBoost).coerceAtMost(1f))
                    else theme.borderColor.copy(alpha = 0.46f)
                )
            )
        )
        theme.cornerRadius == 0.dp -> BorderStroke(1.5.dp, theme.borderColor)
        else -> BorderStroke(1.dp, theme.borderColor)
    }

    val useRealBackdropLens = theme.isGlass && targetGlassLayer != null

    val tintOverlayColor by animateColorAsState(
        targetValue = if (theme.isGlass) {
            if (theme.isMosaic && resolvedMosaicTint != null) {
                if (solarState.isNight) {
                    val base = Color(0xFF111829)
                    Color(
                        red = base.red * 0.66f + resolvedMosaicTint.red * 0.34f,
                        green = base.green * 0.66f + resolvedMosaicTint.green * 0.34f,
                        blue = base.blue * 0.66f + resolvedMosaicTint.blue * 0.34f,
                        alpha = if (useForegroundBackdrop) 0.46f else if (useRealBackdropLens) 0.50f else 0.72f
                    )
                } else {
                    val base = Color.White
                    Color(
                        red = base.red * 0.74f + resolvedMosaicTint.red * 0.26f,
                        green = base.green * 0.74f + resolvedMosaicTint.green * 0.26f,
                        blue = base.blue * 0.74f + resolvedMosaicTint.blue * 0.26f,
                        alpha = if (useForegroundBackdrop) 0.38f else if (useRealBackdropLens) 0.46f else 0.68f
                    )
                }
            } else {
                val baseAlpha = when {
                    useForegroundBackdrop -> if (theme.isDark) 0.26f else 0.34f
                    useRealBackdropLens -> when {
                        theme.id == "LIQUID_BRUTALIST_NOIR" -> 0.44f
                        theme.isDark -> 0.38f
                        else -> 0.52f
                    }
                    else -> when {
                        theme.id == "LIQUID_BRUTALIST_NOIR" -> 0.64f
                        theme.isDark -> 0.56f
                        else -> 0.74f
                    }
                }
                val delta = when {
                    isPressed -> -0.05f
                    isHovered -> -0.02f
                    else -> 0f
                }
                when {
                    theme.id == "LIQUID_BRUTALIST_NOIR" -> Color(0xFF0D0F14).copy(alpha = (baseAlpha + delta).coerceIn(0.18f, 0.85f))
                    theme.isDark -> Color(0xFF0C1428).copy(alpha = (baseAlpha + delta).coerceIn(0.14f, 0.82f))
                    else -> Color(0xFFFFFFFF).copy(alpha = (baseAlpha + delta).coerceIn(0.18f, 0.88f))
                }
            }
        } else {
            theme.paperVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "GlassTintAlpha"
    )

    val refractionShader = remember { safeCreateRuntimeShader(LIQUID_GLASS_LENS_AGSL) }

    Surface(
        modifier = modifier
            .then(bounceModifier)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                boundsHolder.update(b)
                // Only body-level glass elements cast reflections onto the backdrop behind cards;
                // foreground floating overlays must NEVER bleed reflections into cards underneath them.
                if (theme.isMosaic && !useForegroundBackdrop && resolvedMosaicTint != null) {
                    casterRegistry.update(
                        key = casterKey,
                        boundsInRoot = b,
                        color = resolvedMosaicTint,
                        elevation = 1.0f
                    )
                }
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = if (theme.isGlass) Color.Transparent else tintOverlayColor,
        border = borderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (theme.isGlass) {
                if (targetGlassLayer != null) {
                    val effectiveBlur = if (useForegroundBackdrop) {
                        blurRadius.coerceIn(7f, 13f)
                    } else {
                        blurRadius.coerceIn(6f, 11f)
                    }
                    val glassModifier = Modifier
                        .matchParentSize()
                        .onGloballyPositioned { coords ->
                            boundsHolder.update(coords.boundsInRoot())
                        }
                        .let { baseMod ->
                            if (theme.isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refractionShader != null) {
                                baseMod.graphicsLayer {
                                    val w = size.width
                                    val h = size.height
                                    if (w > 1f && h > 1f) {
                                        try {
                                            refractionShader.setFloatUniform("size", w, h)
                                            refractionShader.setFloatUniform("cornerRadius", cornerRadiusPx)
                                            refractionShader.setFloatUniform("time", liquidTimeState.value)
                                            refractionShader.setFloatUniform("refractStrength", dynamicRefract)
                                            refractionShader.setFloatUniform("lensZoom", dynamicLensZoom)
                                            refractionShader.setFloatUniform("isDark", if (theme.isDark) 1f else 0f)
                                            val blurEffect = RenderEffect.createBlurEffect(effectiveBlur, effectiveBlur, Shader.TileMode.CLAMP)
                                            val refractEffect = RenderEffect.createRuntimeShaderEffect(refractionShader, "composable")
                                            renderEffect = RenderEffect.createChainEffect(refractEffect, blurEffect).asComposeRenderEffect()
                                        } catch (_: Throwable) {
                                            renderEffect = null
                                        }
                                    }
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                baseMod.graphicsLayer {
                                    renderEffect = RenderEffect.createBlurEffect(effectiveBlur, effectiveBlur, Shader.TileMode.CLAMP).asComposeRenderEffect()
                                }
                            } else {
                                baseMod
                            }
                        }

                    Box(modifier = glassModifier) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val b = boundsHolder.boundsInRoot
                            val hostOrigin = hostState.origin
                            if (theme.isMosaic) casterRegistry.version
                            val dx = b.left - hostOrigin.x
                            val dy = b.top - hostOrigin.y
                            try {
                                translate(left = -dx, top = -dy) {
                                    drawLayer(targetGlassLayer)
                                }
                            } catch (_: Throwable) {
                                drawRect(color = theme.paperColor)
                            }
                        }
                    }
                } else {
                    // Fallback frosted glass sheen when rendered outside LiquidGlassStage (e.g. inside modal sheets)
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawBehind {
                                if (theme.isMosaic && resolvedMosaicTint != null) {
                                    val startPt = Offset(size.width * (0.5f + lx * 0.5f), size.height * (0.5f + ly * 0.5f))
                                    val endPt = Offset(size.width * (0.5f - lx * 0.5f), size.height * (0.5f - ly * 0.5f))
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                solarState.sunColor.copy(alpha = if (solarState.isNight) 0.22f else 0.42f),
                                                resolvedMosaicTint.copy(alpha = if (solarState.isNight) 0.18f else 0.16f),
                                                Color.Transparent
                                            ),
                                            start = startPt,
                                            end = endPt
                                        )
                                    )
                                } else {
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                if (theme.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.38f),
                                                theme.accentColor.copy(alpha = if (theme.isDark) 0.06f else 0.08f),
                                                if (theme.isDark) Color.Black.copy(alpha = 0.14f) else theme.accentSecondary.copy(alpha = 0.06f)
                                            )
                                        )
                                    )
                                }
                            }
                    )
                }

                // Frosted glass tint veil
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(tintOverlayColor)
                )

                // Top specular glass highlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.8.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    if (theme.isMosaic) solarState.sunColor.copy(alpha = if (solarState.isNight) 0.68f else 0.94f)
                                    else if (theme.isDark) Color(0xFFE5EEFA).copy(alpha = 0.78f) else Color.White,
                                    (resolvedMosaicTint ?: theme.accentColor).copy(alpha = if (theme.isDark) 0.45f else 0.36f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

/**
 * Floating squircle Liquid Glass / Pure Glass button that blurs/refracts content passing behind it.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    tintColor: Color? = null,
    useForegroundBackdrop: Boolean = true,
    mosaicSlot: Int? = null,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val solarState = LocalSolarLightState.current
    val lightAngleDeg = LocalMosaicLightAngleDeg.current
    val autoSlot = remember { MosaicSlotSequencer.next() }
    val resolvedMosaicTint = mosaicTileTintForSlot(theme, mosaicSlot ?: autoSlot)

    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 1.0f
        )
    }
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { effectiveRadius.toPx() }
    val liquidTimeState = LocalLiquidTimeState.current
    val backdropLayer = LocalBackdropGlassLayer.current
    val foregroundLayer = LocalForegroundGlassLayer.current
    val targetGlassLayer = if (useForegroundBackdrop) foregroundLayer else (backdropLayer ?: foregroundLayer)
    val hostState = LocalLiquidHostState.current
    val casterRegistry = LocalMosaicCasterRegistry.current
    val casterKey = remember { Any() }

    DisposableEffect(theme.isMosaic, useForegroundBackdrop, casterRegistry) {
        if (useForegroundBackdrop) {
            casterRegistry.remove(casterKey)
        }
        onDispose { casterRegistry.remove(casterKey) }
    }

    val boundsHolder = remember { LiquidBoundsHolder() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bounceModifier = if (enabled) {
        Modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.89f,
            hoveredScale = 1.06f,
            jellyState = jellyState
        )
    } else Modifier

    val refractionShader = remember { safeCreateRuntimeShader(LIQUID_GLASS_LENS_AGSL) }
    val dynamicRefract by animateFloatAsState(
        targetValue = if (isPressed) 46f else if (isHovered) 36f else 28f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 240f),
        label = "ButtonRefract"
    )
    val dynamicLensZoom by animateFloatAsState(
        targetValue = if (isPressed) 0.125f else if (isHovered) 0.095f else 0.08f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 240f),
        label = "ButtonZoomSwell"
    )

    val effectiveTint = when {
        theme.isMosaic && resolvedMosaicTint != null -> {
            resolvedMosaicTint.copy(alpha = if (solarState.isNight) 0.42f else 0.30f)
        }
        tintColor != null -> tintColor
        theme.isDark -> Color(0xFF0E1422).copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.50f)
    }

    val (lx, ly) = SolarLocationEngine.angleDegToUnitVector(lightAngleDeg)
    val borderBrush = if (theme.isMosaic && resolvedMosaicTint != null) {
        Brush.linearGradient(
            colors = listOf(
                solarState.sunColor.copy(alpha = if (solarState.isNight) 0.80f else 0.98f),
                resolvedMosaicTint.copy(alpha = 0.74f),
                Color.White.copy(alpha = if (solarState.isNight) 0.25f else 0.7f)
            ),
            start = Offset((0.5f + lx * 0.5f) * 200f, (0.5f + ly * 0.5f) * 100f),
            end = Offset((0.5f - lx * 0.5f) * 200f, (0.5f - ly * 0.5f) * 100f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (theme.isDark) 0.72f else 0.98f),
                theme.accentColor.copy(alpha = 0.45f),
                theme.accentSecondary.copy(alpha = 0.32f),
                Color.White.copy(alpha = if (theme.isDark) 0.35f else 0.7f)
            )
        )
    }

    Surface(
        modifier = modifier
            .then(bounceModifier)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                boundsHolder.update(b)
                if (theme.isMosaic && !useForegroundBackdrop && resolvedMosaicTint != null) {
                    casterRegistry.update(
                        key = casterKey,
                        boundsInRoot = b,
                        color = resolvedMosaicTint,
                        elevation = 1.15f
                    )
                }
            }
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(width = 1.25.dp, brush = borderBrush),
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (theme.isGlass && targetGlassLayer != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .onGloballyPositioned { coords ->
                            boundsHolder.update(coords.boundsInRoot())
                        }
                        .let { baseMod ->
                            if (theme.isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refractionShader != null) {
                                baseMod.graphicsLayer {
                                    val w = size.width
                                    val h = size.height
                                    if (w > 1f && h > 1f) {
                                        try {
                                            refractionShader.setFloatUniform("size", w, h)
                                            refractionShader.setFloatUniform("cornerRadius", cornerRadiusPx)
                                            refractionShader.setFloatUniform("time", liquidTimeState.value)
                                            refractionShader.setFloatUniform("refractStrength", dynamicRefract)
                                            refractionShader.setFloatUniform("lensZoom", dynamicLensZoom)
                                            refractionShader.setFloatUniform("isDark", if (theme.isDark) 1f else 0f)
                                            val blur = RenderEffect.createBlurEffect(9f, 9f, Shader.TileMode.CLAMP)
                                            val refract = RenderEffect.createRuntimeShaderEffect(refractionShader, "composable")
                                            renderEffect = RenderEffect.createChainEffect(refract, blur).asComposeRenderEffect()
                                        } catch (_: Throwable) {
                                            renderEffect = null
                                        }
                                    }
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                baseMod.graphicsLayer {
                                    renderEffect = RenderEffect.createBlurEffect(10f, 10f, Shader.TileMode.CLAMP).asComposeRenderEffect()
                                }
                            } else baseMod
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val b = boundsHolder.boundsInRoot
                        val hostOrigin = hostState.origin
                        if (theme.isMosaic) casterRegistry.version
                        val dx = b.left - hostOrigin.x
                        val dy = b.top - hostOrigin.y
                        try {
                            translate(left = -dx, top = -dy) {
                                drawLayer(targetGlassLayer)
                            }
                        } catch (_: Throwable) {
                            drawRect(color = theme.accentColor.copy(alpha = 0.25f))
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(effectiveTint)
            )

            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

/**
 * Bouncy squircle icon button with hover swell, 3D tilt, and liquid jelly press rebound.
 */
@Composable
fun LiquidIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    containerColor: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 0.95f
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val hoverBg by animateColorAsState(
        targetValue = when {
            isPressed -> theme.accentColor.copy(alpha = 0.22f)
            isHovered -> theme.accentColor.copy(alpha = 0.13f)
            else -> containerColor
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "LiquidIconHoverBg"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.85f,
                hoveredScale = 1.09f,
                jellyState = jellyState
            )
            .clip(shape)
            .background(hoverBg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun GlassPillChip(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    useForegroundBackdrop: Boolean = false,
    mosaicSlot: Int? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val solarState = LocalSolarLightState.current
    val autoSlot = remember { MosaicSlotSequencer.next() }
    val resolvedMosaicTint = mosaicTileTintForSlot(theme, mosaicSlot ?: autoSlot)

    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 1.0f
        )
    }
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { effectiveRadius.toPx() }
    val liquidTimeState = LocalLiquidTimeState.current
    val backdropLayer = LocalBackdropGlassLayer.current
    val foregroundLayer = LocalForegroundGlassLayer.current
    val targetGlassLayer = if (useForegroundBackdrop) foregroundLayer else (backdropLayer ?: foregroundLayer)
    val hostState = LocalLiquidHostState.current
    val casterRegistry = LocalMosaicCasterRegistry.current
    val casterKey = remember { Any() }

    DisposableEffect(theme.isMosaic, useForegroundBackdrop, casterRegistry) {
        if (useForegroundBackdrop) {
            casterRegistry.remove(casterKey)
        }
        onDispose { casterRegistry.remove(casterKey) }
    }

    val boundsHolder = remember { LiquidBoundsHolder() }
    val refractionShader = remember { safeCreateRuntimeShader(LIQUID_GLASS_LENS_AGSL) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressModifier = if (onClick != null && enabled) {
        Modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.89f,
            hoveredScale = 1.055f,
            jellyState = jellyState
        )
    } else {
        Modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.96f,
            hoveredScale = 1.03f,
            jellyState = jellyState
        )
    }

    val useRealChipGlass = theme.isGlass && targetGlassLayer != null

    val chipBgColor = when {
        theme.isMosaic && resolvedMosaicTint != null -> {
            if (solarState.isNight) {
                resolvedMosaicTint.copy(alpha = if (enabled) (if (useRealChipGlass) 0.30f else 0.36f) else 0.18f)
            } else {
                resolvedMosaicTint.copy(alpha = if (enabled) (if (useRealChipGlass) 0.22f else 0.26f) else 0.12f)
            }
        }
        theme.isGlass && useRealChipGlass -> {
            if (theme.isDark) Color(0xFF141C2E).copy(alpha = if (enabled) 0.42f else 0.25f)
            else Color.White.copy(alpha = if (enabled) 0.48f else 0.32f)
        }
        theme.isDark -> Color(0xFF141C2E).copy(alpha = if (enabled) 0.68f else 0.35f)
        else -> Color.White.copy(alpha = if (enabled) 0.82f else 0.45f)
    }

    Surface(
        modifier = modifier
            .then(pressModifier)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                boundsHolder.update(b)
                if (theme.isMosaic && !useForegroundBackdrop && resolvedMosaicTint != null) {
                    casterRegistry.update(
                        key = casterKey,
                        boundsInRoot = b,
                        color = resolvedMosaicTint,
                        elevation = 1.0f
                    )
                }
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick
                    )
                } else Modifier
            ),
        shape = shape,
        color = if (useRealChipGlass) Color.Transparent else chipBgColor,
        border = BorderStroke(
            1.1.dp,
            when {
                theme.isMosaic && resolvedMosaicTint != null -> Brush.linearGradient(
                    listOf(
                        solarState.sunColor.copy(alpha = if (solarState.isNight) 0.68f else 0.94f),
                        resolvedMosaicTint.copy(alpha = 0.68f)
                    )
                )
                theme.isGlass -> Brush.linearGradient(
                    listOf(
                        if (theme.isDark) Color.White.copy(alpha = if (enabled) 0.54f else 0.22f) else Color.White,
                        if (theme.isDark) theme.accentColor.copy(alpha = if (enabled) 0.42f else 0.18f) else theme.borderColor.copy(alpha = 0.55f)
                    )
                )
                else -> Brush.linearGradient(listOf(theme.borderColor, theme.borderColor))
            }
        ),
        tonalElevation = if (theme.isGlass || theme.isMosaic) 0.dp else 4.dp
    ) {
        Box {
            if (theme.isGlass && targetGlassLayer != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .onGloballyPositioned { coords ->
                            boundsHolder.update(coords.boundsInRoot())
                        }
                        .let { baseMod ->
                            if (theme.isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refractionShader != null) {
                                baseMod.graphicsLayer {
                                    val w = size.width
                                    val h = size.height
                                    if (w > 1f && h > 1f) {
                                        try {
                                            refractionShader.setFloatUniform("size", w, h)
                                            refractionShader.setFloatUniform("cornerRadius", cornerRadiusPx)
                                            refractionShader.setFloatUniform("time", liquidTimeState.value)
                                            refractionShader.setFloatUniform("refractStrength", 20f)
                                            refractionShader.setFloatUniform("lensZoom", 0.05f)
                                            refractionShader.setFloatUniform("isDark", if (theme.isDark) 1f else 0f)
                                            val blur = RenderEffect.createBlurEffect(8f, 8f, Shader.TileMode.CLAMP)
                                            val refract = RenderEffect.createRuntimeShaderEffect(refractionShader, "composable")
                                            renderEffect = RenderEffect.createChainEffect(refract, blur).asComposeRenderEffect()
                                        } catch (_: Throwable) {
                                            renderEffect = null
                                        }
                                    }
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                baseMod.graphicsLayer {
                                    renderEffect = RenderEffect.createBlurEffect(8f, 8f, Shader.TileMode.CLAMP).asComposeRenderEffect()
                                }
                            } else baseMod
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val b = boundsHolder.boundsInRoot
                        val hostOrigin = hostState.origin
                        if (theme.isMosaic) casterRegistry.version
                        val dx = b.left - hostOrigin.x
                        val dy = b.top - hostOrigin.y
                        try {
                            translate(left = -dx, top = -dy) {
                                drawLayer(targetGlassLayer)
                            }
                        } catch (_: Throwable) {
                            drawRect(color = chipBgColor)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(chipBgColor)
                )
            }
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp,
    containerColor: Color? = null,
    contentColor: Color? = null,
    mosaicSlot: Int? = null,
    contentPadding: PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val autoSlot = remember { MosaicSlotSequencer.next() }
    val resolvedMosaicTint = mosaicTileTintForSlot(theme, mosaicSlot ?: autoSlot)

    val interactionSource = remember { MutableInteractionSource() }
    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 0.95f
        )
    }

    val resolvedContainer = containerColor ?: (resolvedMosaicTint ?: theme.accentColor)
    val resolvedContent = contentColor ?: when {
        resolvedMosaicTint != null -> Color.White
        theme.isDark -> Color(0xFF050A14)
        else -> Color.White
    }

    androidx.compose.material3.Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        interactionSource = interactionSource,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = resolvedContainer,
            contentColor = resolvedContent
        ),
        contentPadding = contentPadding,
        modifier = modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.90f,
            hoveredScale = 1.055f,
            jellyState = jellyState
        ),
        content = content
    )
}

@Composable
fun LiquidOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp,
    borderColor: Color? = null,
    contentPadding: PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 0.90f
        )
    }

    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        interactionSource = interactionSource,
        border = BorderStroke(1.dp, borderColor ?: theme.accentColor.copy(alpha = 0.5f)),
        contentPadding = contentPadding,
        modifier = modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.91f,
            hoveredScale = 1.045f,
            jellyState = jellyState
        ),
        content = content
    )
}

@Composable
fun LiquidTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 14.dp,
    contentColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalOffgridTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val effectiveRadius = if (theme.cornerRadius == 0.dp) 0.dp else cornerRadius
    val isBrutalistRigid = !theme.isGlass && theme.cornerRadius == 0.dp
    val jellyState = rememberJellyMorphState()
    val shape = remember(effectiveRadius, jellyState, isBrutalistRigid) {
        LiquidJellyShape(
            cornerRadius = effectiveRadius,
            jellyState = jellyState,
            isRigid = isBrutalistRigid,
            morphIntensity = 0.85f
        )
    }

    androidx.compose.material3.TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        interactionSource = interactionSource,
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
            contentColor = contentColor ?: theme.accentColor
        ),
        modifier = modifier.liquidSpringPress(
            interactionSource = interactionSource,
            pressedScale = 0.90f,
            hoveredScale = 1.05f,
            jellyState = jellyState
        ),
        content = content
    )
}
