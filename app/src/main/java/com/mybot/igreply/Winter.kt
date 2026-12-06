package com.mybot.igreply

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Flake(val x: Float, val y: Float, val r: Float, val fall: Int, val sway: Int, val phase: Float, val alpha: Float)

/** Falling snow. Loops seamlessly: every flake makes a whole number of trips per loop. */
@Composable
fun SnowOverlay(modifier: Modifier = Modifier) {
    val flakes = remember {
        List(24) {
            Flake(Random.nextFloat(), Random.nextFloat(), 0.7f + Random.nextFloat() * 0.9f,
                1 + Random.nextInt(3), 1 + Random.nextInt(3), Random.nextFloat(), 0.08f + Random.nextFloat() * 0.14f)
        }
    }
    val transition = rememberInfiniteTransition(label = "snow")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "snowT"
    )
    Canvas(modifier.fillMaxSize()) {
        for (f in flakes) {
            val yy = (f.y + t * f.fall) % 1f
            val xx = f.x + 0.02f * sin(2.0 * PI * (t * f.sway + f.phase)).toFloat()
            drawCircle(Color.White.copy(alpha = f.alpha), radius = f.r.dp.toPx(), center = Offset(xx * size.width, yy * size.height))
        }
    }
}
