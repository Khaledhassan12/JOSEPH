package com.khaledhassan.joseph.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.MergeCandidates
import com.khaledhassan.joseph.recordings.MergePlan
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.Recordings

/** How tall a part's waveform is in the sheet: shorter than the 44dp player a
 *  row opens, so the parts stay a list, and tall enough that the played part's
 *  bars and its line can be read. */
private val PartWaveHeight = 24.dp

/**
 * The merge, while it is being arranged: which call it is, the recordings
 * picked, in the order they will play, each one heard or moved or left out on
 * the spot, what the joined file is called, and - folded away - what happens
 * to the parts and whether they go onto a recording that is already there.
 *
 * WHY A SHEET AND NOT A SCREEN
 *
 * It is an action on a selection, not somewhere to go: the list stays behind
 * it, the parts stay picked, and closing it puts the user back where they were
 * with nothing changed. The order is shown as it will be heard - the first one
 * at the top, a number against each - because the one thing someone gets wrong
 * here is which part came first.
 *
 * THE CALL IT IS ABOUT, AT THE TOP
 *
 * The contact's photo, the call's name, and the green "Merged" badge: the same
 * shape the joined recording has in the list once it is made (RecordingRows
 * draws that badge from RecordingMarks.Merged). Someone looking at the sheet
 * sees what they are about to get, not only what they picked.
 *
 * A PART IS SHOWN AS THE LIST SHOWS IT
 *
 * Every part carries its own waveform under its name, the same strip its row
 * in the list carries (RowWaves), with a play/pause key beside it: a part is
 * heard before it is joined, and two parts of one call that read alike are
 * told apart by their shape rather than by their length alone. The part being
 * heard carries the list's player strip instead (WaveformScrubber), so what has
 * played is filled in and a line moves with the sound.
 *
 * SIMPLE FIRST, THE REST FOLDED AWAY
 *
 * Name, order, and Merge are what the sheet is for. What happens to the parts,
 * and adding them to a recording already there, change what the merge does to
 * files the user already has, so they live under "Advanced settings" - shut
 * until it is opened, and saying in one line, while shut, anything set inside
 * that the user would otherwise not see. It opens in the sheet itself, never
 * as another screen.
 *
 * A NAME BEFORE ANYTHING IS JOINED
 *
 * Merge pressed with the name box empty asks first (an M3 dialog) and shows
 * the shape the automatic name takes - the call's own name with the badge -
 * rather than joining a call the user meant to name. Nothing is joined, and
 * nothing is moved, until that is answered.
 *
 * EVERYTHING ON IT IS STATE, NOT LOCAL MEMORY
 *
 * What the user types, which part they left out, what happens to the parts,
 * which recording they are added to, and whether the advanced section is open
 * all live in [MergePlan] and [Merging], held by the ViewModel
 * ([RecordingsList]), so turning the phone, closing the sheet and coming back,
 * or a long join in the background cannot lose them. This file draws that plan
 * and sends taps back to it.
 *
 * WHAT IS NOT HERE
 *
 * Nothing is joined until the button is pressed, and nothing is lost when it
 * is: the parts stay unless the user asked for them to move to Recently
 * deleted, where they can be brought back for thirty days (CallMerge).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MergeSheets(state: UiState, vm: MainViewModel) {
    val merging = state.merging ?: return
    val plan = merging.plan
    val byName = remember(state.recordings) { state.recordings.associateBy { it.name } }
    val rows = plan.order.mapNotNull { byName[it] }
    if (rows.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val busy = merging.busy
    val included = rows.filter { !plan.isExcluded(it.name) }
    val target = plan.target?.let { byName[it] }
    // Everything with this number, so the sheet can offer what it is not
    // already showing. The same answer the toolbar's icon is shown by.
    val everything = remember(state.recordings, rows.firstOrNull()?.name) {
        rows.firstOrNull()?.let { MergeCandidates.sameConversation(state.recordings, it) }.orEmpty()
    }
    val total = included.sumOf { it.durationMillis } + (target?.durationMillis ?: 0L)
    // The call the sheet is about: the part the rest are added to, or the
    // first in the order. The photo and the name at the top are that call's.
    val call = target ?: included.firstOrNull() ?: rows.first()
    val nameField = remember { FocusRequester() }
    // "Type a name" in the dialog: it closes and puts the caret in the box, so
    // the next thing the user does is type rather than hunt for the field.
    LaunchedEffect(merging.nameFocused) {
        if (merging.nameFocused) {
            runCatching { nameField.requestFocus() }
            vm.mergeNameFocusTaken()
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) vm.cancelMerge() }) {
        Column(Modifier.padding(bottom = 16.dp)) {
            MergeHead(call)
            Text(
                Strings.get(R.string.mergesheets_the_order_they_play),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            )
            // The name it will have: the user's words, or the app's own name
            // for the call until they type one (CallMerge.fileName).
            OutlinedTextField(
                value = plan.name,
                onValueChange = { vm.nameMerging(it) },
                enabled = !busy,
                singleLine = true,
                label = { Text(Strings.get(R.string.mergesheets_name)) },
                placeholder = { Text(Strings.get(R.string.mergesheets_name_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 8.dp)
                    .focusRequester(nameField),
            )
            // A long call can be many parts, and the sheet may not grow past
            // the screen: everything that lists or explains scrolls, the
            // button at the bottom does not.
            val parts = rememberScrollState()
            Column(
                Modifier
                    .heightIn(max = 340.dp)
                    .scrollEdges(parts, colour = MaterialTheme.colorScheme.surfaceContainerLow)
                    .verticalScroll(parts),
            ) {
                rows.forEachIndexed { index, recording ->
                    MergePartRow(
                        recording = recording,
                        place = index + 1,
                        first = index == 0,
                        last = index == rows.lastIndex,
                        excluded = plan.isExcluded(recording.name),
                        playing = state.playingName == recording.name,
                        running = state.playing,
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        positionNow = vm::positionNow,
                        onSeek = { vm.seekTo(it) },
                        enabled = !busy,
                        onUp = { haptics.tap(); vm.moveMerging(index, index - 1) },
                        onDown = { haptics.tap(); vm.moveMerging(index, index + 1) },
                        onPlay = { haptics.tap(); vm.playMergingPart(recording) },
                        onLeaveOut = { haptics.toggle(!plan.isExcluded(recording.name)); vm.toggleMergingPart(recording.name) },
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                AdvancedSettings(
                    plan = plan,
                    open = merging.advanced,
                    busy = busy,
                    included = included,
                    target = target,
                    everything = everything,
                    onToggle = { haptics.tap(); vm.toggleMergeAdvanced() },
                    onOriginals = { move ->
                        haptics.toggle(move)
                        vm.setMergingOriginals(if (move) MergePlan.Originals.REMOVE else MergePlan.Originals.KEEP)
                    },
                    onAddToExisting = { on ->
                        haptics.toggle(on)
                        vm.setMergingTarget(if (on) included.firstOrNull()?.name else null)
                    },
                    onPickTarget = { name -> haptics.tap(); vm.setMergingTarget(name) },
                    onEverything = { haptics.tap(); vm.mergeEverythingWithThisNumber() },
                )
            }
            // Why the button cannot be pressed, where that is the case: a
            // disabled button with nothing to explain it is a dead end.
            AnimatedVisibility(
                visible = !plan.canMerge,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                Text(
                    when (plan.blockedBy) {
                        MergePlan.Block.NOTHING_TO_ADD -> Strings.get(R.string.mergesheets_nothing_to_add)
                        MergePlan.Block.NOTHING_LEFT -> Strings.get(R.string.mergesheets_need_two)
                        else -> Strings.get(R.string.mergesheets_need_a_part)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Strings.get(R.string.mergesheets_all_of_them, Recordings.duration(total)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { haptics.confirm(); vm.confirmMerge() },
                    enabled = plan.canMerge && !busy,
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(Strings.get(R.string.mergesheets_merge_n, plan.sources))
                }
            }
            Text(
                if (plan.target != null) {
                    Strings.get(R.string.mergesheets_add_to_what)
                } else if (plan.originals == MergePlan.Originals.KEEP) {
                    Strings.get(R.string.mergesheets_the_parts_stay)
                } else {
                    Strings.get(R.string.mergesheets_move_parts_what)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
            )
        }
    }
    if (merging.askingName) {
        MergeNameQuestion(
            call = call,
            onWrite = vm::writeMergeName,
            onUseCall = vm::useAutomaticName,
            onDismiss = vm::dismissMergeName,
        )
    }
}

/**
 * The call at the top of the sheet: its photo, the call's name, and the green
 * badge the joined recording will carry - the shape of what is being made,
 * before it is made.
 */
