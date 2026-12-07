package com.khaledhassan.joseph.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

/**
 * The merge, while it is being arranged: the recordings picked, in the order
 * they will play, each one played, moved or left out on the spot, what the
 * joined file is called, what happens to the parts, and whether the parts are
 * added to a recording that is already there.
 *
 * WHY A SHEET AND NOT A SCREEN
 *
 * It is an action on a selection, not somewhere to go: the list stays behind
 * it, the parts stay picked, and closing it puts the user back where they were
 * with nothing changed. The order is shown as it will be heard - the first one
 * at the top, a number against each - because the one thing someone gets wrong
 * here is which part came first.
 *
 * EVERYTHING ON IT IS STATE, NOT LOCAL MEMORY
 *
 * What the user types, which part they left out, what happens to the parts and
 * which recording they are added to all live in [MergePlan], held by the
 * ViewModel ([RecordingsList]), so turning the phone, closing the sheet and
 * coming back, or a long join in the background cannot lose them. This file
 * draws that plan and sends taps back to it.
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

    ModalBottomSheet(onDismissRequest = { if (!busy) vm.cancelMerge() }) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                Strings.get(R.string.mergesheets_merge_into_one),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
            )
            Text(
                Strings.get(R.string.mergesheets_the_order_they_play),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            // The name it will have, before it is made: the app's own name for
            // the call until the user types one (CallMerge.fileName).
            OutlinedTextField(
                value = plan.name,
                onValueChange = { vm.nameMerging(it) },
                enabled = !busy,
                singleLine = true,
                label = { Text(Strings.get(R.string.mergesheets_name)) },
                placeholder = { Text(Strings.get(R.string.mergesheets_name_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            // A long call can be many parts, and the sheet may not grow past
            // the screen: everything that lists or explains scrolls, the
            // button at the bottom does not.
            Column(
                Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                rows.forEachIndexed { index, recording ->
                    MergeRow(
                        recording = recording,
                        place = index + 1,
                        first = index == 0,
                        last = index == rows.lastIndex,
                        excluded = plan.isExcluded(recording.name),
                        playing = state.playingName == recording.name,
                        enabled = !busy,
                        onUp = { haptics.tap(); vm.moveMerging(index, index - 1) },
                        onDown = { haptics.tap(); vm.moveMerging(index, index + 1) },
                        onPlay = { haptics.tap(); vm.playMergingPart(recording) },
                        onLeaveOut = { haptics.toggle(!plan.isExcluded(recording.name)); vm.toggleMergingPart(recording.name) },
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                // What happens to the parts: kept, or moved to Recently
                // deleted once - and only once - the joined file is whole.
                SettingSwitch(
                    title = Strings.get(R.string.mergesheets_originals),
                    value = if (plan.originals == MergePlan.Originals.REMOVE) {
                        Strings.get(R.string.mergesheets_move_parts)
                    } else {
                        Strings.get(R.string.mergesheets_keep_parts)
                    },
                    checked = plan.originals == MergePlan.Originals.REMOVE,
                    enabled = !busy,
                    onChange = { move ->
                        haptics.toggle(move)
                        vm.setMergingOriginals(if (move) MergePlan.Originals.REMOVE else MergePlan.Originals.KEEP)
                    },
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
                    onChange = { on ->
                        haptics.toggle(on)
                        vm.setMergingTarget(if (on) included.firstOrNull()?.name else null)
                    },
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
                                    onClick = { haptics.tap(); vm.setMergingTarget(candidate.name) },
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
                // sheet is not already showing: the same rule the toolbar's
                // icon goes by, asked from inside the sheet.
                AnimatedVisibility(
                    visible = everything.size > included.size && !busy,
                    enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                ) {
                    TextButton(
                        onClick = { haptics.tap(); vm.mergeEverythingWithThisNumber() },
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        Text(Strings.get(R.string.mergesheets_everything_with_this_number))
                    }
                }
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
}

/**
 * One part in the order: where it stands, when it was, a play button to hear
 * it before joining it, the two arrows that move it, and the mark that leaves
 * it out.
 *
 * Left out, the row fades and its name is struck through rather than
 * disappearing: the part is still there to be put back, and a row that vanished
 * would leave the user wondering whether they had deleted it. Every control
 * says what it does to which part, for TalkBack.
 */
@Composable
private fun MergeRow(
    recording: Recording,
    place: Int,
    first: Boolean,
    last: Boolean,
    excluded: Boolean,
    playing: Boolean,
    enabled: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onPlay: () -> Unit,
    onLeaveOut: () -> Unit,
) {
    // Fading rather than cutting: the row is still a part of the sheet, and
    // the eye should follow it out rather than see it change colour at once.
    val faded by animateFloatAsState(if (excluded) 0.45f else 1f, tween(160), label = "partFade")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
            .animateContentSize()
            .graphicsLayer { alpha = faded },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$place",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(28.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                recording.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (excluded) TextDecoration.LineThrough else null,
            )
            Text(
                if (excluded) Strings.get(R.string.mergesheets_left_out) else recording.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
            Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
        }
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
                if (excluded) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = null,
                tint = if (excluded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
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
