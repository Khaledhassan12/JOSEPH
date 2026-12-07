package com.khaledhassan.joseph.audio

import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

/**
 * Joining recordings that were one conversation into one Ogg Opus file,
 * losslessly.
 *
 * WHAT LOSSLESS MEANS HERE
 *
 * Every Opus packet of every source is copied as it is - the same bytes, in
 * the same order, with nothing decoded and nothing re-encoded. What is written
 * anew is only the container: the stream's serial number, each page's sequence
 * number, and each page's position. So the joined file plays the parts one
 * after another and sounds exactly like them; a decode of it is a decode of
 * each part, packet for packet.
 *
 * WHY THE POSITIONS ARE WORKED OUT, NOT COPIED
 *
 * An Ogg page's position is where the last packet ending on it ends, counted
 * in 48 kHz samples from the stream's start (RFC 7845, 3). Each part counts
 * from its own start, so the second part's pages all move on by what the first
 * part played - [Positions] works each source's own positions out from its
 * packets as its pages go by, exactly as OggPages.join does for one file, so a
 * part whose own positions are the muxer's wrong ones (OggPages' note: every
 * page at the start of its last packet, no page marked last) is corrected on
 * the way through rather than spoiling the joined stream.
 *
 * A part's own last page may end before its last packet does - the trim a
 * recorder writes when a call ends mid-packet - and that end is kept: it is
 * the only page whose position the file's own word is taken for, and only
 * while it is within one packet of the one worked out here ([LONGEST_PACKET]).
 * Anything further off is a position from a writer that meant something else,
 * and the worked-out one is the truth.
 *
 * WHAT IS NOT FIXED, ON PURPOSE
 *
 * Each part carries the encoder delay its own OpusHead declares (pre-skip, 312
 * samples at 48 kHz - 6.5 ms). The joined stream keeps the first part's header,
 * so the middle of the joined file is late by one part's pre-skip: 6.5 ms of
 * silence at each seam, which no one can hear, and the only way to remove it
 * is to decode and re-encode - the one thing this exists to avoid. The sound
 * either side of a seam is untouched.
 *
 * Header pages are the first source's: its OpusHead and OpusTags (the tags
 * carry the recorder's own notes about the call, RecordingTags). The other
 * sources' headers are read and checked - an Ogg Opus stream of a different
 * channel count is not the same conversation - and dropped.
 */
internal object OggJoin {

    /** The rate an Ogg Opus position is always counted in. */
    const val SAMPLE_RATE = 48_000

    /** What a join wrote: the pages of the stream it made, and how much of it
     *  plays, in 48 kHz samples. */
    class Joined(val pages: Int, val samples: Long)

    /** A join that could not be made, with [reason] in words a person can
     *  read - it is shown to them as it is. */
    class Failed(val reason: String) : Exception(reason)

    private const val FIRST = 0x02
    private const val LAST = 0x04
    private const val NO_POSITION = -1L

    /** A packet plays 120 ms at most (RFC 6716, 3.1), 5,760 samples at
     *  48 kHz: the furthest a source's own last position can be from the one
     *  worked out here and still be the same stream's. */
    private const val LONGEST_PACKET = 5_760L

    /** Where the channel count sits in an OpusHead packet: after the eight
     *  bytes of its magic and one of version. */
    private const val OPUS_CHANNELS = 9

    private val OPUS_HEAD = "OpusHead".toByteArray(Charsets.US_ASCII)
    private val OPUS_TAGS = "OpusTags".toByteArray(Charsets.US_ASCII)

    /**
     * [sources] joined, in that order, into [out]. Each stream is read from
     * its first page to its end, and is left open - the caller opened it and
     * the caller closes it.
     */
    fun join(sources: List<InputStream>, out: OutputStream): Joined {
        require(sources.size >= 2) { "a join takes two recordings or more" }
        // A serial of this stream's own: the parts' serials are theirs, and a
        // page of another serial is another stream to a player.
        val serial = Random.nextInt(1, Int.MAX_VALUE)
        var sequence = 0
        var pages = 0
        var offset = 0L
        var channels = -1
        // Each page out is held until the next is read: only then is it known
        // whether it is the stream's last, which the last page of all must say
        // (RFC 7845, 4) and no other may.
        var held: ByteArray? = null

        fun emit(page: ByteArray) {
            held?.let {
                out.write(it)
                pages++
            }
            held = page
        }

        sources.forEachIndexed { index, input ->
            val head = OggPages.readPage(input) ?: throw Failed(NOT_OGG)
            if (!head.startsWith(OPUS_HEAD)) throw Failed(NOT_OPUS)
            val tags = OggPages.readPage(input) ?: throw Failed(NOT_OPUS)
            if (!tags.startsWith(OPUS_TAGS)) throw Failed(NOT_OPUS)
            val sourceChannels = head.bytes[head.bodyStart + OPUS_CHANNELS].toInt() and 0xff
            if (index == 0) {
                channels = sourceChannels
                out.write(rewritten(head.bytes, FIRST, 0L, serial, sequence++))
                out.write(rewritten(tags.bytes, 0, 0L, serial, sequence++))
                pages += 2
            } else if (sourceChannels != channels) {
                throw Failed(DIFFERENT_SHAPES)
            }

            val positions = OggPages.Positions(headers = 2)
            // Where this source's own packets end, worked out from them, and
            // what its last page said: the trim of a last packet is the one
            // thing only the file itself knows.
            var worked = 0L
            var said = -1L
            var played = false
            while (true) {
                val page = OggPages.readPage(input) ?: break
                // Another stream chained after this one is not this one's
                // audio, and joining it would be joining someone else's file.
                if (page.headerType and FIRST != 0) break
                val position = positions.of(page)
                if (position != NO_POSITION) {
                    worked = position
                    said = page.position
                    played = true
                }
                val granule = if (position == NO_POSITION) NO_POSITION else offset + position
                emit(rewritten(page.bytes, 0, granule, serial, sequence++))
            }
            if (!played) return@forEachIndexed
            offset += if (said >= 0 && said in (worked - LONGEST_PACKET)..worked) said else worked
        }

        val last = held ?: throw Failed(NOTHING_TO_JOIN)
        last[5] = (last[5].toInt() or LAST).toByte()
        OggPages.sealed(last)
        out.write(last)
        pages++
        out.flush()
        return Joined(pages, offset)
    }

    /**
     * [page] as this stream's: its header type, position, serial and sequence
     * as given, and its checksum worked out again for them (OggPages.sealed).
     * A copy - the source's bytes are left as they were read.
     */
    private fun rewritten(page: ByteArray, type: Int, position: Long, serial: Int, sequence: Int): ByteArray {
        val copy = page.copyOf()
        copy[5] = type.toByte()
        ByteBuffer.wrap(copy, 6, 8).order(ByteOrder.LITTLE_ENDIAN).putLong(position)
        ByteBuffer.wrap(copy, 14, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(serial)
        ByteBuffer.wrap(copy, 18, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(sequence)
        return OggPages.sealed(copy)
    }

    // Said to the user as they are, so: short, and in the app's plain words.

    private const val NOT_OGG = "One of the recordings is not a file Joseph can join."
    private const val NOT_OPUS = "One of the recordings is not an Ogg Opus file."
    private const val DIFFERENT_SHAPES = "The recordings are not the same kind: one has a different number of channels."
    private const val NOTHING_TO_JOIN = "There is no sound in the recordings to join."
}
