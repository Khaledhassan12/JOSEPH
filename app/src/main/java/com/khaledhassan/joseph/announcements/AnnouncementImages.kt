package com.khaledhassan.joseph.announcements

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The picture a message may carry: fetched once, kept on the phone, and shown
 * in the app and in the shade.
 *
 * ONCE, AND KEPT. A message is read every fifteen minutes; its picture is
 * downloaded the first time the message is announced, and after that read from
 * the phone's own files - so a look costs one small JSON request, and the
 * picture costs nothing until the message changes.
 *
 * NEVER MORE THAN [LONGEST_BYTES] - one megabyte. The bucket refuses an
 * object over the limit (supabase/README.md), and the app refuses to keep one,
 * so a mistake in the dashboard costs a missing picture rather than a phone's
 * worth of data. A file that is not a picture is refused too: a broken picture
 * in the shade is worse than none.
 *
 * NAMED BY WHAT IT BELONGS TO. The file's name is the message's slug and the
 * moment its row changed, so an edited message gets its new picture, and the
 * one before it is swept away with the message (prune).
 */
internal object AnnouncementImages {

    /** The most a picture may be, in bytes: the bucket's own limit. One
     *  megabyte, which is a picture a message can carry and a free plan can
     *  hold a few of. */
    const val LONGEST_BYTES = 1024 * 1024

    /** The longest side the app draws: a picture larger than this is sampled
     *  down as it is decoded, so the shade and the sheet hold no more of it
     *  than they can show. */
    private const val LONGEST_SIDE = 1_024

    private const val FOLDER = "announcements"
    private const val TIMEOUT_MS = 15_000

    /** The picture already on the phone for [announcement], or null. */
    fun cached(context: Context, announcement: Announcement): File? =
        fileFor(context, announcement)?.takeIf { it.isFile && it.length() > 0 }

    /**
     * The picture for [announcement], downloaded if it is not here yet, or
     * null when the message has none, the request failed, or what came back is
     * not a picture this app will keep.
     *
     * Blocking, and called from the worker's thread.
     */
    fun fetch(context: Context, announcement: Announcement): File? {
        cached(context, announcement)?.let { return it }
        val path = announcement.imagePath ?: return null
        val target = fileFor(context, announcement) ?: return null
        val bytes = try {
            read(AnnouncementSource.imageUrl(path))
        } catch (failure: IOException) {
            Log.w("JemRec", "messages: no picture - ${failure.javaClass.simpleName}")
            return null
        }
        if (bytes.size > LONGEST_BYTES) {
            Log.w("JemRec", "messages: the picture is over ${LONGEST_BYTES / 1024} KB, so it was not kept")
            return null
        }
        if (!isPicture(bytes)) {
            Log.w("JemRec", "messages: the picture is not a picture, so it was not kept")
            return null
        }
        return try {
            target.parentFile?.mkdirs()
            target.writeBytes(bytes)
            target
        } catch (failure: IOException) {
            Log.w("JemRec", "messages: the picture was not saved - ${failure.javaClass.simpleName}")
            null
        }
    }

    /** The picture as the shade and the sheet draw it, or null. */
    fun decode(file: File?): Bitmap? {
        if (file == null) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > LONGEST_SIDE || bounds.outHeight / sample > LONGEST_SIDE) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /** The pictures of messages that are gone: they go with them. */
    fun prune(context: Context, liveSlugs: Set<String>) {
        val folder = File(context.filesDir, FOLDER)
        val files = folder.listFiles() ?: return
        for (file in files) {
            val slug = file.name.substringBefore('@')
            if (slug !in liveSlugs) runCatching { file.delete() }
        }
    }

    /** Where this message's picture is kept: its slug and the moment its row
     *  changed, so an edit brings a new file and the old one is swept. */
    private fun fileFor(context: Context, announcement: Announcement): File? {
        if (announcement.imagePath == null) return null
        return File(File(context.filesDir, FOLDER), "${announcement.slug}@${announcement.updatedAt}.img")
    }

    /** Whether [bytes] is a picture at all: its header says so, and its size
     *  is something a phone can draw. */
    private fun isPicture(bytes: ByteArray): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    /** The bytes at [url], and no more than one over the limit: a server that
     *  answers with a video must not fill the phone before the size is read. */
    private fun read(url: String): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("the picture answered $status")
            val out = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.size() > LONGEST_BYTES) break
                }
            }
            return out.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}
