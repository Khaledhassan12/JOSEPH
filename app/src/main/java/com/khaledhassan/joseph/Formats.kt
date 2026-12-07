package com.khaledhassan.joseph

import java.util.Locale

// Two small formats the app prints in several places, each written once, so
// that a change made to one copy cannot miss the others. Pure: compiled and
// tested on its own in app/pure-tests.

/**
 * The digits [hex] writes with, lower case: `String.format` a byte was a
 * formatter and a string for each one, and these run over a handshake's
 * nonce, a file name's hash, a signature - 32 bytes at a time, on the
 * recorder's own path and in every update check.
 */
private const val HEX = "0123456789abcdef"

/** [bytes] in lower-case hex, two digits each: a token, a ticket, the start
 *  of a hash. */
internal fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
    for (b in bytes) appendHex(b)
}

internal fun hex(bytes: Iterable<Byte>): String = buildString {
    for (b in bytes) appendHex(b)
}

private fun StringBuilder.appendHex(byte: Byte) {
    val value = byte.toInt() and 0xff
    append(HEX[value ushr 4]).append(HEX[value and 0x0f])
}

/**
 * "3:21": whole minutes, then the seconds in two digits; an hour is "60:00".
 * In Latin digits in any language, as every time the app draws (Locale.US):
 * the phone's own would be Arabic-Indic in Arabic or Persian, which the
 * looks' fonts do not have. What comes before - "45 s" under a minute,
 * "--:--" for a length not known - is each caller's.
 *
 * Written out, not formatted: a row asks for this each time it composes -
 * three times a second while a recording plays, for every row on screen -
 * and String.format is a Formatter, a format parse and a StringBuilder a
 * call (measured in SmallFormatsBenchmark).
 */
internal fun minutesSeconds(totalSeconds: Long): String {
    // Never in the app - every caller keeps its length at zero or above - but
    // formatted rather than guessed at, so a negative is what it always was.
    if (totalSeconds < 0) return "%d:%02d".format(Locale.US, totalSeconds / 60, totalSeconds % 60)
    return buildString(8) {
        append(totalSeconds / 60)
        append(':')
        appendTwoDigits(totalSeconds % 60)
    }
}

/**
 * "00:01:43": hours, minutes and seconds in two digits each, as an editor's
 * timecode - Multitrack's player asks for it every frame it is open, and it
 * was a format a frame. In Latin digits in any language, as minutesSeconds.
 */
internal fun hoursMinutesSeconds(totalSeconds: Long): String {
    if (totalSeconds < 0) {
        return "%02d:%02d:%02d".format(Locale.US, totalSeconds / 3600, totalSeconds / 60 % 60, totalSeconds % 60)
    }
    return buildString(8) {
        appendTwoDigits(totalSeconds / 3600)
        append(':')
        appendTwoDigits(totalSeconds / 60 % 60)
        append(':')
        appendTwoDigits(totalSeconds % 60)
    }
}

/** [number] in at least two digits: 7 is "07", 100 is "100". */
private fun StringBuilder.appendTwoDigits(number: Long) {
    if (number < 10) append('0')
    append(number)
}
