package app.xenon.android.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class XenonPalette(
    val bgApp: Color,
    val bgRail: Color,
    val bgPanel: Color,
    val bgHeader: Color,
    val bgInput: Color,
    val bgHover: Color,
    val bgActive: Color,
    val bgChat: Color,
    val bubbleOut: Color,
    val bubbleIn: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentHover: Color,
    val danger: Color,
    val checkColor: Color,
    val dateChipBg: Color,
    val chatPattern: Color,
    val msgMeta: Color,
    val msgMetaOut: Color,
    val tickRead: Color,
    val tickDefault: Color,
    val bubbleShadow: Color,
    val headerDivider: Color,
    val quoteBg: Color,
    val isDark: Boolean
)

val DarkXenonPalette = XenonPalette(
    bgApp = Color(0xFF0B141A),
    bgRail = Color(0xFF0B141A),
    bgPanel = Color(0xFF0B141A),
    bgHeader = Color(0xFF0B141A),
    bgInput = Color(0xFF202C33),
    bgHover = Color(0xFF182229),
    bgActive = Color(0xFF202C33),
    bgChat = Color(0xFF0B141A),
    bubbleOut = Color(0xFF005C4B),
    bubbleIn = Color(0xFF202C33),
    border = Color(0xFF1F2C33),
    textPrimary = Color(0xFFE9EDEF),
    textSecondary = Color(0xFFAEBAC1),
    textMuted = Color(0xFF8696A0),
    accent = Color(0xFF21C063),
    accentHover = Color(0xFF1DA857),
    danger = Color(0xFFF15C6D),
    checkColor = Color(0xFF53BDEB),
    dateChipBg = Color(0xFF182229),
    chatPattern = Color(0x0EFFFFFF),
    msgMeta = Color(0x99E9EDEF),
    msgMetaOut = Color(0xB3E9EDEF),
    tickRead = Color(0xFF53BDEB),
    tickDefault = Color(0xB0AEBAC1),
    bubbleShadow = Color(0x38000000),
    headerDivider = Color(0xFF1B272E),
    quoteBg = Color(0x36000000),
    isDark = true
)

val LightXenonPalette = XenonPalette(
    bgApp = Color(0xFFFFFFFF),
    bgRail = Color(0xFFFFFFFF),
    bgPanel = Color(0xFFFFFFFF),
    bgHeader = Color(0xFFFFFFFF),
    bgInput = Color(0xFFF0F2F5),
    bgHover = Color(0xFFF5F6F6),
    bgActive = Color(0xFFE9EDEF),
    bgChat = Color(0xFFEFEAE2),
    bubbleOut = Color(0xFFD9FDD3),
    bubbleIn = Color(0xFFFFFFFF),
    border = Color(0xFFE6EAEE),
    textPrimary = Color(0xFF111B21),
    textSecondary = Color(0xFF3B4A54),
    textMuted = Color(0xFF667781),
    accent = Color(0xFF1DAB61),
    accentHover = Color(0xFF168E50),
    danger = Color(0xFFEA0038),
    checkColor = Color(0xFF34B7F1),
    dateChipBg = Color(0xF5FFFFFF),
    chatPattern = Color(0x11111B21),
    msgMeta = Color(0x99111B21),
    msgMetaOut = Color(0x99111B21),
    tickRead = Color(0xFF34B7F1),
    tickDefault = Color(0xFF667781),
    bubbleShadow = Color(0x18000000),
    headerDivider = Color(0xFFEAECEF),
    quoteBg = Color(0x10111B21),
    isDark = false
)

val LocalXenonColors = staticCompositionLocalOf { DarkXenonPalette }

@Composable
fun XenonTheme(
    darkTheme: Boolean,
    bubbleTheme: app.xenon.android.data.BubbleTheme = app.xenon.android.data.BubbleTheme.WHATSAPP,
    content: @Composable () -> Unit
) {
    val basePalette = if (darkTheme) DarkXenonPalette else LightXenonPalette
    val palette = basePalette.copy(
        bubbleOut = Color(if (darkTheme) bubbleTheme.darkOut else bubbleTheme.lightOut),
        accent = Color(if (darkTheme) bubbleTheme.darkAccent else bubbleTheme.lightAccent),
        accentHover = Color(if (darkTheme) bubbleTheme.darkAccent else bubbleTheme.lightAccent).copy(alpha = 0.85f)
    )
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.checkColor,
            background = palette.bgApp,
            surface = palette.bgHeader,
            surfaceVariant = palette.bgInput,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.danger,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.checkColor,
            background = palette.bgApp,
            surface = palette.bgHeader,
            surfaceVariant = palette.bgInput,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.danger,
            outline = palette.border
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            if (android.os.Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.statusBarColor = palette.bgHeader.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = palette.bgPanel.toArgb()
            }
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !darkTheme
            ctrl.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalXenonColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
