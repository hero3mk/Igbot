package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** A colour theme: one seed colour drives the whole app. */
data class Palette(val ar: String, val en: String, val primary: Color, val secondary: Color, val accent: Color)

val Palettes = listOf(
    Palette("أزرق", "Blue", Color(0xFF4F8CFF), Color(0xFF3B82F6), Color(0xFF22D3EE)),
    Palette("بنفسجي", "Violet", Color(0xFF9B6BFF), Color(0xFF7C3AED), Color(0xFFE879F9)),
    Palette("زمردي", "Emerald", Color(0xFF2ED47A), Color(0xFF10B981), Color(0xFF34D399)),
    Palette("برتقالي", "Sunset", Color(0xFFFF9A3D), Color(0xFFF97316), Color(0xFFFFD166)),
    Palette("وردي", "Rose", Color(0xFFFF6B9A), Color(0xFFE11D48), Color(0xFFFFA6C1)),
    Palette("فيروزي", "Ocean", Color(0xFF2DD4BF), Color(0xFF0EA5E9), Color(0xFF67E8F9)),
    Palette("ليلي", "Midnight", Color(0xFF6D8BFF), Color(0xFF1E3A8A), Color(0xFF818CF8)),
    Palette("ذهبي", "Sand", Color(0xFFD9A441), Color(0xFFB07A2A), Color(0xFFF3D9A4)),
    Palette("رمادي", "Mono", Color(0xFF9AA7B8), Color(0xFF64748B), Color(0xFFCBD5E1)),
    Palette("نيون", "Neon", Color(0xFF00E5A0), Color(0xFFFF2D95), Color(0xFF7CFFCB))
)

/** Card shape and fill, chosen in appearance settings. */
data class CardLook(val radius: Int, val filled: Boolean, val border: Boolean, val elevated: Boolean)

val LocalCardLook = compositionLocalOf { CardLook(16, false, true, false) }
val LocalAnimations = compositionLocalOf { true }

object Look {
    var themeId by mutableIntStateOf(0)
    var mode by mutableIntStateOf(0)        // 0 dark, 1 light, 2 follow the phone
    var cardStyle by mutableIntStateOf(0)   // 0 soft, 1 sharp, 2 round, 3 filled
    var fontScale by mutableIntStateOf(1)   // 0 small, 1 normal, 2 large, 3 largest
    var anim by mutableStateOf(true)
    var loaded = false

    val scales = listOf(0.9f, 1f, 1.12f, 1.24f)

    fun load(c: Context) {
        if (loaded) return
        themeId = Store.getI(c, "lookTheme", 0).coerceIn(0, Palettes.size - 1)
        mode = Store.getI(c, "lookMode", 0).coerceIn(0, 2)
        cardStyle = Store.getI(c, "lookCard", 0).coerceIn(0, 3)
        fontScale = Store.getI(c, "lookFont", 1).coerceIn(0, 3)
        anim = Store.getB(c, "lookAnim", true)
        loaded = true
    }

    fun save(c: Context) {
        Store.setI(c, "lookTheme", themeId)
        Store.setI(c, "lookMode", mode)
        Store.setI(c, "lookCard", cardStyle)
        Store.setI(c, "lookFont", fontScale)
        Store.setB(c, "lookAnim", anim)
    }

    fun card() = when (cardStyle) {
        1 -> CardLook(4, false, true, false)
        2 -> CardLook(28, false, false, true)
        3 -> CardLook(18, true, false, false)
        else -> CardLook(16, false, true, false)
    }
}

private fun darkFor(p: Palette) = darkColorScheme(
    primary = p.primary, onPrimary = Color(0xFF07111C), secondary = p.secondary,
    background = Color(0xFF05080C), onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0B1017), onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF111826), onSurfaceVariant = Color(0xFF9AA7B8),
    outline = Color(0xFF2C3646), error = ErrRed,
    secondaryContainer = p.secondary.copy(alpha = 0.22f), onSecondaryContainer = Color(0xFFEAF1FF),
    tertiary = p.accent, onTertiary = Color(0xFF04121A)
)

private fun lightFor(p: Palette) = lightColorScheme(
    primary = p.secondary, onPrimary = Color.White, secondary = p.primary,
    background = Color(0xFFF5F7FB), onBackground = Color(0xFF0F172A),
    surface = Color.White, onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9), onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFD3DCE8), error = ErrRed,
    secondaryContainer = p.primary.copy(alpha = 0.16f), onSecondaryContainer = Color(0xFF0F172A),
    tertiary = p.accent, onTertiary = Color(0xFF07111C)
)

@Composable
fun ReplixTheme(content: @Composable () -> Unit) {
    val dark = when (Look.mode) { 0 -> true; 1 -> false; else -> isSystemInDarkTheme() }
    val p = Palettes.getOrElse(Look.themeId) { Palettes[0] }
    val s = Look.scales.getOrElse(Look.fontScale) { 1f }
    val type = Typography(
        bodyLarge = TextStyle(fontSize = (14 * s).sp, lineHeight = (19 * s).sp),
        bodyMedium = TextStyle(fontSize = (13 * s).sp, lineHeight = (18 * s).sp),
        bodySmall = TextStyle(fontSize = (11 * s).sp, lineHeight = (15 * s).sp),
        titleMedium = TextStyle(fontSize = (15 * s).sp, fontWeight = FontWeight.Medium),
        labelLarge = TextStyle(fontSize = (13 * s).sp, fontWeight = FontWeight.Medium)
    )
    androidx.compose.runtime.CompositionLocalProvider(
        LocalCardLook provides Look.card(),
        LocalAnimations provides Look.anim
    ) {
        MaterialTheme(colorScheme = if (dark) darkFor(p) else lightFor(p), typography = type, content = content)
    }
}
