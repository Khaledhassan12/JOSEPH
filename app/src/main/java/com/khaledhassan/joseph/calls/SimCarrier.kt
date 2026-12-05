package com.khaledhassan.joseph.calls

import androidx.annotation.DrawableRes
import com.khaledhassan.joseph.R

/**
 * The mobile carriers of Egypt whose mark is drawn beside a SIM's name.
 *
 * The name is the one the phone gives the SIM, so it is whatever the user or
 * the carrier typed: "Vodafone", "vodafone EG", "Orange - 2", "WE". It is
 * matched by its words, never by letters inside a word, so that a SIM called
 * "Owen" is not taken for WE. A name that is none of these has no mark and
 * shows the card icon it always has: a guess at the carrier would put the
 * wrong company's mark on a call.
 *
 * The marks belong to their owners; see NOTICE.md.
 */
enum class SimCarrier(@DrawableRes val logo: Int) {
    VODAFONE(R.drawable.sim_logo_vodafone),
    ORANGE(R.drawable.sim_logo_orange),
    WE(R.drawable.sim_logo_we),
    ETISALAT(R.drawable.sim_logo_etisalat);

    companion object {
        private val SPLIT = Regex("[^\\p{L}\\p{N}&]+")

        /** The carrier [simName] names, or null. Pure. */
        fun of(simName: String): SimCarrier? {
            val words = simName.lowercase().split(SPLIT).filter { it.isNotEmpty() }
            val text = words.joinToString(" ")
            return when {
                "vodafone" in words -> VODAFONE
                "orange" in words || "mobinil" in words -> ORANGE
                "etisalat" in words || "e&" in words || "e&" == text -> ETISALAT
                "we" in words || "telecom egypt" in text -> WE
                else -> null
            }
        }
    }
}
