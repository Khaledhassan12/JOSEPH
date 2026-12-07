package com.khaledhassan.joseph.update

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** The download as the sheet drives it: start, watch the state, finish or
 *  fail with a reason, cancel. */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class UpdateDownloadTest {

    private val context = RuntimeEnvironment.getApplication()
    private val bytes = ByteArray(200_000) { (it % 200).toByte() }
    private lateinit var server: HttpServer
    private val base get() = "http://127.0.0.1:${server.address.port}"

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/ok") { ex ->
            ex.responseHeaders.add("Location", "/file")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.createContext("/file") { ex ->
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.write(bytes)
            ex.close()
        }
        server.createContext("/gone") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
        server.start()
        UpdateDownload.cancel(context)
    }

    @After fun stop() {
        UpdateDownload.cancel(context)
        server.stop(0)
    }

    private fun release(path: String, size: Long = bytes.size.toLong()) =
        Release("1.14.0", 11400, "Joseph 1.14.0", "", 0L, "https://example.invalid/r", "$base$path", size)

    private fun waitFor(release: Release, done: (UpdateDownload.State?) -> Boolean): UpdateDownload.State? {
        val end = System.currentTimeMillis() + 15_000
        var state = UpdateDownload.state(context, release)
        while (!done(state) && System.currentTimeMillis() < end) {
            Thread.sleep(50)
            state = UpdateDownload.state(context, release)
        }
        return state
    }

    @Test fun downloadsBehindARedirectAndLeavesTheWholeApk() {
        val r = release("/ok")
        assertNotNull(UpdateDownload.start(context, r))
        val state = waitFor(r) { it?.finished == true }
        assertEquals(UpdateDownload.Status.DONE, state?.status)
        assertTrue(UpdateDownload.whole(context, r))
        assertArrayEquals(bytes, UpdateDownload.apk(context, r)!!.readBytes())
        assertFalse(UpdateDownload.file(context, 11400).path.endsWith(".part"))
    }

    @Test fun aMissingFileFailsWithAReasonNotASilentNull() {
        val r = release("/gone")
        assertNotNull(UpdateDownload.start(context, r))
        val state = waitFor(r) { it?.status == UpdateDownload.Status.FAILED }
        assertEquals(UpdateDownload.Status.FAILED, state?.status)
        assertEquals(UpdateDownload.Failure.SERVER, state?.failure)
    }

    @Test fun aFailedDownloadCanBeStartedAgain() {
        val bad = release("/gone")
        UpdateDownload.start(context, bad)
        waitFor(bad) { it?.status == UpdateDownload.Status.FAILED }
        val good = release("/ok")
        assertNotNull(UpdateDownload.start(context, good))
        assertEquals(UpdateDownload.Status.DONE, waitFor(good) { it?.finished == true }?.status)
    }

    @Test fun aReleaseWithNoApkReturnsNull() {
        val none = Release("1.14.0", 11400, "Joseph 1.14.0", "", 0L, "https://example.invalid/r", null, 0L)
        assertNull(UpdateDownload.start(context, none))
    }

    /**
     * A cancel that arrives after the download is whole must not take the APK
     * with it: the user dismissed Android's installer by mistake, and Joseph
     * has to offer Install again without downloading thirteen megabytes a
     * second time (Khaled, 2026-12-07).
     */
    @Test fun cancelKeepsAFinishedApkAndItsReadyState() {
        val r = release("/ok")
        UpdateDownload.start(context, r)
        waitFor(r) { it?.finished == true }
        UpdateDownload.cancel(context)
        val file = UpdateDownload.file(context, 11400)
        assertTrue("the finished APK was deleted by a cancel", file.exists())
        assertTrue(UpdateDownload.whole(context, r))
        assertEquals(UpdateDownload.Status.DONE, UpdateDownload.state(context, r)?.status)
        // What a cancel is for: the record of a download that is going.
        assertEquals(0L, UpdateStore.downloadId(context))
    }

    /** A cancel of a download that is not whole removes what was fetched and
     *  forgets it, and never a finished APK beside it. */
    @Test fun cancelRemovesThePartAndLeavesTheApkBesideIt() {
        val r = release("/ok")
        val file = UpdateDownload.file(context, 11400).also { it.parentFile!!.mkdirs(); it.writeBytes(bytes) }
        val part = java.io.File(file.parentFile, "joseph-11400.apk.part").also { it.writeText("half") }
        UpdateStore.download(context, 11400L, 11400)
        UpdateDownload.cancel(context)
        assertFalse("the part file was left behind", part.exists())
        assertTrue("a cancel deleted a whole APK", file.exists())
    }

    @Test fun sweepRemovesOldApksAndTheirPartFiles() {
        val dir = UpdateDownload.file(context, 1).parentFile!!.also { it.mkdirs() }
        val old = java.io.File(dir, "joseph-11200.apk").also { it.writeText("x") }
        val oldPart = java.io.File(dir, "joseph-11200.apk.part").also { it.writeText("x") }
        val newer = java.io.File(dir, "joseph-11400.apk.part").also { it.writeText("x") }
        UpdateDownload.sweep(context, 11300)
        assertFalse(old.exists())
        assertFalse(oldPart.exists())
        assertTrue(newer.exists())
    }
    /** The release's hash, as the workflow publishes it: a file that matches
     *  it is the update, and one that does not is deleted before anyone is
     *  offered Install (Khaled, 2026-12-07). */
    @Test fun aFileThatMatchesTheReleaseHashIsKept() {
        val r = release("/ok").copy(apkSha256 = hashOfBytes)
        UpdateDownload.start(context, r)
        val state = waitFor(r) { it?.finished == true }
        assertEquals(UpdateDownload.Status.DONE, state?.status)
        assertTrue(UpdateDownload.whole(context, r))
    }

    @Test fun aFileThatDoesNotMatchIsDeletedAndSaysSo() {
        val r = release("/ok").copy(apkSha256 = "0".repeat(64))
        UpdateDownload.start(context, r)
        val state = waitFor(r) { it?.status == UpdateDownload.Status.FAILED }
        assertEquals(UpdateDownload.Failure.CORRUPT, state?.failure)
        assertFalse("the wrong file was left on the disk", UpdateDownload.file(context, 11400).exists())
        assertFalse(UpdateDownload.whole(context, r))
    }

    /** [bytes]'s SHA-256, worked out here rather than by the code under test. */
    private val hashOfBytes: String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

}
