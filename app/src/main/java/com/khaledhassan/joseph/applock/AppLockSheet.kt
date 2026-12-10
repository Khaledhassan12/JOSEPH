package com.khaledhassan.joseph.applock

import android.os.CancellationSignal
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.ui.SettingsRow
import com.khaledhassan.joseph.ui.confirm
import com.khaledhassan.joseph.ui.tap
import kotlinx.coroutines.delay

/** How many real answers from the phone fill the ring: two a sensor did not
 *  recognise, and the one that says yes. Not a percentage - a count of things
 *  that actually happened. */
internal const val LOCK_SEGMENTS = 3

/**
 * Turning the lock on, as he wrote it: a sheet that takes the phone's own
 * protection, shows what the phone actually has, and ends with one sentence
 * about what changes and one button that closes it.
 *
 * ONE ROW GOES STRAIGHT IN. A phone with a fingerprint and nothing else has
 * nothing to choose, so the sheet opens on the fingerprint itself rather than
 * on a list of one - and so does a phone with two biometrics, whose one row is
 * "Fingerprint or face" (LockOffer). Two rows - a biometric and the screen
 * lock - and the list comes first. Nothing is offered that the phone does not
 * have (LockMethods).
 *
 * THE PROMPT IS THE PHONE'S. Tapping the mark - or the sheet opening, a moment
 * later, since the user's intent was to turn this on - starts the system's own
 * authentication, and every answer it gives is what moves the fill. Nothing is
 * written to preferences until a real check has come back yes: a phone that
 * cannot authenticate leaves Joseph open rather than locked behind a door with
 * no key (AppLock.KEY_METHOD).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppLockSheet(onLocked: (LockMethod) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val offers = remember(context) { LockMethods.of(context) }
    val haptics = LocalHapticFeedback.current

    var chosen by remember { mutableStateOf(offers.singleOrNull()) }
    var attempts by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var note by remember { mutableIntStateOf(0) }
    var prompt by remember { mutableStateOf<CancellationSignal?>(null) }

    // The sheet closing takes the system prompt with it: a prompt left over an
    // app whose sheet is gone is a dialog with no question behind it.
    DisposableEffect(Unit) { onDispose { prompt?.cancel() } }

    fun ask(method: LockMethod) {
        if (asking || done) return
        asking = true
        note = 0
        prompt = LockPrompt.start(activity, method) { outcome ->
            when (outcome) {
                LockPrompt.Outcome.Verified -> {
                    attempts = LOCK_SEGMENTS
                    asking = false
                    done = true
                }
                // The prompt is still up: the phone is waiting for the next
                // touch, so this one stays counted and nothing else changes.
                LockPrompt.Outcome.Mismatch -> {
                    attempts = (attempts + 1).coerceAtMost(LOCK_SEGMENTS - 1)
                    note = R.string.applock_try_again
                }
                LockPrompt.Outcome.Cancelled -> asking = false
                LockPrompt.Outcome.TooMany -> {
                    asking = false
                    note = R.string.applock_too_many
                }
                LockPrompt.Outcome.Unavailable -> {
                    asking = false
                    note = R.string.applock_unavailable
                }
            }
        }
        if (prompt == null) asking = false
    }

    // Straight in, once the sheet has settled: the tap that opened this was
    // already the user saying yes to the lock.
    LaunchedEffect(chosen) {
        val offer = chosen ?: return@LaunchedEffect
        delay(350)
        ask(offer.method)
    }

    AppLockSheetFrame(onDismiss = onDismiss) {
        AppLockSheetBody(
            offers = offers,
            chosen = chosen,
            filled = attempts,
            done = done,
            asking = asking,
            note = note,
            onPick = { picked ->
                haptics.tap()
                chosen = picked
            },
            onTouch = { haptics.tap(); chosen?.let { ask(it.method) } },
            onGotIt = { haptics.confirm(); chosen?.let { onLocked(it.method) } },
        )
    }
}

/**
 * The sheet's own frame - the window from the bottom, half the screen and
 * draggable - around whatever is drawn in it. Split out so a screen test can
 * draw a state of the sheet with no sensor behind it (AppLockScreenshots).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppLockSheetFrame(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        // Named, so a test can say whether this window was drawn - the one
        // thing the lock has to stop (LocalAppLocked).
        Box(Modifier.testTag(APP_LOCK_SHEET)) { content() }
    }
}

/** The lock's sheet itself, for the tests that must find it, or find it
 *  absent while the app is locked. */
internal const val APP_LOCK_SHEET = "app-lock-sheet"

/**
 * The sheet's body, as it looks - every state of it driven by what is passed
 * in, so the screen tests can draw each one without a sensor
 * (AppLockScreenshots).
 */
@Composable
internal fun AppLockSheetBody(
    offers: List<LockOffer>,
    chosen: LockOffer?,
    filled: Int,
    done: Boolean,
    asking: Boolean,
    @StringRes note: Int,
    onPick: (LockOffer) -> Unit,
    onTouch: () -> Unit,
    onGotIt: () -> Unit,
) {
    if (chosen == null) {
        ChooseBody(offers, onPick)
        return
    }
    FlowBody(
        chosen = chosen,
        progress = filled / LOCK_SEGMENTS.toFloat(),
        done = done,
        asking = asking,
        note = note,
        onTouch = onTouch,
        onGotIt = onGotIt,
    )
}

@Composable
private fun ChooseBody(offers: List<LockOffer>, onPick: (LockOffer) -> Unit) {
    Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
        Text(
            stringResource(R.string.applock_choose_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        if (offers.isEmpty()) {
            Text(
                stringResource(R.string.applock_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
            )
            return@Column
        }
        offers.forEach { offer ->
            SettingsRow(
                title = stringResource(offer.title),
                summary = stringResource(offer.detail),
                leading = {
                    Icon(
                        imageVector = offer.glyph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                onClick = { onPick(offer) },
            )
        }
    }
}

@Composable
private fun FlowBody(
    chosen: LockOffer,
    progress: Float,
    done: Boolean,
    asking: Boolean,
    @StringRes note: Int,
    onTouch: () -> Unit,
    onGotIt: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MethodMark(
            glyph = chosen.glyph,
            progress = progress,
            done = done,
            asking = asking,
            size = 148.dp,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(enabled = !done && !asking, onClick = onTouch),
        )
        Spacer(Modifier.height(16.dp))
        if (!done) {
            Text(
                stringResource(hint(chosen.method)),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            if (note != 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
        AnimatedVisibility(
            visible = done,
            enter = fadeIn() + slideInVertically { it / 3 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(explained(chosen.method)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onGotIt, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.applock_got_it))
                }
            }
        }
    }
}

@StringRes
private fun hint(method: LockMethod): Int = when (method) {
    LockMethod.FINGERPRINT -> R.string.applock_hint_fingerprint
    LockMethod.FACE -> R.string.applock_hint_face
    LockMethod.IRIS -> R.string.applock_hint_iris
    LockMethod.BIOMETRIC -> R.string.applock_hint_biometric
    LockMethod.CREDENTIAL -> R.string.applock_hint_credential
}

@StringRes
private fun explained(method: LockMethod): Int = when (method) {
    LockMethod.FINGERPRINT -> R.string.applock_explained_fingerprint
    LockMethod.FACE -> R.string.applock_explained_face
    LockMethod.IRIS -> R.string.applock_explained_iris
    LockMethod.BIOMETRIC -> R.string.applock_explained_biometric
    LockMethod.CREDENTIAL -> R.string.applock_explained_credential
}
