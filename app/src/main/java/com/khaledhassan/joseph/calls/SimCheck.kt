package com.khaledhassan.joseph.calls

/**
 * The "SIM check" line of the call report: what the recorder lists and what
 * the call log says, side by side, so one screenshot shows why a row has no
 * SIM name. Counts and the last four characters of each id, nothing else:
 * no number, no name of a person, no whole id.
 */
internal object SimCheck {

    /** The id's last four characters, "none" for no id. */
    internal fun tail(id: String?): String = when {
        id.isNullOrBlank() -> "none"
        id.length <= 4 -> "..." + id.last()
        else -> "..." + id.takeLast(4)
    }

    /**
     * Pure. [listed]: the recorder's SIM ids, null when it did not answer.
     * [kept]: the ids kept from earlier. [logged]: the account id of the
     * newest calls in the log (null for a call without one).
     */
    internal fun line(listed: List<String>?, kept: Map<String, String>, logged: List<String?>): String {
        val recorder = when {
            listed == null -> "recorder did not answer"
            listed.isEmpty() -> "recorder lists 0"
            else -> "recorder lists ${listed.size} (" + listed.joinToString(", ") { tail(it) } + ")"
        }
        val matched = logged.count { it != null && SimNames.nameOf(kept, it) != null }
        val log = if (logged.isEmpty()) "call log: no calls read" else
            "call log ids of the last ${logged.size} calls: " + logged.joinToString(", ") { tail(it) } +
                "; named $matched of ${logged.size}"
        return "SIM check: $recorder; kept ${kept.size}; $log"
    }
}
