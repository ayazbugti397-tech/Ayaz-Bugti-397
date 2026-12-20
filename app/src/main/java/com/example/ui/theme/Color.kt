package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Pure Black Theme Palette
val CyberBlack = Color(0xFF050505)
val CyberSurface = Color(0xFF0E0E11)
val CyberSurfaceVariant = Color(0xFF15151A)
val CyberBorder = Color(0xFF26262E)
val CyberCardBorder = Color(0xFF26262E)

val NeonCyan = Color(0xFF29B6F6)
val ElectricBlue = Color(0xFF1E88E5)
val NeonPurple = Color(0xFF8B5CF6)
val NeonPink = Color(0xFFFF3B30)
val OnlineGreen = Color(0xFF10B981)
val OfflineAmber = Color(0xFFF59E0B)

val TextPrimaryDark = Color(0xFFF5F5F7)
val TextSecondaryDark = Color(0xFF9CA3AF)
val TextMutedDark = Color(0xFF70707A)

// Clean Light Theme Palette
val LightBg = Color(0xFFF4F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEEF2F7)
val LightPrimary = Color(0xFF1E88E5)
val LightSecondary = Color(0xFF29B6F6)
val LightBorder = Color(0xFFE5E7EB)

val TextPrimaryLight = Color(0xFF111827)
val TextSecondaryLight = Color(0xFF6B7280)

/**
 * 14 customizable global button & accent colors applied across Send, Voice,
 * Drawer, Settings, and interactive controls.
 */
enum class AccentColorOption(
    val id: String,
    val label: String,
    val primary: Color,
    val secondary: Color
) {
    BLUE("blue", "Ocean Blue", Color(0xFF1E88E5), Color(0xFF29B6F6)),
    ROYAL("royal", "Royal Blue", Color(0xFF2563EB), Color(0xFF60A5FA)),
    INDIGO("indigo", "Deep Indigo", Color(0xFF4F46E5), Color(0xFF818CF8)),
    VIOLET("violet", "Electric Violet", Color(0xFF8B5CF6), Color(0xFFA78BFA)),
    PURPLE("purple", "Plum Purple", Color(0xFF9333EA), Color(0xFFC084FC)),
    PINK("pink", "Rose Pink", Color(0xFFEC4899), Color(0xFFF472B6)),
    CRIMSON("crimson", "Crimson Red", Color(0xFFE11D48), Color(0xFFFB7185)),
    CORAL("coral", "Warm Coral", Color(0xFFF43F5E), Color(0xFFFB7185)),
    ORANGE("orange", "Sunset Orange", Color(0xFFEA580C), Color(0xFFFB923C)),
    AMBER("amber", "Golden Amber", Color(0xFFD97706), Color(0xFFFBBF24)),
    EMERALD("emerald", "Emerald Green", Color(0xFF10B981), Color(0xFF34D399)),
    TEAL("teal", "Cyber Teal", Color(0xFF0D9488), Color(0xFF2DD4BF)),
    CYAN("cyan", "Bright Cyan", Color(0xFF0891B2), Color(0xFF22D3EE)),
    SLATE("slate", "Graphite Slate", Color(0xFF475569), Color(0xFF64748B));

    fun gradient(): Brush = Brush.linearGradient(listOf(secondary, primary))

    companion object {
        fun fromId(id: String?): AccentColorOption {
            if (id.equals("apricot", ignoreCase = true)) return ORANGE
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: BLUE
        }
    }
}
