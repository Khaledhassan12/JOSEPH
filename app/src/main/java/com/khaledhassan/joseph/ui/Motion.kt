package com.khaledhassan.joseph.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.ui.theme.pressedLayerColor
import kotlinx.coroutines.delay

/*
 * The small movements the lists share. Each is one short modifier, plays
 * once or while its cause lasts, and changes no behaviour: a row still does
 * what it did, a little more gently.
 */

/** How many rows, from the top, slide in when a list appears. Rows further
 *  down are already there by the time they scroll into view. */
internal const val ENTRANCE_ROWS = 8

/** The rows that take part in a list's entrance: the first [ENTRANCE_ROWS] it
 *  opens with, by key. Pure. */
internal fun openingRows(keys: List<Any>): Set<Any> = keys.take(ENTRANCE_ROWS).toSet()

/**
 * The keys a list opened with, taken the first time it has any and kept: a
 * list that changes under the eye does not take in new rows to the entrance,
 * or a row that takes another's place would rise in over it.
 *
 * A class and not state, as [EntranceLedger] is: nothing observes it, and the
 * value it gives back is read in the same composition it is written.
 */
internal class OpeningRows {
    private var keys: Set<Any>? = null

    fun keys(now: List<Any>): Set<Any> {
        keys?.let { return it }
        if (now.isEmpty()) return emptySet()
        return openingRows(now).also { keys = it }
    }
}

/** Whether [key] still has an entrance to play: it opened with the list, and
 *  it has not played one already. Pure, so the rule can be held to without a
 *  screen. */
internal fun playsEntrance(key: Any, entering: Boolean, entered: Set<Any>): Boolean =
    entering && key !in entered

/**
 * A list's record of which rows have already had their entrance.
 *
 * It is a class and not a Set because it is a parameter of a composable, and a
 * mutable collection there is what Compose warns about: the warning is about
 * values a screen is expected to observe, and nothing observes this one - a
 * row's own animation is what it draws from, and this is only the note that
 * says the animation has been played. Written once per row, never as state.
 */
internal class EntranceLedger {
    private val played = mutableSetOf<Any>()
    /** What has played so far, for [playsEntrance]. */
    fun seen(): Set<Any> = played
    fun mark(key: Any) { played += key }
}

/**
 * A row that fades in and rises 14 dp into place, each one 45 ms after the one
 * above it - played once, when the list opens, and never again.
 *
 * THE ANIMATION IS REMEMBERED BY THE ROW'S OWN KEY, AND THAT IS THE WHOLE
 * POINT. A LazyColumn reuses an item's composition for a different row as the
 * list scrolls; an animation remembered without its key stayed behind in that
 * slot and the row that arrived inherited it. A row composed into a slot whose
 * last occupant had been interrupted mid-entrance came back at alpha 0, and
 * because the effect that would have brought it in was keyed on Unit it never
 * ran again: the row was invisible until it was thrown away and composed
 * afresh, which is what "rows disappear for a while while scrolling" was
 * (Khaled, 1.16.0).
 *
 * So: [key] is the row's key, [entering] is true only for the rows the list
 * opened with, and [ledger] is the list's own record of what has already
 * played. Anything else is at full strength the moment it appears, and a row
 * whose entrance was cut short by scrolling snaps to full strength rather than
 * waiting for an effect that will not come.
 */
@Composable
internal fun Modifier.entrance(
    key: Any,
    index: Int,
    entering: Boolean,
    ledger: EntranceLedger,
): Modifier {
    val play = remember(key) { playsEntrance(key, entering, ledger.seen()) }
    val shown = remember(key) { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(key) {
        if (play && shown.value < 1f) {
            // Marked before it is played, not after: a row scrolled away
            // mid-entrance and back again is a row that has had its turn.
            ledger.mark(key)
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
            // In and settled inside 120-250 ms, the band every other motion in
            // the app lands in (Khaled, 2026-12-07). StiffnessLow took twice
            // that to come to rest.
            pop.animateTo(1f, tween(durationMillis = 80))
            pop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh))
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
 * Whether the phone asks for no animations: Developer options' animator
 * duration scale at 0. What [pulsing] stays still for, and what the Developer
 * page's charts do not grow for - an animation the phone has turned off is not
 * played at all, and what it would have drawn is simply there.
 */
@Composable
internal fun rememberAnimationsStilled(): Boolean {
    val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
    return remember {
        android.provider.Settings.Global.getFloat(resolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * A mark that breathes: a little smaller and paler, and back, once every
 * 1.2 seconds. Only put on a mark while what it stands for is going on - the
 * moment it leaves the screen the animation goes with it.
 */
@Composable
internal fun Modifier.pulsing(): Modifier {
    val still = rememberAnimationsStilled()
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

/**
 * A row's press, for the cards and lanes that rise under a finger: [source] is
 * what the row's taps report through, and [lift] is 0 to 1 as a finger lands
 * and leaves. One place, so every look's rows rise by the same amount over the
 * same time.
 */
internal class RowPress(val source: MutableInteractionSource, val lift: Float)

@Composable
internal fun rememberRowPress(): RowPress {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lift by animateFloatAsState(if (pressed) 1f else 0f, tween(durationMillis = 120), label = "rowLift")
    return RowPress(source, lift)
}

/**
 * [lift] as a row draws it: up by [rise], its shadow growing from nothing to
 * [shadow] as it rises - black, in both looks. On the black ones that shadow
 * is not seen at all, so there the row's own face is what answers a finger
 * (pressedFace): a pale glow instead drew the row's outline, not its depth
 * (Khaled, 2026-12-07). The row is not clipped by this, so what casts the
 * shadow is the card or the lane the row already draws.
 */
internal fun Modifier.rowLift(
    lift: () -> Float,
    shape: Shape,
    rise: Dp = 2.dp,
    shadow: Dp = 8.dp,
    /** The shadow it carries with nothing pressed. A card that is separated
     *  from its ground only by a drawn line needs no stroke if it is lifted a
     *  little all the time (Khaled, 2026-12-07). */
    rest: Dp = 0.dp,
): Modifier = graphicsLayer {
    val up = lift()
    translationY = -rise.toPx() * up
    shadowElevation = rest.toPx() + shadow.toPx() * up
    this.shape = shape
    clip = false
    ambientShadowColor = LiftShadow
    spotShadowColor = LiftShadow
}

/**
 * Material 3's pressed state layer, drawn over the element's own face in the
 * shape the element is clipped to - for a face that is a colour at an alpha,
 * where pressedFace's mixing would lighten the alpha as well as the tone.
 *
 * Nothing at all on a light look, where the shadow growing under the row is
 * what answers the finger.
 */
@Composable
internal fun Modifier.pressedLayer(lift: Float): Modifier {
    val layer = pressedLayerColor()
    if (layer.alpha <= 0f || lift <= 0f) return this
    return drawBehind { drawRect(layer.copy(alpha = layer.alpha * lift)) }
}

/**
 * Reports a press on a row that has nothing to tap, for the lift its card
 * gives: the press a clickable row reports, without the click. A call with no
 * recording is read, not opened, and still answers a finger.
 */
internal fun Modifier.reportsPress(source: MutableInteractionSource): Modifier =
    pointerInput(source) {
        detectTapGestures(
            onPress = {
                val press = PressInteraction.Press(it)
                source.emit(press)
                if (tryAwaitRelease()) {
                    source.emit(PressInteraction.Release(press))
                } else {
                    source.emit(PressInteraction.Cancel(press))
                }
            },
        )
    }
