package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Unslop Graphite Dark Palette
val DarkBg = Color(0xFF0B0C0E)
val DarkBg1 = Color(0xFF121417)
val DarkBg2 = Color(0xFF181B20)
val DarkBg3 = Color(0xFF1F2329)
val DarkText = Color(0xFFF4F5F7)
val DarkTextDim = Color(0xFFD4D7DD)
val DarkTextMute = Color(0xFF9499A3)
val DarkTextFaint = Color(0xFF636872)
val DarkCardBorder = Color(0x14FFFFFF)
val DarkLine = Color(0x10FFFFFF)
val DarkLine2 = Color(0x1AFFFFFF)
val DarkGlass = Color(0xFF121417)
val DarkInputBg = Color(0xFF15181C)

// Unslop Neutral Light Palette
val LightBg = Color(0xFFF7F8FA)
val LightBg1 = Color(0xFFFFFFFF)
val LightBg2 = Color(0xFFEEF0F4)
val LightBg3 = Color(0xFFE3E6EC)
val LightText = Color(0xFF0E1014)
val LightTextDim = Color(0xFF343841)
val LightTextMute = Color(0xFF646A75)
val LightTextFaint = Color(0xFF949AA6)
val LightCardBorder = Color(0x14000000)
val LightLine = Color(0x10000000)
val LightLine2 = Color(0x1A000000)
val LightGlass = Color(0xFFFFFFFF)
val LightInputBg = Color(0xFFF1F3F6)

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
