package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.LocalLookChoice
import com.khaledhassan.joseph.ui.theme.Look

internal fun lookName(look: Look): String = when (look) {
    Look.MEMO -> Strings.get(R.string.settings_theme_memo)
    Look.DECK -> Strings.get(R.string.settings_theme_deck)
    Look.MULTITRACK -> Strings.get(R.string.settings_theme_multitrack)
}

/** Android's own words: its dark theme guide offers "Light", "Dark" and
 *  "System default (the recommended default option)" (developer.android.com,
 *  Dark theme). "Same as phone" did not fit its button (the user,
 *  2026-10-23). */
internal fun lightDarkWord(lightDark: LightDark): String = when (lightDark) {
    LightDark.PHONE -> Strings.get(R.string.settings_theme_system)
    LightDark.LIGHT -> Strings.get(R.string.settings_theme_light)
    LightDark.DARK -> Strings.get(R.string.settings_theme_dark)
}

/** The same in Settings' summary line, where "Deck · system" said too little. */
internal fun lightDarkSummary(lightDark: LightDark): String = when (lightDark) {
    LightDark.PHONE -> Strings.get(R.string.settings_theme_system_summary)
    else -> lightDarkWord(lightDark).lowercase()
}

/** In the guide's order, the phone's own last. */
private val LIGHT_DARK = listOf(LightDark.LIGHT, LightDark.DARK, LightDark.PHONE)

/** One line each: two read as a paragraph under a button (the user,
 *  2026-10-23). */
private fun blurb(look: Look): String = when (look) {
    Look.MEMO -> Strings.get(R.string.settings_theme_memo_about)
    Look.DECK -> Strings.get(R.string.settings_theme_deck_about)
    Look.MULTITRACK -> Strings.get(R.string.settings_theme_multitrack_about)
}

/**
 * Settings > Theme: the home screen in the look picked, the three looks as
 * connected choices under it, then light or dark the same way - design C of
 * the canvas's "The Theme screen, three ways", the user's choice, 2026-10-23.
 * A choice repaints the app at once (Looks), this screen and its preview
 * included, so the preview is always the look and the mode picked.
 *
 * WHAT THE CARDS DID, AND WHERE EACH NOW IS. A card per look, each a picture
 * of its header, a radio, the name and a line:
 * - which look is picked, and picking one: the look's connected choices,
 *   radios to a screen reader as the cards were;
 * - what each looks like: the preview, of the picked one - drawn by the home
 *   screen's own parts, where the pictures were hand-drawn and had fallen
 *   behind; the others are a tap away, and a tap shows the whole look;
 * - the line about each: under the choices, for the picked one.
 */
@Composable
internal fun ThemeScreen(vm: MainViewModel) {
    val chosen = LocalLookChoice.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.settings_theme_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LookPreview(vm, Modifier.padding(vertical = 4.dp).align(Alignment.CenterHorizontally))
        ConnectedChoices(
            choices = Look.entries,
            selected = chosen.look,
            label = ::lookName,
            onChoose = vm::setLook,
        )
        Text(
            blurb(chosen.look),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        SettingsHeading(Strings.get(R.string.theme_light_or_dark), top = 12.dp)
        ConnectedChoices(
            choices = LIGHT_DARK,
            selected = chosen.lightDark,
            label = ::lightDarkWord,
            onChoose = vm::setLightDark,
        )
        // Said only while it is true: with a Light or Dark of the user's own
        // the app is its own colours and nothing of the wallpaper's, which is
        // the whole reason the two modes exist beside System (the user,
        // 2026-12-01).
        if (chosen.lightDark == LightDark.PHONE) {
            Text(
                stringResource(R.string.theme_colours_from_wallpaper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.settings_theme_follow),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
