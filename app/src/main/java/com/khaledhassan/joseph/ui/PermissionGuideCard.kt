package com.khaledhassan.joseph.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.theme.JemRecColors
import com.khaledhassan.joseph.ui.theme.LocalLook
import com.khaledhassan.joseph.ui.theme.Look

/**
 * THE PERMISSION GUIDE'S ONE CARD (PermissionGuideWindow).
 *
 * Visual first, because the people this is for may not read well: Joseph's own
 * icon at the size it appears in Android's list, a switch that shows the real
 * state and animates itself on when Android lists the service, an arrow that
 * moves toward the list, and colour - muted while off, the app's green once it
 * is on - carrying the state before any word does. The words are the second
 * layer: short, large, high contrast, and never the only thing saying what to
 * do. The switch is a shortcut to the same screen the Settings row opens; the
 * card needs no tap to advance, and its close leaves Android's setting alone.
 *
 * The language is set here rather than taken from the window's context: a
 * window context made from the app's does not carry the language chosen inside
 * Joseph (Language.wrap), and an Arabic app must not get a left-to-right card.
 */
@Composable
internal fun PermissionGuideCard(
    on: Boolean,
    done: Boolean,
    onSwitch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val direction = if (Strings.isArabic()) LayoutDirection.Rtl else LayoutDirection.Ltr
    val shape = when (LocalLook.current) {
        Look.MEMO -> RoundedCornerShape(28.dp)
        Look.DECK -> RoundedCornerShape(20.dp)
        Look.MULTITRACK -> RoundedCornerShape(12.dp)
    }
    val lit = JemRecColors.play
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = if (on || done) lit else quiet
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, if (on || done) lit else MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JosephMark()
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = Strings.get(R.string.settings_stay_running),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = Strings.get(R.string.permissionguide_close))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        UpCue(lit = on || done)
                        Switch(
                            checked = on,
                            onCheckedChange = { onSwitch() },
                            modifier = Modifier
                                .scale(1.35f)
                                .semantics { contentDescription = Strings.get(R.string.settings_stay_running) },
                            colors = SwitchDefaults.colors(checkedTrackColor = lit),
                        )
                    }
                    Spacer(Modifier.width(20.dp))
                    Text(
                        text = Strings.get(
                            if (on || done) R.string.permissionguide_on else R.string.permissionguide_step,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

/** Joseph's own icon, the one to look for in Android's list: the launcher
 *  icon's own vector on its own background, so it matches by eye. */
@Composable
private fun JosephMark(size: Dp = 56.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Color.White),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The direction, without words: an arrow that rises toward Android's list and
 *  fades, still while the phone asks for no animations, and still and green
 *  once the service is on. */
@Composable
private fun UpCue(lit: Boolean) {
    val still = rememberAnimationsStilled()
    val rise = if (still) {
        0f
    } else {
        val moving = rememberInfiniteTransition(label = "guide-up")
        val at by moving.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = LinearEasing), RepeatMode.Restart),
            label = "guide-rise",
        )
        at
    }
    Icon(
        imageVector = Icons.Filled.KeyboardArrowUp,
        contentDescription = null,
        tint = if (lit) JemRecColors.play else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer {
                translationY = -6.dp.toPx() * rise
                alpha = 1f - 0.55f * rise
            },
    )
}
