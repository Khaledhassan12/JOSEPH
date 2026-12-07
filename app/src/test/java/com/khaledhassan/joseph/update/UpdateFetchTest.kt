package com.khaledhassan.joseph.update

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The download itself, against a real server on this machine: redirects,
 *  resuming, and every way it can fail. */
class UpdateFetchTest {

    @get:Rule val folder = TemporaryFolder()

    private lateinit var server: HttpServer
    private val bytes = ByteArray(300_000) { (it * 31 % 251).toByte() }
    private var rangeSeen: String? = null
    private val base get() = "http://127.0.0.1:${server.address.port}"

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        // /apk: the whole file, honouring Range.
        server.createContext("/apk") { ex -> serve(ex, honourRange = true) }
        // /norange: always the whole file, whatever is asked.
        server.createContext("/norange") { ex -> serve(ex, honourRange = false) }
        // /hop and /hop2: two redirects on the way, one of them relative.
        server.createContext("/hop") { ex -> redirect(ex, "$base/hop2/file") }
        server.createContext("/hop2") { ex -> redirect(ex, "/apk") }
        server.createContext("/missing") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
        server.createContext("/short") { ex ->
            // Promises the whole file, sends less, then hangs up.
            ex.responseHeaders.add("Content-Length", bytes.size.toString())
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.write(bytes, 0, 1000)
            ex.responseBody.flush()
            ex.close()
        }
        server.createContext("/bad416") { ex ->
            if (ex.requestHeaders.getFirst("Range") != null) {
                ex.sendResponseHeaders(416, -1)
                ex.close()
            } else {
                serve(ex, honourRange = false)
            }
        }
        // /sha: the published hash, as sha256sum writes it - the hash, two
        // spaces, the file name after it.
        server.createContext("/sha") { ex ->
            val body = "$hashOfBytes  joseph-1.16.1.apk\n".toByteArray()
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.write(body)
            ex.close()
        }
        // /sha-bad: a page, not a hash.
        server.createContext("/sha-bad") { ex ->
            val body = "Not Found\n".toByteArray()
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.write(body)
            ex.close()
        }
        server.start()
    }

    /** [bytes]'s SHA-256, lowercase hex, worked out here rather than by
     *  the code under test. */
    private val hashOfBytes: String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    @After fun stop() = server.stop(0)

    private fun redirect(ex: HttpExchange, to: String) {
        ex.responseHeaders.add("Location", to)
        ex.sendResponseHeaders(302, -1)
        ex.close()
    }

    private fun serve(ex: HttpExchange, honourRange: Boolean) {
        val range = ex.requestHeaders.getFirst("Range")
        rangeSeen = range
        if (honourRange && range != null) {
            val from = range.removePrefix("bytes=").removeSuffix("-").toInt()
            val rest = bytes.copyOfRange(from, bytes.size)
            ex.sendResponseHeaders(206, rest.size.toLong())
            ex.responseBody.write(rest)
        } else {
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.write(bytes)
        }
        ex.close()
    }

    private fun fetch(path: String, part: File, expected: Long = bytes.size.toLong(), cancelled: () -> Boolean = { false }, progress: (Long, Long) -> Unit = { _, _ -> }) =
        UpdateFetch.run("$base$path", part, expected, cancelled, progress)

    private fun failureOf(block: () -> Unit): UpdateDownload.Failure {
        try {
            block()
        } catch (e: UpdateFetch.Failed) {
            return e.failure
        }
        fail("expected a failure")
        error("unreachable")
    }

    @Test fun downloadsTheWholeFile() {
        val part = folder.newFile("a.part").also { it.delete() }
        val last = LongArray(2)
        assertTrue(fetch("/apk", part) { d, t -> last[0] = d; last[1] = t })
        assertArrayEquals(bytes, part.readBytes())
        assertEquals(bytes.size.toLong(), last[0])
        assertEquals(bytes.size.toLong(), last[1])
    }

    @Test fun followsRedirectsIncludingARelativeOne() {
        val part = File(folder.root, "b.part")
        assertTrue(fetch("/hop", part))
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun resumesFromThePartFileWithARangeRequest() {
        val part = File(folder.root, "c.part")
        part.writeBytes(bytes.copyOfRange(0, 120_000))
        assertTrue(fetch("/apk", part))
        assertEquals("bytes=120000-", rangeSeen)
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun resumeCarriesTheRangeThroughRedirects() {
        val part = File(folder.root, "d.part")
        part.writeBytes(bytes.copyOfRange(0, 1000))
        assertTrue(fetch("/hop", part))
        assertEquals("bytes=1000-", rangeSeen)
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun aServerThatIgnoresRangeStartsAgainFromTheTop() {
        val part = File(folder.root, "e.part")
        part.writeBytes(ByteArray(5000) { 7 })
        assertTrue(fetch("/norange", part))
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun aRefusedRangeClearsThePartAndTriesOnceFromZero() {
        val part = File(folder.root, "f.part")
        part.writeBytes(ByteArray(5000) { 7 })
        assertTrue(fetch("/bad416", part))
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun aPartAsBigAsTheWholeIsNotAPart() {
        val part = File(folder.root, "g.part")
        part.writeBytes(ByteArray(bytes.size) { 9 })
        assertTrue(fetch("/apk", part))
        assertArrayEquals(bytes, part.readBytes())
    }

    @Test fun aMissingFileIsAServerFailure() {
        val part = File(folder.root, "h.part")
        assertEquals(UpdateDownload.Failure.SERVER, failureOf { fetch("/missing", part) })
    }

    @Test fun aFileThatEndsEarlyIsIncompleteAndTheBytesAreKept() {
        val part = File(folder.root, "i.part")
        val reason = failureOf { fetch("/short", part) }
        assertTrue(reason == UpdateDownload.Failure.INCOMPLETE || reason == UpdateDownload.Failure.NETWORK)
        assertTrue(part.length() in 1..1000)
    }

    @Test fun noServerIsANetworkFailure() {
        val part = File(folder.root, "j.part")
        val port = server.address.port
        server.stop(0)
        val reason = failureOf { UpdateFetch.run("http://127.0.0.1:$port/apk", part, 10L, { false }, { _, _ -> }) }
        assertEquals(UpdateDownload.Failure.NETWORK, reason)
    }

    @Test fun aFolderThatCannotBeWrittenIsAStorageFailure() {
        val part = File(File(folder.root, "no-such-folder"), "k.part")
        assertEquals(UpdateDownload.Failure.STORAGE, failureOf { fetch("/apk", part) })
    }

    @Test fun cancellingStopsItWithoutAFailure() {
        val part = File(folder.root, "l.part")
        val finished = fetch("/apk", part, cancelled = { true })
        assertFalse(finished)
    }

    @Test fun withoutAKnownSizeTheServersLengthIsTheTotal() {
        val part = File(folder.root, "m.part")
        var total = 0L
        assertTrue(fetch("/apk", part, expected = 0L) { _, t -> total = t })
        assertEquals(bytes.size.toLong(), total)
        assertArrayEquals(bytes, part.readBytes())
    }
    /** The release's hash comes down as the workflow wrote it: the hash
     *  first, the file name after it. */
    @Test fun thePublishedHashIsRead() {
        assertEquals(hashOfBytes, UpdateFetch.sha256("$base/sha"))
    }

    /** A body that is not a hash is no hash: the phone compares against the
     *  release's, never against a page that came back instead of it. */
    @Test fun aBodyThatIsNotAHashIsNoHash() {
        assertNull(UpdateFetch.sha256("$base/sha-bad"))
        assertNull(UpdateFetch.sha256("$base/missing"))
    }

    /** The APK on the disk, hashed the way the workflow hashed the one it
     *  published: the two numbers a person would compare by hand. */
    @Test fun theFileOnTheDiskHashesToTheSame() {
        val file = folder.newFile("joseph-1.16.1.apk")
        file.writeBytes(bytes)
        assertEquals(hashOfBytes, UpdateFetch.sha256Of(file))
    }

}
