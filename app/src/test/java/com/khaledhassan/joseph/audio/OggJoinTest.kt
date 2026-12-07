package com.khaledhassan.joseph.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Two recordings of one conversation joined into one Ogg Opus file: the same
 * packets, in the same order, in a stream of the joined file's own - one
 * serial, one sequence, positions carried on across the seam, and the last
 * page - and only it - marked the stream's end (RFC 7845, 3 and 4).
 */
class OggJoinTest {

    /** One 20 ms CELT frame: configuration 19, code 0. */
    private val toc = 0x98

    private class Read(val bytes: ByteArray) {
        val type: Int get() = bytes[5].toInt() and 0xff
        val position: Long get() = ByteBuffer.wrap(bytes, 6, 8).order(ByteOrder.LITTLE_ENDIAN).long
        val serial: Int get() = ByteBuffer.wrap(bytes, 14, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val sequence: Int get() = ByteBuffer.wrap(bytes, 18, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val segments: Int get() = bytes[26].toInt() and 0xff
        val body: ByteArray get() = bytes.copyOfRange(27 + segments, bytes.size)
    }

    /** A page, made here without OggPages: the test's own reading of RFC 3533. */
    private fun page(seq: Int, position: Long, body: ByteArray, type: Int = 0, serial: Int = 0x11): ByteArray {
        val lacing = ByteArray(body.size / 255 + 1) { i -> if (i < body.size / 255) 255.toByte() else (body.size % 255).toByte() }
        val header = ByteBuffer.allocate(27).order(ByteOrder.LITTLE_ENDIAN)
            .put("OggS".toByteArray()).put(0).put(type.toByte()).putLong(position).putInt(serial).putInt(seq).putInt(0)
            .put(lacing.size.toByte()).array()
        val page = header + lacing + body
        ByteBuffer.wrap(page, 22, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(OggPages.crc(page.copyOf().also { for (i in 22 until 26) it[i] = 0 }))
        return page
    }

    private fun head(channels: Int = 2) = "OpusHead".toByteArray() +
        byteArrayOf(1, channels.toByte(), 0x38, 0x01, 0x80.toByte(), 0xbb.toByte(), 0, 0, 0, 0, 0)

    private fun tags() = "OpusTags".toByteArray() +
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(4).putInt(0).array()

    private fun packet(i: Int, size: Int) = ByteArray(size) { if (it == 0) toc.toByte() else (it * 7 + i).toByte() }

    /**
     * A recording as the saver writes one: two header pages, then a page a
     * packet, each at the position Ogg Opus means (where its last packet
     * ends), none marked the stream's end but [trim], which the last page
     * ends at when it is not -1 (a call cut mid-packet).
     */
    private fun source(packets: List<ByteArray>, serial: Int, trim: Long = -1): ByteArray {
        var out = page(0, 0, head(), type = 2, serial = serial) + page(1, 0, tags(), serial = serial)
        var at = 0L
        packets.forEachIndexed { i, p ->
            at += 960
            val position = if (i == packets.lastIndex && trim >= 0) trim else at
            out += page(2 + i, position, p, serial = serial)
        }
        return out
    }

    private fun readAll(bytes: ByteArray): List<Read> {
        val pages = mutableListOf<Read>()
        var at = 0
        while (at < bytes.size) {
            val segments = bytes[at + 26].toInt() and 0xff
            var size = 27 + segments
            for (s in 0 until segments) size += bytes[at + 27 + s].toInt() and 0xff
            pages += Read(bytes.copyOfRange(at, at + size))
            at += size
        }
        return pages
    }

    private fun join(vararg sources: ByteArray): Pair<OggJoin.Joined, List<Read>> {
        val out = ByteArrayOutputStream()
        val joined = OggJoin.join(sources.map { ByteArrayInputStream(it) }, out)
        return joined to readAll(out.toByteArray())
    }

    @Test
    fun twoPartsBecomeOneStreamOfTheirOwnPackets() {
        val a = (0 until 5).map { packet(it, 40 + it) }
        val b = (0 until 3).map { packet(100 + it, 50 + it) }
        val (joined, pages) = join(source(a, 0x11), source(b, 0x22))

        assertEquals("every packet of both parts plays", 960L * 8, joined.samples)
        assertEquals("the first part's two headers, then a page a packet", 10, pages.size)

        // Compared by content: a ByteArray's equals is its identity, so
        // assertArrayEquals over arrays of them would pass on nothing.
        val bodies = pages.drop(2).map { it.body }
        assertTrue("the first part's packets, as they were", a.zip(bodies).all { (packet, body) -> packet.contentEquals(body) })
        assertTrue("the second's after them, as they were", b.zip(bodies.drop(5)).all { (packet, body) -> packet.contentEquals(body) })

        assertEquals(
            "positions carry on across the seam",
            listOf(960L, 1920L, 2880L, 3840L, 4800L, 5760L, 6720L, 7680L),
            pages.drop(2).map { it.position },
        )
        assertEquals("one stream: one serial", 1, pages.map { it.serial }.distinct().size)
        assertEquals("numbered from the first page", (0 until pages.size).toList(), pages.map { it.sequence })
        assertEquals("the first page starts the stream", 2, pages.first().type and 2)
        assertEquals("only the last page ends it", 4, pages.last().type and 4)
        assertTrue("no other page ends it", pages.dropLast(1).all { it.type and 4 == 0 })
    }

    @Test
    fun aPartCutMidPacketKeepsItsOwnEnd() {
        // A call that ended 300 samples into its last packet: the file's last
        // page says so, and the part after it starts there - not 660 samples
        // later, at where the packet would have ended.
        val a = (0 until 2).map { packet(it, 60) }
        val b = (0 until 2).map { packet(10 + it, 60) }
        val (joined, pages) = join(source(a, 0x11, trim = 960 + 300), source(b, 0x22))

        assertEquals("the trim is the seam", 1260L + 1920L, joined.samples)
        assertEquals("the second part's first page", 1260L + 960L, pages[4].position)
    }

    @Test
    fun aFileThatIsNotOggOpusIsRefused() {
        val out = ByteArrayOutputStream()
        try {
            OggJoin.join(
                listOf(ByteArrayInputStream(source(listOf(packet(0, 40)), 0x11)), ByteArrayInputStream(ByteArray(400) { 0x5a })),
                out,
            )
            fail("a file that is not Ogg was joined")
        } catch (failed: OggJoin.Failed) {
            assertTrue("the words say what is wrong: ${failed.reason}", failed.reason.isNotBlank())
            // The join writes the first part's two header pages before it reads
            // the second, so a join that fails part way leaves those and no
            // page of the conversation. CallMerge writes into a file it throws
            // away unless the last page is written, so what it leaves is never
            // a recording.
            val left = ByteArrayInputStream(out.toByteArray())
            OggPages.readPage(left)
            OggPages.readPage(left)
            assertTrue("no page of the conversation was written", OggPages.readPage(left) == null)
        }
    }

    @Test
    fun partsOfDifferentShapesAreRefused() {
        val stereo = page(0, 0, head(channels = 2), type = 2, serial = 0x11) +
            page(1, 0, tags(), serial = 0x11) + page(2, 960, packet(0, 40), serial = 0x11)
        val mono = page(0, 0, head(channels = 1), type = 2, serial = 0x22) +
            page(1, 0, tags(), serial = 0x22) + page(2, 960, packet(1, 40), serial = 0x22)
        try {
            join(stereo, mono)
            fail("two channel counts were joined")
        } catch (failed: OggJoin.Failed) {
            assertTrue(failed.reason.isNotBlank())
        }
    }
}
