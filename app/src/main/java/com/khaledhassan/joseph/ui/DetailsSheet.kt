package com.khaledhassan.joseph.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.AppFile
import com.khaledhassan.joseph.recordings.FolderDocument
import com.khaledhassan.joseph.recordings.MediaStoreItem
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.RecordingStore
import com.khaledhassan.joseph.text.capitalFirst
import com.khaledhassan.joseph.text.dotted
import com.khaledhassan.joseph.text.leftToRight
import com.khaledhassan.joseph.text.strung
import com.khaledhassan.joseph.text.whole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What a recording is: who and when, its length and size, its sound, its file
 * and folder - from the player's ⓘ on either tab, so drawn by AppScaffold as
 * Share's sheet is. Facts to read, and one thing to tap: all calls with that
 * person, right under who it was, where a short screen has it in sight too. A
 * tap on it closes the sheet, as one on an action in a sheet does.
 *
 * Open to its whole height at once, where Material stops at half the screen:
 * the one action there is at the top either way, and on a short screen the
 * last lines would sit below the edge with nothing to say so. Taller than the
 * screen, it scrolls.
 */
@Composable
internal fun DetailsSheet(state: UiState, vm: MainViewModel) {
    // Given only what it shows: the state comes three times a second while a
    // recording plays, and is not drawn again for that.
    state.details?.let { details ->
        DetailsSheet(
            details,
            state.folder,
            onClose = { vm.dismissDetails() },
            onAllCalls = { person -> vm.showCallsWith(person, details.recording) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsSheet(
    details: RecordingDetails,
    folder: String,
    onClose: () -> Unit,
    onAllCalls: (Person) -> Unit,
) {
    val recording = details.recording
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(
                    whole(detailsTitle(recording)),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                otherNumber(recording)?.let { About(whole(it)) }
                detailsLine(recording).takeIf { it.isNotEmpty() }?.let { About(it) }
            }
            details.person?.let { person -> AllCalls(person) { onAllCalls(person) } }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Fact(Strings.get(R.string.details_length), whole(recording.durationLabel))
                Fact(Strings.get(R.string.details_size), whole(recording.sizeLabel))
                Fact(Strings.get(R.string.details_file), leftToRight(recording.name))
                Fact(Strings.get(R.string.details_folder), folderOf(recording, folder))
            }
        }
    }
}

/** "All calls with Olivia Bennett", from edge to edge, its icon under the
 *  title's first letter. A long name wraps: it is the whole of it here. */
@Composable
private fun AllCalls(person: Person, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { haptics.tap(); onClick() }
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val tint = MaterialTheme.colorScheme.primary
        Icon(
            Icons.AutoMirrored.Filled.List,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            Strings.get(R.string.details_all_calls, person.caller),
            style = MaterialTheme.typography.labelLarge,
            color = tint,
        )
    }
}

/** A line under the title that says by itself what it is. */
@Composable
private fun About(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = 2.dp),
)

/** One fact under its name, read out as one. */
@Composable
private fun Fact(name: String, value: String) = Column(
    Modifier.padding(top = 14.dp).semantics(mergeDescendants = true) { },
) {
    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyLarge)
}

/** Who the call was with; with nobody known when it was, as the row has it -
 *  with its year. */
internal fun detailsTitle(recording: Recording): String = recording.caller ?: whenWas(recording)

/** The number, where the title is a name and not the number itself. */
internal fun otherNumber(recording: Recording): String? =
    recording.number?.takeIf { recording.caller?.let { name -> !onlyANumber(name) } ?: true }

/** What the row says with its icons, in words: "Phone call · Incoming · 21 Oct
 *  2026, 16:02". Nothing the title says already, and nothing guessed. */
internal fun detailsLine(recording: Recording): String = dotted(
    listOfNotNull(
        Strings.get(R.string.row_phone_call).takeIf { recording.app == null },
        // "Viber call" says the app already.
        recording.app?.takeIf { recording.caller != it },
        (if (recording.incoming) Strings.get(R.string.row_incoming) else Strings.get(R.string.row_outgoing))
            .takeIf { recording.directionKnown },
        Strings.get(R.string.row_message).takeIf { recording.message },
        whenWas(recording).takeIf { recording.caller != null },
        recording.partOf?.let { Strings.get(R.string.row_part, it.index, it.of) },
    ),
)

/** The language Joseph is in now, for a date's month names and a number's
 *  digits - the one his words are in, not the phone's. */
private val detailsLocale: Locale
    get() = if (Strings.isArabic()) Locale("ar") else Locale.ENGLISH

/** When the call was, with the year, which no list says; of a file Joseph did
 *  not name, the file's own time as the list has it. */
private fun whenWas(recording: Recording): String {
    val at = recording.shownAt ?: recording.startedAtMillis ?: return recording.whenLabel
    val locale = detailsLocale
    val day = SimpleDateFormat("d MMM yyyy", locale).format(Date(at))
    return Strings.get(R.string.date_day_and_time, day, SimpleDateFormat("HH:mm", locale).format(Date(at)))
}

/** Where the file is, as Settings names the place: [chosen] is the folder the
 *  user chose, the one folder of theirs the lists show. */
internal fun folderOf(recording: Recording, chosen: String): String = when (recording.location) {
    is MediaStoreItem -> leftToRight(RecordingStore.relativePath())
    // A folder that gives no name is "the folder you chose", in words.
    is FolderDocument -> capitalFirst(chosen)
    is AppFile -> Strings.get(R.string.details_own_storage)
    // A place Joseph has no name for: the folder the user chose, if any.
    else -> capitalFirst(chosen)
}
