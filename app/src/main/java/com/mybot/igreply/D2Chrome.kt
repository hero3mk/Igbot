package com.mybot.igreply

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.max

/**
 * The D2 chrome, drawn to the same numbers as the stills and the motion clip:
 * a 20dp page margin, 328dp of content, 18dp cards, a flat top bar, a floating nav bar,
 * the halftone background and one set of line glyphs.
 *
 * Every value here comes from the drawing kit the pictures were made with, so the running
 * app and the pictures cannot drift apart again: if one changes, both change.
 */
object Geo {
    val M = 20.dp          // page margin
    val PAD = 16.dp        // inside a card
    val CARD_R = 18.dp
    val HERO_R = 24.dp
    val HERO_H = 134.dp
    val STATS_H = 78.dp
    val ROW_H = 42.dp
    val GAME_H = 54.dp
    val NAV_H = 54.dp
    val NAV_R = 22.dp
    val HAIR = Color.White.copy(alpha = 0.10f)
    val HAIR2 = Color.White.copy(alpha = 0.17f)
    val SURF_IN = Color(0xFF221E2E)
    val NAV_BG = Color(0xFF100E18)
}

// ------------------------------------------------------------------ background

/** Base colour, two soft glows and the halftone grid the stills are printed on. */
@Composable
fun D2Backdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(D2.BG)
        fun glow(cx: Float, cy: Float, r: Float, col: Color, a: Float) {
            drawCircle(
                Brush.radialGradient(listOf(col.copy(alpha = a), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy)
            )
        }
        val w = size.width
        glow(w * 0.84f, 30.dp.toPx(), 170.dp.toPx(), D2.MAG, 0.12f)
        glow(w * 0.90f, 120.dp.toPx(), 120.dp.toPx(), D2.MAG, 0.08f)
        glow(40.dp.toPx(), size.height - 40.dp.toPx(), 170.dp.toPx(), D2.CY, 0.06f)

        // halftone: 9dp grid, 1.2dp dots, fading out away from the two glows
        val step = 9.dp.toPx()
        val r = 1.2.dp.toPx()
        val ax = w * 0.84f
        val ay = 30.dp.toPx()
        val bx = 60.dp.toPx()
        val by = size.height - 100.dp.toPx()
        var y = 0f
        while (y < size.height + step) {
            var x = 0f
            while (x < w + step) {
                val f1 = 1f - hypot(x - ax, y - ay) / (230.dp.toPx())
                val f2 = (1f - hypot(x - bx, y - by) / (220.dp.toPx())) * 0.75f
                val a = 0.13f * max(f1, f2).coerceIn(0f, 1f)
                if (a > 0.02f) drawCircle(D2.MAG.copy(alpha = a), r, Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

// ------------------------------------------------------------------ glyphs

/**
 * One 20dp line glyph, drawn rather than pulled from an icon font, so the nav, the header
 * and the rows use the same weight as the pictures.
 */
@Composable
fun D2Glyph(kind: String, tint: Color, size: Dp = 20.dp, stroke: Dp = 1.7.dp, flip: Boolean = false) {
    Canvas(Modifier.size(size)) {
        val box = this.size.width
        drawGlyph(kind, tint, box, stroke.toPx(), flip)
    }
}

private fun DrawScope.drawGlyph(kind: String, tint: Color, box: Float, sw: Float, flip: Boolean) {
    val s = box / 20f
    fun X(v: Float) = (if (flip) 20f - v else v) * s
    fun Y(v: Float) = v * s
    fun ln(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(tint, Offset(X(x1), Y(y1)), Offset(X(x2), Y(y2)), strokeWidth = sw, cap = StrokeCap.Round)
    fun dot(cx: Float, cy: Float, r: Float) = drawCircle(tint, radius = r * s, center = Offset(X(cx), Y(cy)))
    fun ring(cx: Float, cy: Float, r: Float) =
        drawCircle(tint, radius = r * s, center = Offset(X(cx), Y(cy)), style = Stroke(width = sw))
    when (kind) {
        "home" -> {
            ln(2.6f, 9.4f, 10f, 2.8f); ln(10f, 2.8f, 17.4f, 9.4f)
            ln(4.4f, 8.2f, 4.4f, 17.4f); ln(15.6f, 8.2f, 15.6f, 17.4f)
            ln(4.4f, 17.4f, 15.6f, 17.4f)
            ln(8.2f, 17.4f, 8.2f, 12.4f); ln(8.2f, 12.4f, 11.8f, 12.4f); ln(11.8f, 12.4f, 11.8f, 17.4f)
        }
        "list" -> {
            dot(3.4f, 5.2f, 1.05f); ln(7.2f, 5.2f, 17f, 5.2f)
            dot(3.4f, 10f, 1.05f); ln(7.2f, 10f, 17f, 10f)
            dot(3.4f, 14.8f, 1.05f); ln(7.2f, 14.8f, 17f, 14.8f)
        }
        "pad" -> {
            drawRoundRect(tint, Offset(X(1.6f).coerceAtMost(X(18.4f)), Y(5.2f)),
                Size(16.8f * s, 10.6f * s), CornerRadius(4f * s, 4f * s), style = Stroke(width = sw))
            ln(6.2f, 8.6f, 6.2f, 12.4f); ln(4.3f, 10.5f, 8.1f, 10.5f)
            dot(14.2f, 9.4f, 0.95f); dot(16f, 11.6f, 0.95f)
        }
        "clock" -> {
            ring(10f, 10f, 7.4f)
            ln(10f, 6f, 10f, 10.2f); ln(10f, 10.2f, 13.2f, 11.8f)
        }
        "dots" -> { dot(4.4f, 10f, 1.3f); dot(10f, 10f, 1.3f); dot(15.6f, 10f, 1.3f) }
        "sliders" -> {
            ln(2.4f, 6f, 9.6f, 6f); ln(15.4f, 6f, 17.6f, 6f); ring(12.5f, 6f, 1.9f)
            ln(2.4f, 10f, 4.6f, 10f); ln(10.4f, 10f, 17.6f, 10f); ring(7.5f, 10f, 1.9f)
            ln(2.4f, 14f, 12.4f, 14f); ln(18.2f, 14f, 17.6f, 14f); ring(15.3f, 14f, 1.9f)
        }
        "bell" -> {
            ln(5.2f, 14.6f, 14.8f, 14.6f)
            ln(5.9f, 14.6f, 5.9f, 9.4f); ln(14.1f, 14.6f, 14.1f, 9.4f)
            ln(5.9f, 9.4f, 10f, 4.6f); ln(14.1f, 9.4f, 10f, 4.6f)
            dot(10f, 16.6f, 1f)
        }
        "chev" -> { ln(12.4f, 5.2f, 7.6f, 10f); ln(7.6f, 10f, 12.4f, 14.8f) }
        "check" -> { ln(4.6f, 10.4f, 8.4f, 14.4f); ln(8.4f, 14.4f, 15.4f, 5.6f) }
        else -> ring(10f, 10f, 6f)
    }
}

// ------------------------------------------------------------------ pieces

@Composable
fun Hair(modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    Box(modifier.fillMaxWidth().padding(start = inset).height(1.dp).background(Geo.HAIR))
}

/** Flat top bar: screen name on the reading side, one sliders button on the other, a hairline under. */
@Composable
fun D2TopBar(title: String, onMenu: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(D2.BG).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Geo.M, end = Geo.M, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = D2.INK, maxLines = 1, textAlign = TextAlign.Start
            )
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                    .background(D2.SURF).border(1.dp, Geo.HAIR, RoundedCornerShape(11.dp))
                    .clickable(onClick = onMenu),
                contentAlignment = Alignment.Center
            ) { D2Glyph("sliders", D2.INK2, 18.dp, 1.5.dp) }
        }
        Hair()
    }
}

/** Floating nav bar: five items, the active one marked by a short bar over its icon. */
@Composable
fun D2NavBar(screen: Int, onPick: (Int) -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Geo.M).navigationBarsPadding().padding(top = 8.dp, bottom = Geo.M)
            .height(Geo.NAV_H)
            .shadow(14.dp, RoundedCornerShape(Geo.NAV_R))
            .clip(RoundedCornerShape(Geo.NAV_R))
            .background(Geo.NAV_BG)
            .border(1.dp, Geo.HAIR, RoundedCornerShape(Geo.NAV_R)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem(12, "home", tr("الرئيسية", "Home"), screen, onPick)
        NavItem(0, "list", tr("القواعد", "Rules"), screen, onPick)
        NavItem(1, "pad", tr("الألعاب", "Games"), screen, onPick)
        NavItem(4, "clock", tr("السجل", "History"), screen, onPick)
        NavItem(-1, "dots", tr("المزيد", "More"), screen) { onMore() }
    }
}