@Composable
private fun MergeHead(call: Recording) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CallerAvatar(call.caller, call.callerPhoto, size = 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                Strings.get(R.string.mergesheets_merge_into_one),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    call.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                MergedBadge()
            }
        }
    }
}

/**
 * Merge pressed and the name box empty: what the joined recording will be
 * called, and the two ways on - type a name, or keep the call's own.
 *
 * It is an M3 dialog and not a line under the box because it is the moment
 * before files are written and parts may move: the one point at which the
 * answer can still be changed for free. The row inside is the same shape the
 * list will show - the call's name and the green badge - so "the app's own
 * name" is something seen, not something described.
 */
@Composable
private fun MergeNameQuestion(
    call: Recording,
    onWrite: () -> Unit,
    onUseCall: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.get(R.string.mergesheets_name_needed_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Strings.get(R.string.mergesheets_name_needed_what))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CallerAvatar(call.caller, call.callerPhoto, size = 36.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    call.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                MergedBadge()
                            }
                            Text(
                                call.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onWrite) { Text(Strings.get(R.string.mergesheets_name_needed_write)) }
        },
        dismissButton = {
            TextButton(onClick = onUseCall) { Text(Strings.get(R.string.mergesheets_name_needed_auto)) }
        },
    )
}

/**
 * One part in the order: where it stands, its name, the waveform that tells it
 * from the part above it, a play/pause key to hear it, the two arrows that
 * move it, and the mark that leaves it out.
 *
 * The waveform is the list's own strip (MiniWave over the recording's cached
 * levels), drawn at the same height so the two screens read alike; a part
 * whose levels are not worked out yet draws none rather than a made-up shape.
 * The part being heard draws the list's player instead, with what has played
 * in the accent and a line where it is up to, so it moves as the part plays
 * rather than standing still while the sound goes on (found on 1.17.2,
 * 2026-12-08).
 *
 * Left out, the row fades and its name is struck through rather than
 * disappearing: the part is still there to be put back, and a row that
 * vanished would leave the user wondering whether they had deleted it. Every
 * control says what it does to which part, for TalkBack.
 */
