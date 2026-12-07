package com.khaledhassan.joseph.recordings

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs

/**
 * Settings' "Merge split calls": whether the recordings list offers to join
 * the parts of one call into a single file.
 *
 * WHY IT IS A CHOICE, AND OFF UNTIL SOMEONE ASKS FOR IT
 *
 * A call arrives as more than one recording only when something went wrong
 * during it: the recorder was lost and started again, or a second call came in
 * while the first was being recorded. Most people never see it, and the way
 * out of it - pick the parts, put them in order, join them - is a second job
 * for a selection toolbar whose first job is deleting. Left always on, that
 * button would sit one tap away from a copy of a recording nobody asked for.
 * So it is off until it is wanted, and the row that turns it on says what it
 * does in two lines: what is joined, in whose order, and that the sound is
 * untouched.
 *
 * WHAT IT DOES, EXACTLY
 *
 * Two or more recordings become one file, in the folder recordings go to, in
 * the order the user puts them in. The parts stay where they are: nothing is
 * moved, nothing is deleted, and nothing is re-encoded - the joined file holds
 * the parts' own Opus packets, one after another (OggJoin), so its sound is
 * the parts' sound, byte for byte.
 */
internal object MergeCallsSetting {

    const val KEY = "merge_split_calls"

    fun of(context: Context): Boolean = Prefs.of(context).getBoolean(KEY, false)

    fun set(context: Context, on: Boolean) {
        Prefs.of(context).edit { putBoolean(KEY, on) }
    }
}
