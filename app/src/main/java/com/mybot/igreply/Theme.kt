package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat

/**
 * The D2 identity: one palette, one set of shapes, one motion language.
 *
 * Everything on screen comes from these values, so the look can be changed in one place
 * instead of per screen. The palette is also what the banner, the launcher icon and the
 * README pictures are drawn from.
 */
object D2 {
    val BG = Color(0xFF0A0910)
    val SURF = Color(0xFF13111B)
    val RAISED = Color(0xFF1D1A27)
    val LINE = Color(0xFF2E2942)
    val MAG = Color(0xFFFF2D95)
    val CY = Color(0xFF22E1FF)
    val LIME = Color(0xFFC6FF3D)
    val INK = Color(0xFFF7F5FF)
    val INK2 = Color(0xFFC4BED8)
    val MUT = Color(0xFF8F89A8)
    val OK = Color(0xFF3DDC84)
    val ERR = Color(0xFFFF5A5A)

    // the light page, same accent family
    val L_BG = Color(0xFFFBFAFF)
    val L_SURF = Color(0xFFFFFFFF)
    val L_RAISED = Color(0xFFF2EFF8)
    val L_LINE = Color(0xFFE4E0EE)
    val L_INK = Color(0xFF17141F)
    val L_MUT = Color(0xFF6B6580)
    val L_CY = Color(0xFF0E9EBA)
}

/** Noto Sans Arabic, bundled so Arabic looks the same on every phone instead of the system Naskh. */
val ArabicSans = FontFamily(
    Font(R.font.noto_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.noto_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.noto_sans_arabic_bold, FontWeight.Bold)
)

/**
 * Noto Sans, the Latin half of the same superfamily as the Arabic face. Bundled so English
 * headings sit in the same voice as the stills instead of the phone's default sans.
 */
val LatinSans = FontFamily(
    Font(R.font.noto_sans_regular, FontWeight.Normal),
    Font(R.font.noto_sans_medium, FontWeight.Medium),
    Font(R.font.noto_sans_bold, FontWeight.Bold)
)

/** Noto Sans Mono: the version line, the handles and the game commands. */
val Mono = FontFamily(Font(R.font.noto_sans_mono_regular))

/** A colour theme: one seed colour drives the whole app. */
data class Palette(val ar: String, val en: String, val primary: Color, val secondary: Color, val accent: Color)

val D2_THEME = 0

val Palettes = listOf(
    Palette("D2 نيون", "D2 Neon", D2.MAG, D2.CY, D2.LIME),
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

/** True when the D2 look is the one selected. */
fun isD2(): Boolean = Look.themeId == D2_THEME

/** Card shape and fill, chosen in appearance settings. */
data class CardLook(val radius: Int, val filled: Boolean, val border: Boolean, val elevated: Boolean)

val LocalCardLook = compositionLocalOf { CardLook(16, false, true, false) }
val LocalAnimations = compositionLocalOf { true }

object Look {
    var themeId by mutableIntStateOf(D2_THEME)
    var mode by mutableIntStateOf(0)        // 0 dark, 1 light, 2 follow the phone
    var cardStyle by mutableIntStateOf(0)   // 0 soft, 1 sharp, 2 round, 3 filled
    var fontScale by mutableIntStateOf(1)   // 0 small, 1 normal, 2 large, 3 largest
    var anim by mutableStateOf(true)
    var loaded = false

    val scales = listOf(0.9f, 1f, 1.12f, 1.24f)

    fun load(c: Context) {
        if (loaded) return
        themeId = Store.getI(c, "lookTheme", D2_THEME).coerceIn(0, Palettes.size - 1)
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
        1 -> CardLook(6, false, true, false)
        2 -> CardLook(28, false, false, true)
        3 -> CardLook(20, true, false, false)
        else -> CardLook(20, false, true, false)
    }
}

private fun darkFor(p: Palette) =
    if (p.primary == D2.MAG) darkColorScheme(
        primary = D2.MAG, onPrimary = Color(0xFF1A0710),
        secondary = D2.CY, onSecondary = Color(0xFF04121A),
        tertiary = D2.LIME, onTertiary = Color(0xFF131A04),
        background = D2.BG, onBackground = D2.INK,
        surface = D2.SURF, onSurface = D2.INK,
        surfaceVariant = D2.RAISED, onSurfaceVariant = D2.MUT,
        outline = D2.LINE, error = D2.ERR,
        secondaryContainer = D2.MAG.copy(alpha = 0.16f), onSecondaryContainer = D2.INK,
        tertiaryContainer = D2.CY.copy(alpha = 0.14f), onTertiaryContainer = D2.CY
    ) else darkColorScheme(
        primary = p.primary, onPrimary = Color(0xFF07111C), secondary = p.secondary,
        background = Color(0xFF05080C), onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF0B1017), onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF111826), onSurfaceVariant = Color(0xFF9AA7B8),
        outline = Color(0xFF2C3646), error = D2.ERR,
        secondaryContainer = p.secondary.copy(alpha = 0.22f), onSecondaryContainer = Color(0xFFEAF1FF),
        tertiary = p.accent, onTertiary = Color(0xFF04121A)
    )

