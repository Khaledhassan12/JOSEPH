package com.khaledhassan.joseph

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * What the app's small formats cost, measured in one process against the
 * bodies they replaced - the old one kept here, so the two numbers are read
 * off the same run on the same machine, which a before-and-after pair of
 * builds is not.
 *
 * A benchmark in the test suite is a number to read in the log rather than a
 * stopwatch on the build: every timing here is printed, and only a change in
 * the wrong direction fails, with a factor of two of room. A shared runner's
 * clock is not a lab's.
 *
 * The work matters because it is on a row's path: minutesSeconds is asked for
 * every row each time it composes - three times a second while a recording
 * plays - hoursMinutesSeconds for Multitrack's player every frame it is open,
 * and hex over every handshake's nonce, every file name's hash and every
 * signature.
 */
class SmallFormatsBenchmark {

    @Test fun mssIsCheaperWrittenOut() {
        val seconds = ((0 until 512).map { it * 7L } + listOf(3599L, 3600L, 7507L, 359999L))
        for (s in seconds) assertEquals("m:ss changed at $s s", oldMinutesSeconds(s), minutesSeconds(s))
        val before = nsPerPass { seconds.sumOf { oldMinutesSeconds(it).length } }
        val after = nsPerPass { seconds.sumOf { minutesSeconds(it).length } }
        report("minutesSeconds", seconds.size, before, after)
        assertTrue("minutesSeconds got slower: $before ns a pass -> $after", after * 2 <= before)
    }

    @Test fun timecodeIsCheaperWrittenOut() {
        val seconds = ((0 until 512).map { it * 700L } + listOf(1L, 59L, 60L, 3599L, 3600L, 359999L, 360000L))
        for (s in seconds) assertEquals("timecode changed at $s s", oldHoursMinutesSeconds(s), hoursMinutesSeconds(s))
        val before = nsPerPass { seconds.sumOf { oldHoursMinutesSeconds(it).length } }
        val after = nsPerPass { seconds.sumOf { hoursMinutesSeconds(it).length } }
        report("hoursMinutesSeconds", seconds.size, before, after)
        assertTrue("hoursMinutesSeconds got slower: $before ns a pass -> $after", after * 2 <= before)
    }

    @Test fun hexIsCheaperWrittenOut() {
        val everyByte = ByteArray(256) { it.toByte() }
        assertEquals(oldHex(everyByte), hex(everyByte))
        assertEquals(oldHex(ByteArray(0)), hex(ByteArray(0)))
        // A digest's worth, the size the app asks for most: 32 bytes.
        val digests = List(512) { i -> ByteArray(32) { b -> (b * 31 + i).toByte() } }
        val before = nsPerPass { digests.sumOf { oldHex(it).length } }
        val after = nsPerPass { digests.sumOf { hex(it).length } }
        report("hex", digests.size, before, after)
        assertTrue("hex got slower: $before ns a pass -> $after", after * 2 <= before)
    }

    /**
     * The fastest of five passes after a warm-up: the fastest is the one least
     * disturbed by whatever else the machine is doing. [pass] returns the
     * length of what it wrote, so the work cannot be optimised away.
     */
    private fun nsPerPass(pass: () -> Int): Long {
        var sink = 0
        repeat(300) { sink += pass() }
        var best = Long.MAX_VALUE
        repeat(5) {
            val started = System.nanoTime()
            sink += pass()
            best = minOf(best, System.nanoTime() - started)
        }
        assertTrue("the benchmark's work vanished", sink > 0)
        return best
    }

    private fun report(what: String, values: Int, before: Long, after: Long) {
        val ratio = if (after > 0) before.toDouble() / after else 0.0
        println(
            "benchmark: $what over $values values - written out %d ns a pass, formatted %d ns a pass (%.1fx)"
                .format(Locale.US, after, before, ratio),
        )
    }

    // The bodies these replaced, as they were: String.format a value.

    private fun oldMinutesSeconds(totalSeconds: Long): String =
        "%d:%02d".format(Locale.US, totalSeconds / 60, totalSeconds % 60)

    private fun oldHoursMinutesSeconds(totalSeconds: Long): String =
        "%02d:%02d:%02d".format(Locale.US, totalSeconds / 3600, totalSeconds / 60 % 60, totalSeconds % 60)

    private fun oldHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
