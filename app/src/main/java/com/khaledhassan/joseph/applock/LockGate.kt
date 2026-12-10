package com.khaledhassan.joseph.applock

import android.os.CancellationSignal
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.khaledhassan.joseph.R
import kotlinx.coroutines.delay

/**
 * The lock itself: everything Joseph draws, behind the phone's own check.
 *
 * A COVER, NOT A SECOND WINDOW. The app's screens are composed as they always
 * are, and the lock is drawn over them, so coming back from a call recording,
 * a sheet left open, a half-scrolled list - all of it is where it was when the
 * phone says yes. Nothing is torn down to lock and rebuilt to unlock, and no
 * screen has to know the lock exists.
 *
 * THE RECORDER IS NOT BEHIND IT. This is a drawing over one window. The
 * daemon, ReadyService, CallMonitorService, the notifications and the widgets
 * never ask whether the app is locked, so calls record exactly as they do now
 * while the window is shut - which is what the sheet promises in as many
 * words, and the one thing that must not change.
 *
 * WHEN IT LOCKS. On a start of the process (AppLock.open begins false, so a
 * phone that was killed and reopened is locked even where a saved-state bundle
 * says otherwise), and again whenever the app leaves the foreground - except
 * while one of Joseph's own prompts is up, since the system's PIN screen stops
 * the activity it was opened from.
 *
 * AND WHEN THE PHONE CAN NO LONGER ASK. If the protection that was picked is
 * gone - every fingerprint removed, the screen lock taken off - there is
 * nothing left to check against, and the app opens rather than holding someone
 * out of their own recordings for good. An app lock cannot be stronger than
 * the phone's own lock; this is where that is decided, once, when the gate is
 * drawn.
 */
@Composable
internal fun LockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val stored = remember(context) { AppLock.method(context) }
    val offers = remember(context) { LockMethods.of(context) }
    val offer = remember(offers, stored) {
        stored?.let { method ->
            offers.firstOrNull { it.method == method } ?: offers.firstOrNull { it.method.biometric }
        }
    }

    var unlocked by remember { mutableStateOf(offer == null || AppLock.open) }
    var asking by remember { mutableStateOf(false) }
    var note by remember { mutableIntStateOf(0) }
    var prompt by remember { mutableStateOf<CancellationSignal?>(null) }

    fun ask(method: LockMethod) {
        if (asking) return
        asking = true
        note = 0
        prompt = LockPrompt.start(activity, method) { outcome ->
            when (outcome) {
                LockPrompt.Outcome.Verified -> {
                    asking = false
                    AppLock.open = true
                    unlocked = true
                }
                LockPrompt.Outcome.Mismatch -> note = R.string.applock_try_again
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

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (LockPrompt.running == 0) {
            AppLock.open = false
            if (offer != null) unlocked = false
        }
    }

    // The phone's own question as soon as the lock is seen, as a banking app
    // does: the user opened Joseph to use it, and one tap on a button first
    // would only be a second way of saying the same thing.
    LaunchedEffect(unlocked, offer) {
        val lock = offer ?: return@LaunchedEffect
        if (!unlocked) {
            delay(250)
            ask(lock.method)
        }
    }

    DisposableEffect(Unit) { onDispose { prompt?.cancel() } }

    Box(Modifier.fillMaxSize()) {
        // Everything Joseph draws is told whether the lock is over it: a sheet
        // is a window of its own and would paint over the lock rather than
        // under it (LocalAppLocked).
        CompositionLocalProvider(LocalAppLocked provides (!unlocked && offer != null)) {
            content()
        }
        if (!unlocked && offer != null) {
            LockScreen(
                offer = offer,
                asking = asking,
                note = note,
                onUnlock = { ask(offer.method) },
            )
        }
    }
}

/**
 * What the user meets instead of Joseph: the method's mark, the sentence about
 * what is going on, and a button for when the prompt was put away. Opaque, so
 * nothing of the app behind it shows through.
 */
@Composable
internal fun LockScreen(
    offer: LockOffer,
    asking: Boolean,
    @StringRes note: Int,
    onUnlock: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MethodMark(
                glyph = offer.glyph,
                progress = 0f,
                done = false,
                asking = asking,
                size = 140.dp,
                modifier = Modifier.clip(CircleShape).clickable(enabled = !asking, onClick = onUnlock),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.applock_locked_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.applock_locked_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (note != 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = onUnlock, enabled = !asking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.applock_unlock))
            }
        }
    }
}
