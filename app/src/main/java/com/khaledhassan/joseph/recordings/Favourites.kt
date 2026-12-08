package com.khaledhassan.joseph.recordings

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs
import com.khaledhassan.joseph.calls.CallHistory
import com.khaledhassan.joseph.calls.PhoneNumbers
import java.util.Locale

/**
 * Joseph's own favourites: the star on a row, and what the Favourites chip
 * narrows to.
 *
 * Kept by the number, not by the recording - a favourite is a person, and
 * every call with them wears the star - and by the caller's name where the
 * call log gave no number (a messenger call whose file names who it was).
 * Not by the file name: that changes with the folder and with the naming
 * setting, and the mark has to outlive both.
 *
 * Three answers for each key, because the address book's star is the default
 * and the user's own tap has to beat it from then on: marked, taken off by
 * hand, or never touched - [answers] holding only the first two. A tap that
 * turns the star off stays off, even where the contact is starred in the
 * phone; a key nobody has touched follows the address book.
 */
internal object Favourites {
    private const val KEY = "favourite_keys"
    private const val MARKED = "1:"
    private const val CLEARED = "0:"

    /** What Joseph keeps a favourite by: the number's digits, or the caller's
     *  name in lower case. Null where neither is known - a call with nothing
     *  that says who it was with has nothing to be a favourite of, and its row
     *  shows no star to tap. */
    fun key(number: String?, caller: String?): String? {
        PhoneNumbers.digits(number)?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }?.let { return "n:$it" }
        val name = caller?.trim().orEmpty()
        if (name.isEmpty()) return null
        // A caller written as a number - no contact to put a name to it - is
        // the number, so the mark follows the person and not the spelling.
        val asNumber = if (name.none { it.isLetter() }) PhoneNumbers.digits(name)?.filter { it.isDigit() } else null
        if (!asNumber.isNullOrEmpty()) return "n:$asNumber"
        return "c:${name.lowercase(Locale.ROOT)}"
    }

    /** Joseph's own answer for each key: true marked, false taken off by hand.
     *  A key that is not here has never been touched, and follows the address
     *  book. */
    fun answers(context: Context): Map<String, Boolean> =
        (Prefs.of(context).getStringSet(KEY, emptySet()) ?: emptySet()).mapNotNull { entry ->
            val marked = when {
                entry.startsWith(MARKED) -> true
                entry.startsWith(CLEARED) -> false
                else -> return@mapNotNull null
            }
            entry.substring(2) to marked
        }.toMap()

    /** The star a row shows: Joseph's own answer where there is one, else the
     *  address book's. */
    fun shown(answer: Boolean?, addressBook: Boolean): Boolean = answer ?: addressBook

    /** Mark this key, or take the mark off by hand. One write of the
     *  preferences, and the answer kept either way it went. */
    @Synchronized
    fun mark(context: Context, key: String, marked: Boolean) {
        // THE ENTRY IS ONE STRING BEFORE THE SET SEES IT. A set handed "1:" and
        // the key one at a time keeps two elements - "1:" alone, which
        // answers() reads as the key "", and the bare key, which it skips - so
        // the star drew from the tap but was never in the file that the next
        // start reads. That is what 1.16.1 shipped and 1.17.0 carried.
        val entry = (if (marked) MARKED else CLEARED) + key
        // And what that write left behind - a bare key, a bare "1:" - is an
        // answer for nobody (answers() skips it), so it goes now rather than
        // being carried forward for ever.
        val entries = (Prefs.of(context).getStringSet(KEY, emptySet()) ?: emptySet())
            .filter { it.length > 2 && (it.startsWith(MARKED) || it.startsWith(CLEARED)) }
            .filterNot { it.substring(2) == key }
            .toSet()
        Prefs.of(context).edit { putStringSet(KEY, entries + entry) }
    }

    /** [calls] with the star each shows: Joseph's own answer, else the address
     *  book's - the rule a recording's row draws by (RecordingMarks), so the
     *  Favourites chip on the Calls tab narrows to what the star says there. */
    fun onto(context: Context, calls: List<CallHistory.Call>): List<CallHistory.Call> {
        val answers = answers(context)
        if (answers.isEmpty()) return calls
        return calls.map { call ->
            call.copy(favorite = shown(answers[key(call.number, call.label)], call.favorite))
        }
    }
}
