package com.khaledhassan.joseph.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * The small movements the lists share. Each is one short modifier, plays
 * once or while its cause lasts, and changes no behaviour: a row still does
 * what it did, a little more gently.
 */

/** How many rows, from the top, slide in when a list appears. Rows further
 *  down are already there by the time they scroll into view. */
private const val ENTRANCE_ROWS = 8

/**
 * A row that fades in and rises 14 dp into place, each one 45 ms after the
 * one above it. Played when the row is first composed - the Calls tab being
 * opened - and not again as the list scrolls: only the first [ENTRANCE_ROWS]
 * take part.
 */
@Composable
internal fun Modifier.entrance(index: Int): Modifier {
    val shown = remember { Animatable(if (index < ENTRANCE_ROWS) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (shown.value < 1f) {
            delay(index * 45L)
            shown.animateTo(1f, tween(durationMillis = 300, easing = FastOutSlowInEasing))
        }
    }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 14.dp.toPx()
    }
}

/**
 * The favourite star's answer to a tap that turns it on: a quick swell and a
 * springy settle, with a soft ring of [glow] behind it while it moves. Not
 * played when the chip first appears, nor when it turns off.
 */
@Composable
internal fun Modifier.starBounce(on: Boolean, glow: Color): Modifier {
    val pop = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(on) {
        if (first) {
            first = false
        } else if (on) {
            pop.animateTo(1f, tween(durationMillis = 120))
            pop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    return graphicsLayer {
        val grow = 1f + 0.35f * pop.value
        scaleX = grow
        scaleY = grow
    }.drawBehind {
        val ring = pop.value.coerceIn(0f, 1f)
        if (ring > 0f) drawCircle(glow.copy(alpha = 0.4f * ring), radius = size.minDimension * 0.85f)
    }
}

/**
 * A mark that breathes: a little smaller and paler, and back, once every
 * 1.2 seconds. Only put on a mark while what it stands for is going on - the
 * moment it leaves the screen the animation goes with it.
 */
@Composable
internal fun Modifier.pulsing(): Modifier {
    // The phone's "remove animations" (animator scale 0) stills it.
    val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
    val still = remember {
        android.provider.Settings.Global.getFloat(resolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (still) return this
    val beat by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse-beat",
    )
    return graphicsLayer {
        val s = 0.82f + 0.18f * beat
        scaleX = s
        scaleY = s
        alpha = 0.55f + 0.45f * beat
    }
}