@Composable
private fun RowScope.NavItem(index: Int, kind: String, label: String, screen: Int, onPick: (Int) -> Unit) {
    val on = index >= 0 && screen == index
    val tint = if (on) D2.MAG else D2.MUT
    Column(
        Modifier.weight(1f).fillMaxHeight().clickable { onPick(index) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.height(3.dp).width(18.dp).clip(RoundedCornerShape(50)).background(if (on) D2.MAG else Color.Transparent))
        Spacer(Modifier.height(5.dp))
        D2Glyph(kind, tint, 20.dp, if (on) 1.8.dp else 1.7.dp)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 9.sp, color = tint, maxLines = 1, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal)
    }
}

/** Section heading with an optional quiet count on the other side. No card, just a line under it. */
@Composable
fun D2SectionTitle(title: String, trailing: String? = null, divider: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = D2.INK, maxLines = 1)
        if (trailing != null) Text(trailing, fontSize = 11.5.sp, color = D2.INK2)
    }
    if (divider) {
        Spacer(Modifier.height(10.dp))
        Hair()
    }
}

/** One checklist row: ring or tick on the reading side, label after it, hairline under. */
@Composable
fun D2CheckRow(done: Boolean, label: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(Geo.ROW_H), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (done) {
                Box(Modifier.size(18.dp).clip(RoundedCornerShape(50)).background(D2.LIME.copy(alpha = 0.10f))
                    .border(1.3.dp, D2.LIME, RoundedCornerShape(50)))
                D2Glyph("check", D2.LIME, 11.dp, 1.5.dp)
            } else {
                Box(Modifier.size(18.dp).clip(RoundedCornerShape(50)).border(1.3.dp, Geo.HAIR2, RoundedCornerShape(50)))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            label, Modifier.weight(1f), fontSize = 13.sp,
            color = if (done) D2.INK else D2.INK2, maxLines = 2
        )
    }
    if (!last) Hair(inset = 30.dp)
}

