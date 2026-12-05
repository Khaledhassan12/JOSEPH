package com.khaledhassan.joseph.calls

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs

/**
 * Which SIM a call went through, by the name the phone gives it.
 *
 * THE TWO HALVES, AND WHY THEY MEET HERE
 *
 * The call log says which phone account took each call (PHONE_ACCOUNT_ID,
 * read with the call log permission the app already asks for), and says
 * nothing else about it: an id such as "8944...". The name that goes with the
 * id - "Vodafone", "SIM 2" - is Telecom's, and listing the accounts from the
 * app takes READ_PHONE_STATE, which the app does not hold and does not ask
 * for. The recorder, which runs as the shell, can list them, and already does
 * for the "Answer on" choice (CaptureDaemon.sims). So the names are asked of
 * the recorder whenever it is being asked anyway - the Calls tab opening, the
 * answering settings, each call that rings - and kept here, id by id.
 *
 * KEPT, NOT ASKED EACH TIME
 *
 * A call from last month names a SIM that may be out of the phone today, and
 * the recorder lists only the SIMs in it. Kept ids stay, so an old call still
 * says which SIM it was; a newer name for an id replaces the older.
 *
 * ONLY WITH TWO
 *
 * On a phone that has only ever had one SIM, a label says nothing and costs a
 * line of every row, so none is shown until two different SIMs are known.
 * And a call whose account is not one of the kept names says nothing at all:
 * a guess at which SIM it was is worse than a row without one.
 */
object SimNames {

    private const val KEY_NAMES = "sim_names"

    /** Few phones ever hold more than two; each swap of a SIM can add an id. */
    private const val MOST = 12

    /** Id and name, oldest first, one per line: tab between the two. */
    internal fun parse(stored: String?): List<Pair<String, String>> =
        stored.orEmpty().lineSequence().mapNotNull { line ->
            val id = line.substringBefore('\t', "")
            val name = line.substringAfter('\t', "")
            if (id.isBlank() || name.isBlank()) null else id to name
        }.toList()

    internal fun format(names: List<Pair<String, String>>): String =
        names.joinToString("\n") { (id, name) -> "$id\t$name" }

    /** [known] with [seen] taken in: a seen id's name replaces the kept one
     *  and moves to the newest end; the oldest go past [MOST]. Pure. */
    internal fun merged(known: List<Pair<String, String>>, seen: List<Pair<String, String>>): List<Pair<String, String>> {
        val clean = seen.map { (id, name) -> id.trim() to name.trim().replace(Regex("[\\t\\r\\n]+"), " ") }
            .filter { (id, name) -> id.isNotEmpty() && name.isNotEmpty() }
        val taken = clean.map { it.first }.toSet()
        return (known.filterNot { it.first in taken } + clean).takeLast(MOST)
    }

    /** The SIMs the recorder listed, taken in. */
    fun remember(context: Context, listed: List<Pair<String, String>>) {
        if (listed.isEmpty()) return
        val now = merged(parse(Prefs.of(context).getString(KEY_NAMES, null)), listed)
        Prefs.of(context).edit { putString(KEY_NAMES, format(now)) }
    }

    /** Every kept SIM: id to name. */
    fun read(context: Context): Map<String, String> =
        parse(Prefs.of(context).getString(KEY_NAMES, null)).toMap()

    /**
     * The name of the SIM [simId] is, or null: with fewer than two SIMs
     * known, with no id on the call, or with an id not among them. Pure.
     */
    fun nameOf(names: Map<String, String>, simId: String?): String? {
        if (simId == null || names.size < 2) return null
        return names[simId]
    }
}