private fun lightFor(p: Palette) =
    if (p.primary == D2.MAG) lightColorScheme(
        primary = D2.MAG, onPrimary = Color.White,
        secondary = D2.L_CY, onSecondary = Color.White,
        tertiary = Color(0xFF7FA300), onTertiary = Color.White,
        background = D2.L_BG, onBackground = D2.L_INK,
        surface = D2.L_SURF, onSurface = D2.L_INK,
        surfaceVariant = D2.L_RAISED, onSurfaceVariant = D2.L_MUT,
        outline = D2.L_LINE, error = Color(0xFFD93A3A),
        secondaryContainer = D2.MAG.copy(alpha = 0.12f), onSecondaryContainer = D2.L_INK,
        tertiaryContainer = D2.L_CY.copy(alpha = 0.12f), onTertiaryContainer = D2.L_CY
    ) else lightColorScheme(
        primary = p.secondary, onPrimary = Color.White, secondary = p.primary,
        background = Color(0xFFF5F7FB), onBackground = Color(0xFF0F172A),
        surface = Color.White, onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFF1F5F9), onSurfaceVariant = Color(0xFF64748B),
        outline = Color(0xFFD3DCE8), error = D2.ERR,
        secondaryContainer = p.primary.copy(alpha = 0.16f), onSecondaryContainer = Color(0xFF0F172A),
        tertiary = p.accent, onTertiary = Color(0xFF07111C)
    )

@Composable
fun ReplixTheme(content: @Composable () -> Unit) {
    val dark = when (Look.mode) { 0 -> true; 1 -> false; else -> isSystemInDarkTheme() }
    // the system bars are transparent, so their icons follow whatever is behind them. Both bars
    // sit over the app's own canvas, which is D2.BG in either theme, so the icons stay light.
    val lightIcons = D2.BG.luminance() < 0.5f
    val view = LocalView.current
    if (!view.isInEditMode) {
        val win = remember(view) { view.context.windowOf() }
        SideEffect {
            if (win != null) WindowInsetsControllerCompat(win, view).apply {
                isAppearanceLightStatusBars = !lightIcons
                isAppearanceLightNavigationBars = !lightIcons
            }
        }
    }
    val p = Palettes.getOrElse(Look.themeId) { Palettes[D2_THEME] }
    val s = Look.scales.getOrElse(Look.fontScale) { 1f }
    // the bundled Arabic face is for Arabic only: other scripts (Chinese, Japanese, Korean,
    // Hindi) must render through the phone's own fonts, which the Arabic face has no glyphs for
    val fam = if (Loc.current == "ar") ArabicSans else LatinSans
    val type = Typography(
        bodyLarge = TextStyle(fontFamily = fam, fontSize = (14 * s).sp, lineHeight = (20 * s).sp),
        bodyMedium = TextStyle(fontFamily = fam, fontSize = (13 * s).sp, lineHeight = (19 * s).sp),
        bodySmall = TextStyle(fontFamily = fam, fontSize = (11 * s).sp, lineHeight = (16 * s).sp),
        titleLarge = TextStyle(fontFamily = fam, fontSize = (19 * s).sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = fam, fontSize = (15 * s).sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontFamily = fam, fontSize = (13 * s).sp, fontWeight = FontWeight.Medium),
        labelLarge = TextStyle(fontFamily = fam, fontSize = (13 * s).sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = fam, fontSize = (11 * s).sp),
        labelSmall = TextStyle(fontFamily = fam, fontSize = (10 * s).sp),
        headlineSmall = TextStyle(fontFamily = fam, fontSize = (20 * s).sp, fontWeight = FontWeight.Bold),
        headlineMedium = TextStyle(fontFamily = fam, fontSize = (24 * s).sp, fontWeight = FontWeight.Bold)
    )
    CompositionLocalProvider(
        LocalCardLook provides Look.card(),
        LocalAnimations provides Look.anim
    ) {
        MaterialTheme(colorScheme = if (dark) darkFor(p) else lightFor(p), typography = type, content = content)
    }
}

/** The activity's window, walking out of any context wrapper. Null in a preview. */
private fun Context.windowOf(): android.view.Window? {
    var c: Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c.window
        c = c.baseContext
    }
    return null
}
