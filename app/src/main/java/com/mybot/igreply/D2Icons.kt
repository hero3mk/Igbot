package com.mybot.igreply

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's own icons, drawn rather than borrowed: the games column and the drawer rows. Every
 * glyph lives in one 20-unit box, one stroke weight, round caps, ink kept between 2.8 and 17.2, so
 * a column of them reads as a grid instead of a row of tiny pictures. Same kit that drew the stills.
 */
@Composable
fun D2Icon(kind: String, tint: Color, size: Dp = 20.dp, stroke: Dp = 1.5.dp) {
    Canvas(Modifier.size(size)) { drawIcon(kind, tint, this.size.width, stroke.toPx()) }
}

private fun DrawScope.drawIcon(kind: String, tint: Color, box: Float, sw: Float) {
    val s = box / 20f
    fun pt(x: Float, y: Float) = Offset(x * s, y * s)
    fun ln(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(tint, pt(x1, y1), pt(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
    fun dot(cx: Float, cy: Float, r: Float) = drawCircle(tint, r * s, pt(cx, cy))
    fun ring(cx: Float, cy: Float, r: Float) =
        drawCircle(tint, r * s, pt(cx, cy), style = Stroke(sw))
    fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float) = drawArc(
        color = tint, startAngle = start, sweepAngle = sweep, useCenter = false,
        topLeft = pt(cx - r, cy - r), size = Size(2 * r * s, 2 * r * s),
        style = Stroke(sw, cap = StrokeCap.Round)
    )
    fun rr(x: Float, y: Float, w: Float, h: Float, rad: Float) = drawRoundRect(
        tint, pt(x, y), Size(w * s, h * s), CornerRadius(rad * s, rad * s), style = Stroke(sw)
    )
    fun rrf(x: Float, y: Float, w: Float, h: Float, rad: Float) = drawRoundRect(
        tint, pt(x, y), Size(w * s, h * s), CornerRadius(rad * s, rad * s), style = Fill
    )
    fun poly(pts: FloatArray, closed: Boolean) {
        for (i in 0 until pts.size - 2 step 2) ln(pts[i], pts[i + 1], pts[i + 2], pts[i + 3])
        if (closed && pts.size >= 4) ln(pts[pts.size - 2], pts[pts.size - 1], pts[0], pts[1])
    }
    when (kind) {
        "radio" -> {
            dot(10f, 10f, 1.5f)
            arc(10f, 10f, 5.2f, -60f, 120f)
            arc(10f, 10f, 5.2f, 120f, 120f)
            arc(10f, 10f, 7.6f, -55f, 110f)
            arc(10f, 10f, 7.6f, 125f, 110f)
        }
        "hash" -> {
            ln(8f, 3.2f, 6.4f, 16.8f)
            ln(13.6f, 3.2f, 12f, 16.8f)
            ln(3.2f, 7.6f, 16.8f, 7.6f)
            ln(3.2f, 12.4f, 16.8f, 12.4f)
        }
        "scissors" -> {
            ln(5.6f, 3.2f, 14.8f, 11.2f)
            ln(14.8f, 3.2f, 5.6f, 11.2f)
            ring(6.8f, 14.6f, 2.8f)
            ring(14f, 14.6f, 2.8f)
        }
        "bulb" -> {
            arc(10f, 8f, 6f, 20f, 320f)
            ln(8f, 11.6f, 8f, 14.4f)
            ln(12f, 11.6f, 12f, 14.4f)
            ln(8f, 14.4f, 12f, 14.4f)
            ln(8.8f, 16.8f, 11.2f, 16.8f)
        }
        "shuffle" -> {
            ln(2.8f, 5.6f, 16.8f, 5.6f)
            ln(16.8f, 5.6f, 14f, 3.2f)
            ln(16.8f, 5.6f, 14f, 8f)
            ln(2.8f, 14.4f, 16.8f, 14.4f)
            ln(2.8f, 14.4f, 5.6f, 12f)
            ln(2.8f, 14.4f, 5.6f, 16.8f)
            ln(6f, 12f, 14f, 8f)
        }
        "plus" -> {
            ln(10f, 3.2f, 10f, 16.8f)
            ln(3.2f, 10f, 16.8f, 10f)
        }
        "link" -> {
            rr(2.8f, 6.6f, 8.6f, 6.8f, 3.4f)
            rr(8.6f, 6.6f, 8.6f, 6.8f, 3.4f)
        }
        "xo" -> {
            ln(2.8f, 4f, 8.4f, 16f)
            ln(8.4f, 4f, 2.8f, 16f)
            ring(14f, 10f, 3.4f)
        }
        "gallows" -> {
            ln(3.2f, 17.2f, 3.2f, 2.8f)
            ln(3.2f, 2.8f, 13.6f, 2.8f)
            ln(13.6f, 2.8f, 13.6f, 6f)
            ring(13.6f, 8f, 2f)
            ln(13.6f, 10f, 13.6f, 14f)
            ln(10.8f, 11.2f, 16.4f, 11.2f)
            ln(11.2f, 17.2f, 13.6f, 14f)
            ln(16f, 17.2f, 13.6f, 14f)
        }
        "question" -> {
            arc(10f, 7f, 4.8f, 190f, 190f)
            ln(10f, 11.4f, 10f, 13.2f)
            dot(10f, 16f, 1.5f)
        }
        "updown" -> {
            ln(6.8f, 16.8f, 6.8f, 3.2f)
            ln(6.8f, 3.2f, 4.4f, 6f)
            ln(6.8f, 3.2f, 9.2f, 6f)
            ln(13.2f, 3.2f, 13.2f, 16.8f)
            ln(13.2f, 16.8f, 10.8f, 14f)
            ln(13.2f, 16.8f, 15.6f, 14f)
        }
        "flag" -> {
            ln(5f, 17.2f, 5f, 2.8f)
            ln(5f, 3.6f, 14.6f, 3.6f)
            ln(14.6f, 3.6f, 14.6f, 9.2f)
            ln(14.6f, 9.2f, 5f, 9.2f)
        }
        "grid" -> {
            rr(3.2f, 3.2f, 5.6f, 5.6f, 1.4f)
            rrf(11.2f, 3.2f, 5.6f, 5.6f, 1.4f)
            rrf(3.2f, 11.2f, 5.6f, 5.6f, 1.4f)
            rr(11.2f, 11.2f, 5.6f, 5.6f, 1.4f)
        }
        "cards" -> {
            rr(4.4f, 2.8f, 11.2f, 14.4f, 2.2f)
            dot(10f, 9f, 2.2f)
        }
        "hat" -> {
            arc(10f, 10f, 4.8f, 180f, 180f)
            ln(3.4f, 10f, 16.6f, 10f)
            ln(6.4f, 10f, 6.4f, 6.4f)
            ln(13.6f, 10f, 13.6f, 6.4f)
        }
        "checker" -> {
            rr(3.4f, 3.4f, 13.2f, 13.2f, 2.4f)
            rrf(3.4f, 3.4f, 6.6f, 6.6f, 2.4f)
            rrf(10f, 10f, 6.6f, 6.6f, 2.4f)
        }
        "eye" -> {
            arc(10f, 13.96f, 8.4f, 208.1f, 123.8f)
            arc(10f, 6.04f, 8.4f, 28.1f, 123.8f)
            dot(10f, 10f, 2.2f)
        }
        "flame" -> {
            poly(floatArrayOf(10f, 2.8f, 14.2f, 8.4f, 13f, 13.4f, 10f, 17.2f, 7f, 13.4f, 5.8f, 8.4f), true)
        }
        "split" -> {
            ln(2.8f, 10f, 8.4f, 10f)
            ln(2.8f, 10f, 5.4f, 7.4f)
            ln(2.8f, 10f, 5.4f, 12.6f)
            ln(11.6f, 10f, 17.2f, 10f)
            ln(17.2f, 10f, 14.6f, 7.4f)
            ln(17.2f, 10f, 14.6f, 12.6f)
            ln(10f, 5f, 10f, 15f)
        }
        "target" -> {
            ring(10f, 10f, 7.2f)
            ring(10f, 10f, 3.6f)
            dot(10f, 10f, 1.4f)
        }
        "ballot" -> {
            rr(3.4f, 3.4f, 13.2f, 13.2f, 2.4f)
            ln(6.6f, 10.2f, 9.2f, 12.8f)
            ln(9.2f, 12.8f, 13.6f, 7f)
        }
        "bars" -> {
            ln(4.4f, 16.4f, 4.4f, 11.2f)
            ln(10f, 16.4f, 10f, 6.4f)
            ln(15.6f, 16.4f, 15.6f, 8.6f)
            ln(2.8f, 16.4f, 17.2f, 16.4f)
        }
        "bomb" -> {
            ring(9f, 12.4f, 5.2f)
            ln(12.4f, 8f, 14.6f, 5.8f)
            ln(14.6f, 5.8f, 16.4f, 4f)
            dot(16.8f, 3.6f, 1.1f)
        }
        "swords" -> {
            ln(3.4f, 16.6f, 15.4f, 4.6f)
            ln(16.6f, 16.6f, 4.6f, 4.6f)
            ln(12.6f, 7.4f, 16.2f, 11f)
            ln(7.4f, 7.4f, 3.8f, 11f)
        }
        "coin" -> {
            ring(10f, 10f, 7.2f)
            arc(10f, 10f, 4.4f, 210f, 120f)
        }
        "dice" -> {
            rr(3.2f, 3.2f, 13.6f, 13.6f, 3.2f)
            dot(7f, 7f, 1.2f)
            dot(13f, 7f, 1.2f)
            dot(10f, 10f, 1.2f)
            dot(7f, 13f, 1.2f)
            dot(13f, 13f, 1.2f)
        }
        "orb" -> {
            ring(10f, 10f, 7.2f)
            dot(10f, 11f, 3.4f)
        }
        "spark" -> {
            poly(floatArrayOf(10f, 2.4f, 11.7f, 8.3f, 17.6f, 10f, 11.7f, 11.7f, 10f, 17.6f, 8.3f, 11.7f, 2.4f, 10f, 8.3f, 8.3f), true)
        }
        "toolbox" -> {
            rr(2.8f, 8f, 14.4f, 9f, 2f)
            arc(10f, 8f, 3.6f, 180f, 180f)
            ln(8.6f, 12.6f, 11.4f, 12.6f)
        }
        "calc" -> {
            rr(4f, 2.8f, 12f, 14.4f, 2.4f)
            ln(6.4f, 6.6f, 13.6f, 6.6f)
            dot(7.2f, 10.4f, 0.9f)
            dot(10f, 10.4f, 0.9f)
            dot(12.8f, 10.4f, 0.9f)
            dot(7.2f, 13.6f, 0.9f)
            dot(10f, 13.6f, 0.9f)
            dot(12.8f, 13.6f, 0.9f)
        }
        "spiral" -> {
            arc(10f, 10f, 7.2f, 0f, 300f)
            arc(10f, 10f, 3.6f, 180f, 240f)
        }
        "cake" -> {
            rr(3.6f, 11f, 12.8f, 5.6f, 1.4f)
            ln(3.6f, 13.6f, 16.4f, 13.6f)
            ln(2.8f, 16.6f, 17.2f, 16.6f)
            ln(10f, 11f, 10f, 6.8f)
            dot(10f, 5.2f, 1.2f)
        }
        "scale" -> {
            ln(10f, 3.4f, 10f, 16.6f)
            ln(4.4f, 6f, 15.6f, 6f)
            arc(4.4f, 6f, 2.8f, 0f, 180f)
            arc(15.6f, 6f, 2.8f, 0f, 180f)
            ln(6.6f, 16.6f, 13.4f, 16.6f)
        }
        "star" -> {
            poly(floatArrayOf(10f, 2.6f, 11.88f, 7.41f, 17.04f, 7.71f, 13.04f, 10.99f, 14.35f, 15.99f, 10f, 13.2f, 5.65f, 15.99f, 6.96f, 10.99f, 2.96f, 7.71f, 8.12f, 7.41f), true)
        }
        "person" -> {
            ring(10f, 6.8f, 3.2f)
            arc(10f, 17f, 6f, 180f, 180f)
        }
        "crown" -> {
            poly(floatArrayOf(3.2f, 16.6f, 3.2f, 6.6f, 7f, 11.4f, 10f, 4.6f, 13f, 11.4f, 16.8f, 6.6f, 16.8f, 16.6f), true)
        }
        "gift" -> {
            rr(3.6f, 9.6f, 12.8f, 7.2f, 1.4f)
            ln(2.8f, 6.4f, 17.2f, 6.4f)
            ln(10f, 6.4f, 10f, 16.8f)
            ring(7.4f, 4.2f, 1.8f)
            ring(12.6f, 4.2f, 1.8f)
        }
        "tag" -> {
            rr(3f, 5.4f, 14f, 9.2f, 2.4f)
            dot(6.4f, 10f, 1.5f)
            ln(13.4f, 5.4f, 13.4f, 3.2f)
        }
        "calendar" -> {
            rr(3.4f, 4.6f, 13.2f, 12.4f, 2.2f)
            ln(3.4f, 8.2f, 16.6f, 8.2f)
            ln(7f, 2.8f, 7f, 6.4f)
            ln(13f, 2.8f, 13f, 6.4f)
            dot(7f, 11.6f, 0.9f)
            dot(10.4f, 11.6f, 0.9f)
            dot(13.6f, 11.6f, 0.9f)
        }
        "bag" -> {
            ln(4.6f, 6.6f, 5.6f, 17f)
            ln(5.6f, 17f, 14.4f, 17f)
            ln(14.4f, 17f, 15.4f, 6.6f)
            ln(15.4f, 6.6f, 4.6f, 6.6f)
            arc(10f, 6.6f, 3.1f, 180f, 180f)
        }
        "chart" -> {
            ln(3.4f, 16.6f, 16.6f, 16.6f)
            poly(floatArrayOf(4.6f, 13.6f, 8f, 10f, 11f, 12f, 15.4f, 5.4f), false)
            ln(15.4f, 5.4f, 15.4f, 8.6f)
            ln(15.4f, 5.4f, 12.2f, 5.4f)
        }
        "medal" -> {
            ring(10f, 12.6f, 4.4f)
            ln(7.2f, 2.8f, 9.2f, 8.6f)
            ln(12.8f, 2.8f, 10.8f, 8.6f)
            dot(10f, 12.6f, 1.3f)
        }
        "clock" -> {
            ring(10f, 10f, 7.4f)
            ln(10f, 5.6f, 10f, 10.2f)
            ln(10f, 10.2f, 13.4f, 12f)
        }
        "clipboard" -> {
            rr(4.2f, 4.2f, 11.6f, 13f, 2f)
            rr(7.2f, 2.6f, 5.6f, 3.4f, 1.4f)
            ln(7f, 9.4f, 13f, 9.4f)
            ln(7f, 12.6f, 11.4f, 12.6f)
        }
        "pad" -> {
            rr(2.8f, 5.4f, 14.4f, 9.2f, 3.4f)
            ln(6.6f, 8.2f, 6.6f, 11.8f)
            ln(4.8f, 10f, 8.4f, 10f)
            dot(13f, 9.2f, 1f)
            dot(15f, 11.4f, 1f)
        }
        "swap" -> {
            ln(3.6f, 6.8f, 15.6f, 6.8f)
            ln(15.6f, 6.8f, 13f, 4.2f)
            ln(15.6f, 6.8f, 13f, 9.4f)
            ln(16.4f, 13.2f, 4.4f, 13.2f)
            ln(4.4f, 13.2f, 7f, 10.6f)
            ln(4.4f, 13.2f, 7f, 15.8f)
        }
        "flask" -> {
            ln(6.4f, 3.2f, 13.6f, 3.2f)
            ln(7.6f, 3.2f, 7.6f, 8.6f)
            ln(12.4f, 3.2f, 12.4f, 8.6f)
            ln(7.6f, 8.6f, 4.4f, 15.4f)
            ln(12.4f, 8.6f, 15.6f, 15.4f)
            ln(4.4f, 15.4f, 15.6f, 15.4f)
        }
        "sliders" -> {
            ln(2.8f, 6f, 9f, 6f)
            ln(13f, 6f, 17.2f, 6f)
            ring(11f, 6f, 2f)
            ln(2.8f, 10f, 4.6f, 10f)
            ln(8.6f, 10f, 17.2f, 10f)
            ring(6.6f, 10f, 2f)
            ln(2.8f, 14f, 11f, 14f)
            ln(15f, 14f, 17.2f, 14f)
            ring(13f, 14f, 2f)
        }
        "bolt" -> {
            poly(floatArrayOf(11.6f, 2.8f, 5.4f, 11.4f, 9.6f, 11.4f, 8.4f, 17.2f, 14.6f, 8.6f, 10.4f, 8.6f), true)
        }
        "chip" -> {
            rr(5.4f, 5.4f, 9.2f, 9.2f, 1.8f)
            rr(8.2f, 8.2f, 3.6f, 3.6f, 1f)
            ln(8f, 2.8f, 8f, 5.4f)
            ln(12f, 2.8f, 12f, 5.4f)
            ln(8f, 14.6f, 8f, 17.2f)
            ln(12f, 14.6f, 12f, 17.2f)
            ln(2.8f, 8f, 5.4f, 8f)
            ln(2.8f, 12f, 5.4f, 12f)
            ln(14.6f, 8f, 17.2f, 8f)
            ln(14.6f, 12f, 17.2f, 12f)
        }
        "archive" -> {
            ln(3.2f, 12.6f, 3.2f, 16.4f)
            ln(3.2f, 16.4f, 16.8f, 16.4f)
            ln(16.8f, 16.4f, 16.8f, 12.6f)
            ln(10f, 3f, 10f, 10.4f)
            ln(10f, 10.4f, 6.8f, 7.2f)
            ln(10f, 10.4f, 13.2f, 7.2f)
        }
        "bubble" -> {
            rr(3f, 4.2f, 14f, 9.4f, 2.6f)
            ln(6.6f, 13.6f, 5.6f, 17f)
            ln(5.6f, 17f, 9.6f, 13.6f)
            dot(7f, 8.9f, 0.95f)
            dot(10f, 8.9f, 0.95f)
            dot(13f, 8.9f, 0.95f)
        }
        "home" -> {
            ln(2.6f, 9.4f, 10f, 2.8f)
            ln(10f, 2.8f, 17.4f, 9.4f)
            ln(4.4f, 8.2f, 4.4f, 17.2f)
            ln(15.6f, 8.2f, 15.6f, 17.2f)
            ln(4.4f, 17.2f, 15.6f, 17.2f)
            ln(8.2f, 17.2f, 8.2f, 12.4f)
            ln(8.2f, 12.4f, 11.8f, 12.4f)
            ln(11.8f, 12.4f, 11.8f, 17.2f)
        }
        "info" -> {
            ring(10f, 10f, 7.2f)
            dot(10f, 6.6f, 1.15f)
            ln(10f, 9.6f, 10f, 13.6f)
        }
        "palette" -> {
            ring(10f, 10f, 7.2f)
            dot(7.2f, 7.4f, 1.2f)
            dot(12.8f, 7.4f, 1.2f)
            dot(7.2f, 12.6f, 1.2f)
        }
        "pen" -> {
            poly(floatArrayOf(3.4f, 16.6f, 6f, 15.8f, 15.4f, 6.6f, 13.4f, 4.6f, 4.2f, 13.8f), true)
        }
        "pulse" -> {
            ln(2.8f, 10f, 6f, 10f)
            ln(6f, 10f, 8.2f, 4.6f)
            ln(8.2f, 4.6f, 11.4f, 15.4f)
            ln(11.4f, 15.4f, 13.4f, 10f)
            ln(13.4f, 10f, 17.2f, 10f)
        }
        "bell" -> {
            ln(5.2f, 14.6f, 14.8f, 14.6f)
            ln(5.9f, 14.6f, 5.9f, 9.4f)
            ln(14.1f, 14.6f, 14.1f, 9.4f)
            ln(5.9f, 9.4f, 10f, 4.6f)
            ln(14.1f, 9.4f, 10f, 4.6f)
            dot(10f, 16.6f, 1f)
        }
        "plug" -> {
            rr(6.6f, 8.6f, 6.8f, 5.6f, 1.4f)
            ln(8.4f, 8.6f, 8.4f, 4.6f)
            ln(11.6f, 8.6f, 11.6f, 4.6f)
            ln(10f, 14.2f, 10f, 17.2f)
        }
        "instagram" -> {
            rr(2.8f, 2.8f, 14.4f, 14.4f, 4.6f)
            ring(10f, 10f, 3.6f)
            dot(14.3f, 5.7f, 1.1f)
        }
        "tiktok" -> {
            ring(8.2f, 13.8f, 2.4f)
            ln(10.6f, 13.8f, 10.6f, 3.2f)
            arc(10.6f, 6.4f, 3.2f, 270f, 100f)
            ln(10.6f, 9.6f, 13.8f, 9.6f)
        }
        "discord" -> {
            rr(3f, 6.2f, 14f, 9.2f, 4.6f)
            dot(7.6f, 10.4f, 1.5f)
            dot(12.4f, 10.4f, 1.5f)
            ln(8.8f, 13.4f, 11.2f, 13.4f)
        }
        "wheel" -> {
            ring(10f, 10f, 7.4f)
            ln(10f, 10f, 17.4f, 10f)
            ln(10f, 10f, 13.7f, 16.4f)
            ln(10f, 10f, 6.3f, 16.4f)
            ln(10f, 10f, 2.6f, 10f)
            ln(10f, 10f, 6.3f, 3.6f)
            ln(10f, 10f, 13.7f, 3.6f)
            dot(10f, 10f, 1.6f)
            dot(15.6f, 5.2f, 1.4f)
        }
        else -> ring(10f, 10f, 6f)
    }
}
