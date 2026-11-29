package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// LUMEN OLED Dark Palette
val DarkBg = Color(0xFF000000)
val DarkBg1 = Color(0xFF080808)
val DarkBg2 = Color(0xFF0A0A0A)
val DarkBg3 = Color(0xFF111114)
val DarkText = Color(0xFFFFFFFF)
val DarkTextDim = Color(0xFFE4E4E7)
val DarkTextMute = Color(0xFFA1A1AA)
val DarkTextFaint = Color(0xFF71717A)
val DarkCardBorder = Color(0x14FFFFFF)
val DarkLine = Color(0x10FFFFFF)
val DarkLine2 = Color(0x1FFFFFFF)
val DarkGlass = Color(0x0AFFFFFF)
val DarkInputBg = Color(0x0DFFFFFF)

// LUMEN Light Palette
val LightBg = Color(0xFFF5F6FA)
val LightBg1 = Color(0xFFFFFFFF)
val LightBg2 = Color(0xFFEDEEF4)
val LightBg3 = Color(0xFFE2E4EE)
val LightText = Color(0xFF0A0B0E)
val LightTextDim = Color(0xFF374151)
val LightTextMute = Color(0xFF6B7280)
val LightTextFaint = Color(0xFF9CA3AF)
val LightCardBorder = Color(0x17000000)
val LightLine = Color(0x12000000)
val LightLine2 = Color(0x1E000000)
val LightGlass = Color(0xD1FFFFFF)
val LightInputBg = Color(0x08000000)

// Brand & Semantic Accents
val EmeraldDark = Color(0xFF10B981)
val EmeraldLight = Color(0xFF059669)
val IndigoAccent = Color(0xFF6366F1)
val IndigoSoft = Color(0xFF818CF8)
val RedAlert = Color(0xFFEF4444)
val RedSoft = Color(0xFFF87171)
val AmberWarn = Color(0xFFF59E0B)
val AmberSoft = Color(0xFFFBBF24)

fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return null
    return try {
        val rgb = clean.toLong(16)
        Color(0xFF000000L or rgb)
    } catch (_: Exception) {
        null
    }
}