/** The three big numbers in one card, split by hairlines. */
@Composable
fun D2Stats(items: List<Pair<String, String>>) {
    Row(
        Modifier.fillMaxWidth().height(Geo.STATS_H)
            .clip(RoundedCornerShape(Geo.CARD_R))
            .background(D2.SURF)
            .border(1.dp, Geo.HAIR, RoundedCornerShape(Geo.CARD_R)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, (num, lab) ->
            if (i > 0) Box(Modifier.width(1.dp).height(46.dp).background(Geo.HAIR))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(num, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = D2.INK, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(lab, fontSize = 10.5.sp, color = D2.MUT, maxLines = 1)
            }
        }
    }
}

/** A small filled chip, used for the chat type and for the game commands. */
@Composable
fun D2Chip(text: String, tint: Color = D2.INK, bg: Color = Geo.SURF_IN, mono: Boolean = false) {
    Box(
        Modifier.clip(RoundedCornerShape(7.dp)).background(bg).border(1.dp, Geo.HAIR, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, fontSize = if (mono) 10.sp else 12.sp, color = tint, fontFamily = if (mono) Mono else null, maxLines = 1)
    }
}

/** The master switch, drawn at the stills' 62x34 with a knob that glides on a soft spring. */
@Composable
fun D2Toggle(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val t by animateFloatAsState(
        if (on) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "toggleT"
    )
    Canvas(modifier.size(62.dp, 34.dp).clickable { onChange(!on) }) {
        val h = size.height
        val r = h / 2
        drawRoundRect(
            if (on) D2.MAG else Color(0xFF343040),
            cornerRadius = CornerRadius(r, r)
        )
        val kr = (h - 6.dp.toPx()) / 2
        val cx = 3.dp.toPx() + kr + t * (size.width - 6.dp.toPx() - 2 * kr)
        drawCircle(Color.White, kr, Offset(cx, r))
    }
}

/** A numbered badge: the leaderboard rank. */
@Composable
fun D2Rank(n: Int) {
    Box(
        Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(D2.MAG.copy(alpha = 0.12f))
            .border(1.2.dp, D2.MAG, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center
    ) { Text("$n", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = D2.MAG) }
}

/** The version this build carries, read from the package itself so it cannot drift from the APK. */
fun appVersion(c: android.content.Context): String = try {
    c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: ""
} catch (t: Throwable) {
    ""
}

@Composable
fun D2Version(c: android.content.Context) {
    Text(
        "REPLIX " + appVersion(c),
        Modifier.fillMaxWidth().padding(top = 6.dp),
        fontSize = 8.5.sp, letterSpacing = 2.sp, color = D2.MUT.copy(alpha = 0.6f),
        textAlign = TextAlign.Center, fontFamily = Mono
    )
}
