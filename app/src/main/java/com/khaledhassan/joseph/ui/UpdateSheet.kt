package com.khaledhassan.joseph.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.khaledhassan.joseph.update.UpdateDownload
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.khaledhassan.joseph.language.Language
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.update.Release
import com.khaledhassan.joseph.update.ReleaseLine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings' Check Updates, as a sheet from the bottom: the app's own icon, the
 * version that is running and the one that is waiting, what the release says,
 * how big it is and when it was published - and, at the foot, the one button
 * that downloads it and then installs it.
 *
 * ONE BUTTON FOR THE WHOLE THING, as asked: Install Joseph starts the download,
 * the same button with the same words finishes it, and its label says what it
 * is doing in between rather than turning into a second control. The bar under
 * it is the download's own progress, read from the download itself, so a download
 * that was interrupted and carried on shows where it really is.
 *
 * IT NEVER LIES ABOUT STATE. Three different silences look alike from outside
 * - not asked yet, asked and nothing newer, asked and no answer - and the sheet
 * words each of them differently, because "You have the newest version" on a
 * phone with no network is the one thing this must not say.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateSheet(state: UiState, vm: MainViewModel) {
    val update = state.update
    val release = update.release
    val haptics = LocalHapticFeedback.current

    // Held open while it downloads: the swipe, the tap outside and the back
    // gesture are all refused, so nothing can interrupt the download. The
    // lock is read through rememberUpdatedState because the sheet state keeps
    // the lambda it was first given.
    val locked = update.locked
    val lockedNow by rememberUpdatedState(locked)
    ModalBottomSheet(
        onDismissRequest = vm::closeUpdateSheet,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target -> !(lockedNow && target == SheetValue.Hidden) },
        ),
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !locked),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            // The version running: the one Settings' About row shows, read
            // off the package manager (Reading), and the controller's own
            // reading of it when that has not landed yet.
            Header(update, release, state.appVersion.ifBlank { update.installedVersion }, pulse = locked)

            when {
                release != null -> ReleaseBody(
                    release,
                    skipped = update.skipped,
                    notesMax = if (locked) 110.dp else 220.dp,
                )
                update.checking -> Waiting()
                update.failed -> Text(
                    stringResource(R.string.update_check_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 20.dp),
                )
                else -> Column(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.settings_up_to_date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 20.dp),
                    )
                    // What Settings is opened to read later, in the same short
                    // form: the newest few versions and one line each.
                    if (update.recent.isNotEmpty()) {
                        CompactLines(update.recent, stringResource(R.string.update_recent_changes), top = 16.dp)
                    }
                }
            }

            val progress = update.download
            if (release != null && (update.phase == UpdatePhase.DOWNLOADING)) {
                DownloadProgress(progress)
                Text(
                    stringResource(R.string.update_locked_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val note = when (update.phase) {
                UpdatePhase.CANCELLED -> R.string.update_cancelled_note
                UpdatePhase.ERROR -> UpdateWords.failure(update.download?.failure)
                UpdatePhase.DONE -> R.string.update_status_done
                else -> null
            }
            if (release != null && note != null) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (update.phase == UpdatePhase.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(top = 16.dp),
                )
            }

            if (release != null && update.cannotInstall) {
                Text(
                    stringResource(R.string.update_allow_installs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }

            if (release != null && update.signatureDiffers) {
                Text(
                    stringResource(R.string.update_signature_differs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }

            Button(
                onClick = {
                    haptics.tap()
                    if (release == null) vm.checkForUpdates() else vm.installUpdate()
                },
                // Off, and out of the focus order, from the tap that starts the
                // download until it ends: no second tap, no second download.
                enabled = if (release != null) !locked else !update.checking,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
                    .height(52.dp)
                    .focusProperties { canFocus = !locked },
            ) {
                Text(buttonWords(update, release))
            }

            if (locked) {
                TextButton(
                    onClick = {
                        haptics.tap()
                        vm.minimizeUpdate()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(SettingsIcons.Minimize, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.update_minimize),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            // On a finished download, and on a failure that can be carried on
            // from the bytes already here: the way to the file again without
            // hunting for it (Khaled, 2026-12-07). A file that came down wrong
            // is not one of those - it was deleted, so the button above says
            // Download again itself, and a second one would be the same tap
            // twice.
            if (release != null && release.hasApk &&
                (
                    update.phase == UpdatePhase.DONE ||
                        (update.phase == UpdatePhase.ERROR &&
                            update.download?.failure != UpdateDownload.Failure.CORRUPT)
                    )
            ) {
                TextButton(
                    onClick = {
                        haptics.tap()
                        vm.downloadUpdateAgain()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(SettingsIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.update_download_again),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            if (release != null && !release.hasApk) {
                TextButton(
                    onClick = { vm.openUrl(release.pageUrl) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(SettingsIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.update_open_on_github),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** The icon, Joseph with the new version, and the two versions side by side:
 *  what is on the phone, and what it would become. */
@Composable
private fun Header(update: UpdateUi, release: Release?, installed: String, pulse: Boolean) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The app's own icon, read off the package manager like any app's is
        // (rememberAppIcon): the same picture the notification shows.
        val icon = rememberAppIcon(listOf(context.packageName), 56.dp)
        // While it downloads the icon breathes, slowly: the sheet is alive
        // and busy, not frozen.
        val breath by rememberInfiniteTransition(label = "breath").animateFloat(
            initialValue = 1f,
            targetValue = if (pulse) 1.08f else 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "breath",
        )
        Box(Modifier.size(56.dp).graphicsLayer { scaleX = breath; scaleY = breath }.clip(RoundedCornerShape(16.dp))) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (release != null) {
                    stringResource(R.string.update_title, release.versionName)
                } else {
                    stringResource(R.string.settings_check_updates)
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                if (release != null) {
                    // The difference between the two, in the words of the
                    // language: "1.8.1 → 1.9.0" reads backwards in Arabic.
                    stringResource(R.string.update_versions, installed, release.versionName)
                } else {
                    stringResource(R.string.update_you_have, installed)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the release says, and the two facts about the file: its size and when
 *  it was published. The notes scroll in a box of their own - a release can be
 *  a page long, and the button must stay reachable under it. */
@Composable
private fun ReleaseBody(release: Release, skipped: List<ReleaseLine>, notesMax: Dp) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(stringResource(R.string.update_whats_new), style = MaterialTheme.typography.titleSmall)
        // The notes scroll in a box of their own, and the box says so: while
        // there is more below the edge, the last line fades into the sheet, so
        // a release cut at the bottom reads as a page to scroll rather than a
        // sentence that stopped (review, 2026-12-07).
        val scroll = rememberScrollState()
        Box {
            Text(
                if (release.notes.isBlank()) AnnotatedString(stringResource(R.string.update_no_notes)) else ReleaseNotesText.render(ReleaseNotesText.forLanguage(release.notes, Language.isArabic(LocalContext.current))),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(max = notesMax)
                    .verticalScroll(scroll),
            )
            if (scroll.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ModalBottomSheetDefaults.ContainerColor),
                            ),
                        ),
                )
            }
        }
        val facts = listOfNotNull(
            release.apkSize.takeIf { it > 0 }?.let { stringResource(R.string.update_size, megabytes(it)) },
            release.publishedAt.takeIf { it > 0 }?.let {
                stringResource(R.string.update_published, publishedOn(it, Language.nameLocale(LocalContext.current)))
            },
        )
        if (facts.isNotEmpty()) {
            Text(
                facts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        // The versions this phone never ran, one line each: a phone that
        // jumped from 1.12 to 1.15 sees what it missed, briefly.
        if (skipped.isNotEmpty()) {
            CompactLines(skipped, stringResource(R.string.update_also_new), top = 16.dp)
        }
    }
}

/**
 * A version and one line about it, each: what a phone that jumped versions
 * missed, and what Settings shows when there is nothing to install. Short on
 * purpose - the whole changelog is on the release's own page.
 */
@Composable
private fun CompactLines(lines: List<ReleaseLine>, heading: String, top: Dp) {
    val arabic = Language.isArabic(LocalContext.current)
    Column(Modifier.fillMaxWidth().padding(top = top)) {
        Text(heading, style = MaterialTheme.typography.titleSmall)
        for (line in lines) {
            val said = line.line(arabic)
            if (said.isBlank()) continue
            Text(
                stringResource(R.string.update_line, line.versionName, said),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** A look in flight: the row under the header says so with a spinner beside
 *  it, as the app says anything that is being worked out. */
@Composable
private fun Waiting() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            stringResource(R.string.settings_checking_for_updates),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The download inside the sheet: a bar that moves with the real bytes, a
 * shimmer running along what is filled, the percentage counting up, the size,
 * and a line of words that changes as it goes (starting, early, halfway,
 * almost, waiting for a connection). Every number here is the download's own;
 * nothing is invented to look busy, and the bar has no end only while the size
 * is not yet known.
 */
@Composable
private fun DownloadProgress(progress: UpdateDownload.State?) {
    val known = progress != null && progress.total > 0 && progress.done > 0
    val paused = progress?.status == UpdateDownload.Status.PAUSED
    val fraction by animateFloatAsState(
        targetValue = progress?.fraction ?: 0f,
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "fraction",
    )
    val shown by animateIntAsState(
        targetValue = ((progress?.fraction ?: 0f) * 100).toInt().coerceIn(0, 100),
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "percent",
    )
    val shimmer by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f,
        targetValue = SHIMMER_PX,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "shimmer",
    )
    val base = if (paused) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
    val glint = MaterialTheme.colorScheme.onPrimary.copy(alpha = if (paused) 0f else 0.45f)

    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("$shown%", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            if (known && progress != null) {
                Text(
                    stringResource(R.string.update_progress_size, megabytes(progress.done), megabytes(progress.total)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (known || paused) {
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(base, glint.compositeOver(base), base),
                                startX = shimmer,
                                endX = shimmer + SHIMMER_PX,
                                tileMode = TileMode.Repeated,
                            ),
                        ),
                )
            }
        } else {
            // The size is not known yet: a bar that only says "working".
            LinearProgressIndicator(modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)))
        }
        AnimatedContent(
            targetState = UpdateWords.status(progress),
            transitionSpec = {
                (slideInVertically { it / 2 } + fadeIn(tween(250))) togetherWith
                    (slideOutVertically { -it / 2 } + fadeOut(tween(200)))
            },
            label = "status",
            modifier = Modifier.padding(top = 10.dp),
        ) { words ->
            Text(
                stringResource(words),
                style = MaterialTheme.typography.bodyMedium,
                color = if (paused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One period of the shimmer along the bar, in pixels. */
private const val SHIMMER_PX = 320f

/** The one button's words, which say what the next tap does. */
@Composable
private fun buttonWords(update: UpdateUi, release: Release?): String {
    val progress = update.download
    return when {
        release == null && update.checking -> stringResource(R.string.update_checking)
        release == null && update.failed -> stringResource(R.string.update_try_again)
        release == null -> stringResource(R.string.settings_up_to_date)
        update.phase == UpdatePhase.DOWNLOADING || update.phase == UpdatePhase.MINIMIZED ->
            stringResource(R.string.update_downloading, percent(progress?.fraction ?: 0f))
        // A file that came down wrong is gone, so there is nothing to carry
        // on from: the failure's own words say Download again, and the button
        // says what the words say.
        update.phase == UpdatePhase.ERROR && update.download?.failure == UpdateDownload.Failure.CORRUPT ->
            stringResource(R.string.update_download_again)
        update.phase == UpdatePhase.ERROR -> stringResource(R.string.update_try_again)
        else -> stringResource(R.string.update_install)
    }
}

/** 42 for 0.42, in Latin digits in every language (Locale.US), as every number
 *  the app prints. */
private fun percent(fraction: Float): String = "%d".format(Locale.US, (fraction * 100).toInt().coerceIn(0, 100))

/** "22" for 22.5 MB: about is enough, and a decimal point is not. */
private fun megabytes(bytes: Long): String = "%d".format(Locale.US, bytes / (1024 * 1024))

/** The date a release was published: the month's name in the language the app
 *  is shown in, and the digits Latin in both (Language.nameLocale), as every
 *  date the rows show is - the looks' fonts have no Arabic-Indic digits. */
private fun publishedOn(millis: Long, names: Locale): String =
    SimpleDateFormat("d MMM yyyy", names).format(Date(millis))
