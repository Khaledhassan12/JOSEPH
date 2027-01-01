package com.khaledhassan.joseph.ui

import android.app.Application
import com.khaledhassan.joseph.recordings.Recording
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the details sheet shows: [recording] as the row it was opened from has
 * it - on the Calls tab that call's name and time - and who "All calls with
 * ..." is about, where the list can be narrowed to them.
 *
 * As they were at the tap, as Share's is: a recording deleted or renamed
 * under the open sheet leaves it as it is.
 */
data class RecordingDetails(
    val recording: Recording,
    /** Who "All calls with ..." is about: null where it is not offered - the
     *  row says nobody, or it would leave the list as it is or with this one
     *  row (worthNarrowing). */
    val person: Person? = null,
)

/**
 * A recording's details, from the player on either tab: the sheet up at once
 * with what the list knows.
 */
internal class Details(
    private val app: Application,
    private val state: MutableStateFlow<UiState>,
) {
    fun open(recording: Recording) {
        val country = phoneCountry(app)
        state.update { it.copy(details = RecordingDetails(recording, person = personOf(recording, it, country))) }
    }

    /** Of the tab the player is open on: the Calls tab has the calls not
     *  recorded, the Recordings tab the messengers'. */
    private fun personOf(recording: Recording, at: UiState, country: String?): Person? =
        Person.of(recording.caller, recording.number, country)?.takeIf { person ->
            when (at.homeTab) {
                HomeTab.RECORDINGS -> worthNarrowing(at.recordings, person) { it.party() }
                HomeTab.CALLS -> worthNarrowing(at.calls, person) { it.party() }
            }
        }

    fun dismiss() {
        state.update { it.copy(details = null) }
    }
}
