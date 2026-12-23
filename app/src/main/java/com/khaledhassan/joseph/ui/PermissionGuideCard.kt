package com.khaledhassan.joseph.ui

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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
 * icon, as it appears in Android's list, a switch that shows the real state
 * and moves itself when Android lists the service, and colour - muted while
 * off, the app's green once it is on - carrying the state before any word
 * does. The words are the second layer: short, high contrast, and never the
 * only thing saying what to do.
 *
 * ONE ROW, and that is the correction of 2026-12-23: the first card stacked
 * an icon row, an arrow, a switch and a paragraph, and came to a fifth of the
 * screen for one sentence - over the very list it is asking about. Icon,
 * title, one line, the switch, the close, all on one line: about 70 dp, and
 * it cannot grow with a longer word in either language because the two texts
 * are capped at one and two lines (the test holds both languages to it). The
 * switch keeps its full 48 dp touch target; the card is shorter, not smaller.
 *
 * The switch is a shortcut to the same screen the Settings row opens; the card
 * needs no tap to advance, and its close leaves Android's setting alone.
 *
 * The language is set here rather than taken from the window's context: a
 * window context made from the app's does not carry the language chosen inside
 * Joseph (Language.wrap), and an Arabic app must not get a left-to-right card.
 */
/** The card's node, for the test that holds it to one compact row. */
internal const val GUIDE_CARD_TAG = "permission-guide-card"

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
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .testTag(GUIDE_CARD_TAG),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, if (on || done) lit else MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JosephMark(36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = Strings.get(R.string.settings_stay_running),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = Strings.get(
                            if (on || done) R.string.permissionguide_on else R.string.permissionguide_step,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Spacer(Modifier.width(6.dp))
                Switch(
                    checked = on,
                    onCheckedChange = { onSwitch() },
                    modifier = Modifier
                        .scale(1.25f)
                        .semantics { contentDescription = Strings.get(R.string.settings_stay_running) },
                    colors = SwitchDefaults.colors(checkedTrackColor = lit),
                )
                IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = Strings.get(R.string.permissionguide_close))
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
