package com.khaledhassan.joseph.update

import com.khaledhassan.joseph.hex
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The download itself: one HTTPS request of Joseph's own, written to a part
 * file, picked up where it stopped.
 *
 * WHY NOT THE SYSTEM'S DOWNLOADER. On some phones Android's DownloadManager
 * refuses a destination in the app's own folder or stops without a word, and
 * its reason never reached the user. This is plain HttpURLConnection, so
 * every failure is ours to read and to explain.
 *
 * REDIRECTS ARE FOLLOWED BY HAND, because the file sits behind one or two of
 * them and a resumed request must carry its Range header through each hop.
 *
 * RESUME. The bytes already in the part file are kept. The next request asks
 * for the rest (Range). A server that answers with the whole file instead
 * (200) makes it start again from the top, and one that says the range is
 * wrong (416) clears the part file and tries once from zero.
 *
 * No Android classes here, so it is checked on a plain JVM against a local
 * server (UpdateFetchTest).
 */
internal object UpdateFetch {

    /** A download that ended without a file, and why, in terms the sheet can word. */
    class Failed(val failure: UpdateDownload.Failure, cause: Throwable? = null) : Exception(failure.name, cause)

    private const val MAX_REDIRECTS = 10
    private const val CONNECT_MS = 20_000
    private const val READ_MS = 30_000
    private const val BUFFER = 64 * 1024

    /**
     * Fetches [url] into [part]. Returns true when the file is whole ([part]
     * holds exactly [expected] bytes, or all the server sent when [expected]
     * is not known), false when [cancelled] asked it to stop. Throws [Failed].
     *
     * [onProgress] gets (bytes so far, total or 0) a few times a second.
     */
    fun run(
        url: String,
        part: File,
        expected: Long,
        cancelled: () -> Boolean,
        onProgress: (Long, Long) -> Unit,
    ): Boolean {
        var offset = part.takeIf { it.isFile }?.length() ?: 0L
        // A part file as big as the whole, or bigger, is not a part: start over.
        if (offset > 0 && expected > 0 && offset >= expected) {
            part.delete()
            offset = 0
        }
        var restarted = false
        while (true) {
            val connection = open(url, offset)
            try {
                val code = connection.responseCode
                when {
                    code == 416 && offset > 0 && !restarted -> {
                        part.delete()
                        offset = 0
                        restarted = true
                        continue
                    }
                    code != 200 && code != 206 -> throw Failed(UpdateDownload.Failure.SERVER)
                }
                val resumed = code == 206 && offset > 0
                if (!resumed) offset = 0
                val length = connection.contentLengthLong
                val total = when {
                    expected > 0 -> expected
                    length > 0 -> length + offset
                    else -> 0L
                }
                return copy(connection, part, resumed, offset, total, cancelled, onProgress)
            } catch (e: Failed) {
                throw e
            } catch (e: IOException) {
                throw Failed(UpdateDownload.Failure.NETWORK, e)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun copy(
        connection: HttpURLConnection,
        part: File,
        append: Boolean,
        start: Long,
        total: Long,
        cancelled: () -> Boolean,
        onProgress: (Long, Long) -> Unit,
    ): Boolean {
        var done = start
        val buffer = ByteArray(BUFFER)
        val input: InputStream = try {
            connection.inputStream
        } catch (e: IOException) {
            throw Failed(UpdateDownload.Failure.NETWORK, e)
        }
        val output = try {
            FileOutputStream(part, append)
        } catch (e: IOException) {
            throw Failed(UpdateDownload.Failure.STORAGE, e)
        }
        input.use { source ->
            output.use { sink ->
                onProgress(done, total)
                var lastReport = 0L
                while (true) {
                    if (cancelled()) return false
                    val n = try {
                        source.read(buffer)
                    } catch (e: IOException) {
                        throw Failed(UpdateDownload.Failure.NETWORK, e)
                    }
                    if (n < 0) break
                    try {
                        sink.write(buffer, 0, n)
                    } catch (e: IOException) {
                        throw Failed(UpdateDownload.Failure.STORAGE, e)
                    }
                    done += n
                    val now = System.nanoTime()
                    if (now - lastReport >= 200_000_000L) {
                        lastReport = now
                        onProgress(done, total)
                    }
                }
            }
        }
        onProgress(done, total)
        val size = part.length()
        // Ended early: keep the part for the next try. Too big: it is not
        // this file, so it goes.
        if (total > 0 && size < total) throw Failed(UpdateDownload.Failure.INCOMPLETE)
        if (total > 0 && size > total) {
            part.delete()
            throw Failed(UpdateDownload.Failure.INCOMPLETE)
        }
        return true
    }

    /** One request, with its redirects followed by hand. */
    private fun open(start: String, offset: Long): HttpURLConnection {
        var target = start
        repeat(MAX_REDIRECTS) {
            val connection = try {
                (URL(target).openConnection() as HttpURLConnection)
            } catch (e: IOException) {
                throw Failed(UpdateDownload.Failure.NETWORK, e)
            } catch (e: ClassCastException) {
                throw Failed(UpdateDownload.Failure.SERVER, e)
            }
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_MS
            connection.readTimeout = READ_MS
            connection.setRequestProperty("User-Agent", "Joseph-Updater")
            // The bytes must arrive as they are: no gzip layer to confuse the count.
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
            val code = try {
                connection.responseCode
            } catch (e: IOException) {
                connection.disconnect()
                throw Failed(UpdateDownload.Failure.NETWORK, e)
            }
            if (code in 300..399 && code != 304) {
                val next = connection.getHeaderField("Location")
                connection.disconnect()
                if (next.isNullOrBlank()) throw Failed(UpdateDownload.Failure.SERVER)
                target = try {
                    URL(URL(target), next).toString()
                } catch (e: IOException) {
                    throw Failed(UpdateDownload.Failure.SERVER, e)
                }
                return@repeat
            }
            return connection
        }
        throw Failed(UpdateDownload.Failure.SERVER)
    }

    /** The SHA-256 written beside the APK, as lowercase hex - or null when the
     *  page could not be read. [url] is the `.apk.sha256` asset. */
    fun sha256(url: String): String? = runCatching {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "text/plain")
        try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            // "a1b2...  joseph-1.16.1.apk": the hash is the first word.
            body.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** The SHA-256 of a file on the disk, lowercase hex. */
    fun sha256Of(file: java.io.File): String? = runCatching {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        hex(digest.digest())
    }.getOrNull()
}
