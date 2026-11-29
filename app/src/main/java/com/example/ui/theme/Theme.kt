package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class LumenColors(
    val isDark: Boolean,
    val bg: Color,
    val bg1: Color,
    val bg2: Color,
    val bg3: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentGlow: Color,
    val text: Color,
    val textDim: Color,
    val textMute: Color,
    val textFaint: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val line: Color,
    val line2: Color,
    val glass: Color,
    val inputBg: Color,
    val codeBg: Color,
    val danger: Color,
    val warning: Color,
    val info: Color
)

val LocalLumenColors = staticCompositionLocalOf {
    LumenColors(
        isDark = true,
        bg = DarkBg,
        bg1 = DarkBg1,
        bg2 = DarkBg2,
        bg3 = DarkBg3,
        accent = EmeraldDark,
        accentSoft = EmeraldDark.copy(alpha = 0.12f),
        accentGlow = EmeraldDark.copy(alpha = 0.45f),
        text = DarkText,
        textDim = DarkTextDim,
        textMute = DarkTextMute,
        textFaint = DarkTextFaint,
        cardBg = DarkBg1,
        cardBorder = DarkCardBorder,
        line = DarkLine,
        line2 = DarkLine2,
        glass = DarkGlass,
        inputBg = DarkInputBg,
        codeBg = Color(0x99000000),
        danger = RedSoft,
        warning = AmberSoft,
        info = IndigoSoft
    )
}

private val LumenShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun PanelBazaarTheme(
    darkTheme: Boolean = true,
    accentHexOverride: String? = null,
    content: @Composable () -> Unit
) {
    val defaultAccent = if (darkTheme) EmeraldDark else EmeraldLight
    val accent = parseHexColorOrNull(accentHexOverride) ?: defaultAccent

    val lumenColors = if (darkTheme) {
        LumenColors(
            isDark = true,
            bg = DarkBg,
            bg1 = DarkBg1,
            bg2 = DarkBg2,
            bg3 = DarkBg3,
            accent = accent,
            accentSoft = accent.copy(alpha = 0.13f),
            accentGlow = accent.copy(alpha = 0.42f),
            text = DarkText,
            textDim = DarkTextDim,
            textMute = DarkTextMute,
            textFaint = DarkTextFaint,
            cardBg = DarkBg1,
            cardBorder = DarkCardBorder,
            line = DarkLine,
            line2 = DarkLine2,
            glass = DarkGlass,
            inputBg = DarkInputBg,
            codeBg = Color(0x99000000),
            danger = RedSoft,
            warning = AmberSoft,
            info = IndigoSoft
        )
    } else {
        LumenColors(
            isDark = false,
            bg = LightBg,
            bg1 = LightBg1,
            bg2 = LightBg2,
            bg3 = LightBg3,
            accent = accent,
            accentSoft = accent.copy(alpha = 0.10f),
            accentGlow = accent.copy(alpha = 0.30f),
            text = LightText,
            textDim = LightTextDim,
            textMute = LightTextMute,
            textFaint = LightTextFaint,
            cardBg = LightBg1,
            cardBorder = LightCardBorder,
            line = LightLine,
            line2 = LightLine2,
            glass = LightGlass,
            inputBg = LightInputBg,
            codeBg = Color(0x0A000000),
            danger = RedAlert,
            warning = AmberWarn,
            info = IndigoAccent
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            primaryContainer = accent.copy(alpha = 0.16f),
            onPrimaryContainer = accent,
            secondary = IndigoSoft,
            onSecondary = Color.White,
            background = DarkBg,
            onBackground = DarkText,
            surface = DarkBg1,
            onSurface = DarkText,
            surfaceVariant = DarkBg3,
            onSurfaceVariant = DarkTextMute,
            outline = DarkLine2,
            error = RedSoft,
            onError = Color.Black
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.12f),
            onPrimaryContainer = accent,
            secondary = IndigoAccent,
            onSecondary = Color.White,
            background = LightBg,
            onBackground = LightText,
            surface = LightBg1,
            onSurface = LightText,
            surfaceVariant = LightBg2,
            onSurfaceVariant = LightTextMute,
            outline = LightLine2,
            error = RedAlert,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalLumenColors provides lumenColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LumenShapes,
            content = content
        )
    }
}
