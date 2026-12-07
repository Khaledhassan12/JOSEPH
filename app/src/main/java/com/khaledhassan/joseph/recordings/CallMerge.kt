package com.khaledhassan.joseph.recordings

import android.content.Context
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.audio.OggJoin
import com.khaledhassan.joseph.language.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Date

/**
 * Joining the parts of one call into one recording, in the list's own terms:
 * where the file goes ([RecordingStore]), what it is called, and what the user
 * is told when it cannot be done. The bytes are [OggJoin]'s.
 *
 * WHAT THE PARTS ARE LEFT AS
 *
 * Nothing is moved and nothing is deleted: the joined file is a new recording
 * beside them, and the parts stay in the list, in Recently deleted's terms and
 * in any backup. That is deliberate. A merge is the one action in the app that
 * writes a file it did not record, and the parts are the only copies of what
 * was said - so they are never the price of it. Someone who wants them gone
 * afterwards deletes them the way they delete anything else.
 *
 * WHAT IT IS CALLED
 *
 * ONE THING THE JOINED FILE INHERITS, AND WHY IT IS LEFT ALONE
 *
 * The joined file's tags are the first part's (OggJoin keeps one stream's
 * header, and the tags are what a reinstall reads back the caller, the
 * direction and the call's start from - RecordingTags). So it also inherits
 * the first part's "one of a call's recordings" note. In the app that changes
 * nothing: whether a recording is a part is held by name in the preferences
 * (RecordingMarks.Parts), and this file's name is new. After a reinstall the
 * recovery would count the joined file as a part of the call it holds whole,
 * which is wrong but harmless - it changes a label, not a file, and the
 * alternative is rewriting the tags page in a second pass over a whole call.
 *
 * The name the call itself would have been given, from the first part's start
 * and direction ([RecordingStore.nameFor]), so the joined recording lists at
 * the time of the call and not at the time of the merge - and reads like any
 * other recording of that call. Where that name is taken, by the part it was
 * made from, the folder provider makes it " (1)" and every reader of a name
 * in the app reads that as the same call (FileNames.parse).
 */
internal object CallMerge {

    sealed interface Outcome {
        /** [name] in the folder recordings go to, playing [durationMillis]. */
        data class Merged(val name: String, val durationMillis: Long) : Outcome

        /** Nothing was written, and [reason] says why in words to show. */
        data class Failed(val reason: String) : Outcome
    }

    /**
     * [parts] joined, in that order, into a new recording. Off the main
     * thread: it reads and writes whole calls.
     */
    suspend fun merge(context: Context, parts: List<Recording>): Outcome = withContext(Dispatchers.IO) {
        if (parts.size < 2) return@withContext Outcome.Failed(Strings.get(R.string.callmerge_needs_two))
        val first = parts.first()
        val startedAt = Date(first.matchedStart ?: first.startedAtMillis ?: System.currentTimeMillis())
        val target = RecordingStore.open(context, RecordingStore.nameFor(startedAt, first.incoming))
            ?: return@withContext Outcome.Failed(Strings.get(R.string.callmerge_no_room))
        val opened = ArrayList<InputStream>(parts.size)
        try {
            for (part in parts) {
                opened += context.contentResolver.openInputStream(part.uri)
                    ?: throw IOException("no stream for ${part.name}")
            }
            val joined = BufferedOutputStream(FileOutputStream(target.descriptor.fileDescriptor)).use { out ->
                OggJoin.join(opened, out)
            }
            // Published only once the last page is written: a half-joined file
            // that a music app could open is worse than none.
            if (!target.publish()) return@withContext Outcome.Failed(Strings.get(R.string.callmerge_could_not_finish))
            // Any list open reads it again, as for a call saved.
            RecordingLibrary.announce(target.name)
            Outcome.Merged(target.name, joined.samples * 1000 / OggJoin.SAMPLE_RATE)
        } catch (failed: OggJoin.Failed) {
            target.abandon()
            Outcome.Failed(failed.reason)
        } catch (t: Throwable) {
            target.abandon()
            Outcome.Failed(Strings.get(R.string.callmerge_could_not_read))
        } finally {
            for (stream in opened) runCatching { stream.close() }
        }
    }
}
