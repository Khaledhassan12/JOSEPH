package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.Recordings

/**
 * The merge, while it is being arranged: the recordings picked, in the order
 * they will play, each one moved by the arrows beside it, and one button that
 * joins them.
 *
 * WHY A SHEET AND NOT A SCREEN
 *
 * It is an action on a selection, not somewhere to go: the list stays behind
 * it, the parts stay picked, and closing it puts the user back where they were
 * with nothing changed. The order is shown as it will be heard - the first one
 * at the top, a number against each - because the one thing someone gets wrong
 * here is which part came first.
 *
 * Nothing is joined until the button is pressed, and nothing is lost when it
 * is: the parts stay, and the joined recording is a new one (CallMerge).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MergeSheets(state: UiState, vm: MainViewModel) {
    val merging = state.merging ?: return
    val byName = remember(state.recordings) { state.recordings.associateBy { it.name } }
    val rows = merging.names.mapNotNull { byName[it] }
    if (rows.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    ModalBottomSheet(onDismissRequest = { if (!merging.busy) vm.cancelMerge() }) {
        Column(Modifier.padding(bottom = 24.dp)) {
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
            // A long call can be many parts, and a sheet may not grow past the
            // screen: the rows scroll, the button below them does not.
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                rows.forEachIndexed { index, recording ->
                    MergeRow(
                        recording = recording,
                        place = index + 1,
                        first = index == 0,
                        last = index == rows.lastIndex,
                        enabled = !merging.busy,
                        onUp = { haptics.tap(); vm.moveMerging(index, index - 1) },
                        onDown = { haptics.tap(); vm.moveMerging(index, index + 1) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Strings.get(R.string.mergesheets_all_of_them, Recordings.duration(rows.sumOf { it.durationMillis })),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { haptics.confirm(); vm.confirmMerge() },
                    enabled = !merging.busy,
                ) {
                    if (merging.busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(Strings.get(R.string.mergesheets_merge_n, rows.size))
                }
            }
            Text(
                Strings.get(R.string.mergesheets_the_parts_stay),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
            )
        }
    }
}

/** One part in the order: where it stands, when it was, and the two arrows
 *  that move it. The arrows are the only way to reorder, so each one says
 *  what it does to which part, for TalkBack. */
@Composable
private fun MergeRow(
    recording: Recording,
    place: Int,
    first: Boolean,
    last: Boolean,
    enabled: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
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
            )
            Text(
                recording.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    }
}
