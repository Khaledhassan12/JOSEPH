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
 * Nothing is moved and nothing is deleted unless it was asked for: the joined
 * file is a new recording beside them, and the parts stay in the list, in
 * Recently deleted's terms and in any backup. That is deliberate. A merge is
 * the one action in the app that writes a file it did not record, and the
 * parts are the only copies of what was said - so they are never the price of
 * it. Someone who wants them gone afterwards can have them moved to Recently
 * deleted on the same sheet ([MergePlan.Originals.REMOVE]), where they can be
 * brought back for thirty days, and never as an outright delete.
 *
 * ADDING TO A RECORDING ALREADY THERE
 *
 * The one case where an existing file is touched: the user picks a recording
 * and the parts are joined onto the end of it. It cannot be done in place - a
 * joined file needs one stream, and the packets of the target have to be
 * written again after its own headers - so the new file is built first, from
 * the target's pages and then the parts' packets, and published; only then is
 * the recording it was built from moved to Recently deleted. Never the other
 * way round: a failure at any point leaves the target where it was.
 *
 * WHAT IT IS CALLED
 *
 * The name the call itself would have been given, from the first source's
 * start and direction ([RecordingStore.nameFor]), so the joined recording
 * lists at the time of the call and not at the time of the merge - and reads
 * like any other recording of that call. Where that name is taken, by the part
 * it was made from, the folder provider makes it " (1)" and every reader of a
 * name in the app reads that as the same call (FileNames.parse).
 *
 * A name the user typed is added after the time and direction, in the place a
 * name of the app's own already goes ("..._in_Priya Raman.ogg"), so the row
 * still knows when the call was, still sorts there and still shows its time:
 * the typed words become what the row is called, which is what naming it
 * means.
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
 */
internal object CallMerge {

    sealed interface Outcome {
        /**
         * [name] in the folder recordings go to, playing [durationMillis].
         * [absorbed] says what was moved to Recently deleted afterwards - 0
         * when the parts were kept.
         */
        data class Merged(val name: String, val durationMillis: Long, val absorbed: Int = 0) : Outcome

        /** Nothing was written, and [reason] says why in words to show. */
        data class Failed(val reason: String) : Outcome
    }

    /**
     * [parts] joined, in that order, into a new recording - or onto [onto],
     * when the user picked a recording to add them to. Off the main thread: it
     * reads and writes whole calls.
     */
    suspend fun merge(
        context: Context,
        parts: List<Recording>,
        name: String = "",
        originals: MergePlan.Originals = MergePlan.Originals.KEEP,
        onto: Recording? = null,
    ): Outcome = withContext(Dispatchers.IO) {
        // The recording being added to is the first source: what it holds is
        // what plays first.
        val sources = listOfNotNull(onto) + parts
        if (sources.size < 2) return@withContext Outcome.Failed(Strings.get(R.string.callmerge_needs_two))
        val first = sources.first()
        val startedAt = Date(first.matchedStart ?: first.startedAtMillis ?: System.currentTimeMillis())
        val target = RecordingStore.open(context, joinedName(startedAt, first.incoming, name))
            ?: return@withContext Outcome.Failed(Strings.get(R.string.callmerge_no_room))
        val opened = ArrayList<InputStream>(sources.size)
        try {
            for (source in sources) {
                opened += context.contentResolver.openInputStream(source.uri)
                    ?: throw IOException("no stream for ${source.name}")
            }
            val joined = BufferedOutputStream(FileOutputStream(target.descriptor.fileDescriptor)).use { out ->
                OggJoin.join(opened, out)
            }
            // Published only once the last page is written: a half-joined file
            // that a music app could open is worse than none.
            if (!target.publish()) return@withContext Outcome.Failed(Strings.get(R.string.callmerge_could_not_finish))
            // Any list open reads it again, as for a call saved.
            RecordingLibrary.announce(target.name)
            // A joined file, not a recorded one: its row wears the badge from
            // here on (RecordingMarks.Merged). Noted before the parts move,
            // so the list that reads it back knows which row is the whole.
            RecordingMarks.Merged.mark(context, target.name)
            // What leaves the list, and only now that the joined file is
            // whole: the recording the parts were added to, and the parts
            // themselves where the user asked for that. Both go to Recently
            // deleted, where they can be brought back.
            val leaving = listOfNotNull(onto) + if (originals == MergePlan.Originals.REMOVE) parts else emptyList()
            val absorbed = if (leaving.isEmpty()) 0 else Trash.trashAll(context, leaving).deleted
            Outcome.Merged(target.name, joined.samples * 1000 / OggJoin.SAMPLE_RATE, absorbed)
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

    /**
     * What this join is called: [typed] where the user gave it a name, and
     * otherwise the call's own name with [R.string.mergesheets_merged_name]
     * after it.
     *
     * Never the bare call name. A part of the same call already carries that,
     * and two rows reading alike is the one thing this sheet exists to
     * prevent - so the word is fixed, the same every time the name is left to
     * the app, and in the app's own language (his words, 2026-12-08).
     */
    fun joinedName(startedAt: Date, incoming: Boolean, typed: String): String =
        fileName(startedAt, incoming, typed.ifBlank { Strings.get(R.string.mergesheets_merged_name) })

    /**
     * What the joined file is called: the app's own name for the call, with
     * [typed] - the name the user gave it, if any - in the place the app puts
     * a caller's name. Pure.
     *
     * The typed words are cut to what a file name can hold and to the length
     * a row can show, and a ".ogg" typed at the end is dropped rather than
     * doubled: the extension is the app's to add.
     */
    fun fileName(startedAt: Date, incoming: Boolean, typed: String): String {
        val plain = RecordingStore.nameFor(startedAt, incoming)
        val words = typed
            // Trimmed first: a name pasted with a space after ".ogg" kept the
            // extension, and the joined file came out "... .ogg.ogg"
            // (found by MergePlanTest.anImpossibleNameIsCleaned, 2026-12-07).
            .trim()
            .removeSuffix(".ogg")
            .replace(UNSAFE, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', ' ')
            .take(60)
            .trim()
        if (words.isEmpty()) return plain
        // nameFor gives "20261207_133000_out.ogg": the name goes before the
        // extension, after the direction.
        val stem = plain.substringBeforeLast('.')
        return "${stem}_$words.${plain.substringAfterLast('.')}"
    }

    /** What a file name may not hold, and what a name typed on a phone may:
     *  the separators and wildcards no file system takes, and the control
     *  characters a paste can carry. */
    private val UNSAFE = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
}
