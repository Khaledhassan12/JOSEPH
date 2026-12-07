package com.khaledhassan.joseph.update

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The retry the failure notice's tap makes, which is the retry the sheet's one
 * button makes: the same release starts again, and the progress notice goes
 * back up rather than staying on "the download stopped" while it runs
 * (Khaled, 2026-12-07).
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class UpdateRetryTest {

    private val context = RuntimeEnvironment.getApplication()
    private val bytes = ByteArray(200_000) { (it % 200).toByte() }
    private lateinit var server: HttpServer
    private val base get() = "http://127.0.0.1:${server.address.port}"

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/apk") { ex ->
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.write(bytes)
            ex.close()
        }
        server.start()
        UpdateDownload.cancel(context)
    }

    @After fun stop() {
        UpdateDownload.cancel(context)
        UpdateProgressNotice.cancel(context)
        server.stop(0)
    }

    /** A version well ahead of whatever this build is, so the kept release is
     *  still one the phone would be offered. */
    private fun release() = Release(
        "99.0.0", 99_000, "Joseph 99.0.0", "", 0L,
        "https://example.invalid/r", "$base/apk", bytes.size.toLong(),
    )

    @Test fun theRetryStartsTheKeptReleaseAgain() {
        val kept = release()
        UpdateStore.save(context, kept)
        assertNotNull(UpdateRetry.run(context))
        val until = System.currentTimeMillis() + 15_000
        var state = UpdateDownload.state(context, kept)
        while (state?.finished != true && System.currentTimeMillis() < until) {
            Thread.sleep(50)
            state = UpdateDownload.state(context, kept)
        }
        assertEquals(UpdateDownload.Status.DONE, state?.status)
    }

    /** A release with no APK to fetch - a source-only one, or one published
     *  before the workflow attached a file - has nothing to retry. */
    @Test fun thereIsNothingToRetryWithoutAnApk() {
        UpdateStore.save(context, release().copy(apkUrl = null))
        assertNull(UpdateRetry.run(context))
    }
}