@Composable
private fun MergePartRow(
    recording: Recording,
    place: Int,
    first: Boolean,
    last: Boolean,
    excluded: Boolean,
    playing: Boolean,
    running: Boolean,
    positionMs: Int,
    durationMs: Int,
    positionNow: () -> Int?,
    onSeek: (Int) -> Unit,
    enabled: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onPlay: () -> Unit,
    onLeaveOut: () -> Unit,
) {
    // Fading rather than cutting: the row is still a part of the sheet, and
    // the eye should follow it out rather than see it change colour at once.
    val faded by animateFloatAsState(if (excluded) 0.45f else 1f, tween(160), label = "partFade")
    val wave = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            .animateContentSize()
            .graphicsLayer { alpha = faded },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$place",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp),
            )
            Text(
                recording.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (excluded) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onUp,
                enabled = enabled && !first,
                modifier = Modifier.semantics {
                    contentDescription = Strings.get(R.string.mergesheets_move_up, place)
                },
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
            }
            IconButton(
                onClick = onDown,
                enabled = enabled && !last,
                modifier = Modifier.semantics {
                    contentDescription = Strings.get(R.string.mergesheets_move_down, place)
                },
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            IconButton(
                onClick = onLeaveOut,
                enabled = enabled,
                modifier = Modifier.semantics {
                    contentDescription = Strings.get(
                        if (excluded) R.string.mergesheets_put_back else R.string.mergesheets_leave_out,
                        place,
                    )
                },
            ) {
                Icon(
                    if (excluded) SettingsIcons.Hidden else Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (excluded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }
        // What the part is, in the list's own words - when it was, which way,
        // which SIM - because two parts of one call carry one name.
        Text(
            recording.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 28.dp, end = 4.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onPlay,
                enabled = enabled,
                modifier = Modifier.semantics {
                    contentDescription = Strings.get(
                        if (playing) R.string.mergesheets_stop_part else R.string.mergesheets_play_part,
                        place,
                    )
                },
            ) {
                if (playing) {
                    PauseGlyph(tint = wave, size = 18.dp)
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = wave, modifier = Modifier.size(22.dp))
                }
            }
            val levels = rememberRowLevels(recording)
            Box(Modifier.weight(1f).height(PartWaveHeight)) {
                if (levels != null) {
                    if (playing) {
                        // The list's own player strip, at the sheet's height:
                        // played in the accent, the rest faded, a line where
                        // it is up to - so a part being heard moves with the
                        // sound, and a tap goes to that place.
                        WaveformScrubber(
                            levels = levels,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onDrag = {},
                            onSeek = onSeek,
                            played = wave,
                            rest = wave.copy(alpha = 0.22f),
                            head = wave,
                            playing = running,
                            positionNow = positionNow,
                            height = PartWaveHeight,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        MiniWave(levels, wave, Modifier.fillMaxSize())
                    }
                }
            }
            Text(
                if (excluded) Strings.get(R.string.mergesheets_left_out) else recording.durationLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * What the merge does beyond joining, folded away: what happens to the parts,
 * adding them to a recording already there, and taking in everything with the
 * same number.
 *
 * Shut by default, and saying in one line what is set inside it while it is
 * shut - a switch moved in a folded section is a switch the user cannot see
 * when they press Merge. Opening it is a row of the sheet's own, not another
 * screen: the sheet stays where it is, the parts above it stay in view.
 */
@Composable
private fun AdvancedSettings(
    plan: MergePlan,
    open: Boolean,
    busy: Boolean,
    included: List<Recording>,
    target: Recording?,
    everything: List<Recording>,
    onToggle: () -> Unit,
    onOriginals: (Boolean) -> Unit,
    onAddToExisting: (Boolean) -> Unit,
    onPickTarget: (String) -> Unit,
    onEverything: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                enabled = !busy,
                role = Role.Button,
                onClickLabel = Strings.get(
                    if (open) R.string.mergesheets_advanced_hide else R.string.mergesheets_advanced_show,
                ),
            ) { onToggle() }
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            Icons.Filled.Settings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(Strings.get(R.string.mergesheets_advanced), style = MaterialTheme.typography.bodyLarge)
            Text(
                when {
                    open -> Strings.get(R.string.mergesheets_advanced_what)
                    target != null -> Strings.get(R.string.mergesheets_advanced_onto, target.title)
                    plan.originals == MergePlan.Originals.REMOVE -> Strings.get(R.string.mergesheets_advanced_parts_move)
                    else -> Strings.get(R.string.mergesheets_advanced_none)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
        )
    }
    AnimatedVisibility(
        visible = open,
        enter = fadeIn(tween(160)) + expandVertically(tween(200)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
    ) {
        Column {
            // What happens to the parts: kept, or moved to Recently deleted
            // once - and only once - the joined file is whole.
            SettingSwitch(
                title = Strings.get(R.string.mergesheets_originals),
                value = if (plan.originals == MergePlan.Originals.REMOVE) {
                    Strings.get(R.string.mergesheets_move_parts)
                } else {
                    Strings.get(R.string.mergesheets_keep_parts)
                },
                checked = plan.originals == MergePlan.Originals.REMOVE,
                enabled = !busy,
                onChange = onOriginals,
            )
            AnimatedVisibility(
                visible = plan.originals == MergePlan.Originals.REMOVE,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                Text(
                    Strings.get(R.string.mergesheets_move_parts_what),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                )
            }
            // Adding the parts to a recording already there, instead of
            // making a new file: which recording is picked below.
            SettingSwitch(
                title = Strings.get(R.string.mergesheets_add_to_existing),
                value = target?.title ?: Strings.get(R.string.mergesheets_add_to_which),
                checked = plan.target != null,
                enabled = !busy && included.size >= 1,
                onChange = onAddToExisting,
            )
            AnimatedVisibility(
                visible = plan.target != null,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                Column {
                    Text(
                        Strings.get(R.string.mergesheets_add_to_what),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (candidate in included) {
                            FilterChip(
                                selected = plan.target == candidate.name,
                                onClick = { onPickTarget(candidate.name) },
                                enabled = !busy,
                                label = {
                                    Text(
                                        candidate.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            // Everything else with this number, when there is anything the
            // sheet is not already showing: the same rule the toolbar's icon
            // goes by, asked from inside the sheet.
            AnimatedVisibility(
                visible = everything.size > included.size && !busy,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                TextButton(
                    onClick = onEverything,
                    modifier = Modifier.padding(start = 12.dp),
                ) {
                    Text(Strings.get(R.string.mergesheets_everything_with_this_number))
                }
            }
        }
    }
}

/** A row that says what a switch will do, and does it: the whole row is the
 *  target, so it is not a thumb to hit at 200% text. */
@Composable
private fun SettingSwitch(
    title: String,
    value: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp)
            .alpha(if (enabled) 1f else 0.6f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
