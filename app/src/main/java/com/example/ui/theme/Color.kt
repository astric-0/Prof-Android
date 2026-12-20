package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Persona accents matching astric-0/prof
val AccentDev = Color(0xFFD97706)   // Amber
val AccentPhil = Color(0xFF7C3AED)  // Violet
val AccentRic = Color(0xFFE11D48)   // Rose

// Warm Light palette (exact match to style.css :root)
val LightBgApp = Color(0xFFF7F4EE)
val LightBgSidebar = Color(0xFFEFEAE0)
val LightBgCard = Color(0xFFFFFFFF)
val LightBgMuted = Color(0xFFE6DFD2)
val LightTextMain = Color(0xFF1F2937)
val LightTextMuted = Color(0xFF6B7280)
val LightBorderMain = Color(0xFFDDD5C5)

// Slate Dark palette (exact match to style.css .dark)
val DarkBgApp = Color(0xFF0F172A)
val DarkBgSidebar = Color(0xFF111827)
val DarkBgCard = Color(0xFF1E293B)
val DarkBgMuted = Color(0xFF273449)
val DarkTextMain = Color(0xFFE2E8F0)
val DarkTextMuted = Color(0xFF94A3B8)
val DarkBorderMain = Color(0xFF334155)

// Pure Black OLED palette (exact match to style.css .black)
val BlackBgApp = Color(0xFF000000)
val BlackBgSidebar = Color(0xFF070707)
val BlackBgCard = Color(0xFF0E0E0E)
val BlackBgMuted = Color(0xFF18181B)
val BlackTextMain = Color(0xFFEDEDED)
val BlackTextMuted = Color(0xFF71717A)
val BlackBorderMain = Color(0xFF222226)

// Shared semantic tones
val CodeBlockBg = Color(0xFF080C14)
val CodeBlockText = Color(0xFFE2E8F0)
val StatusEasy = Color(0xFF10B981)
val StatusGood = Color(0xFF3B82F6)
val StatusAgain = Color(0xFFEF4444)
val WarningAmber = Color(0xFFF59E0B)

fun parseProfAccent(hex: String?): Color {
    if (hex.isNullOrBlank()) return AccentDev
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> AccentDev
        }
    } catch (_: Exception) {
        AccentDev
    }
}
