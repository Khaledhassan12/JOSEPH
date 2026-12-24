package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.calls.CallHistory
import com.khaledhassan.joseph.calls.CallHistory.Kind
import com.khaledhassan.joseph.calls.CallHistory.Status
import com.khaledhassan.joseph.language.Language
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.minutesSeconds
import com.khaledhassan.joseph.ui.theme.LocalLook
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.deckColors
import com.khaledhassan.joseph.ui.theme.memoColors
import com.khaledhassan.joseph.ui.theme.multitrackColors
import com.khaledhassan.joseph.ui.theme.pressedFace

/**
 * A call with no recording, on the Calls tab, in the look's own row - Memo's
 * card, Deck's track, Multitrack's lane - built as a recording's row is
 * (design A of the canvas's "The Calls tab, four ways", the user's choice,
 * 2026-10-23): the photo centred beside three lines, the name, the details,
 * and on the third, where a recording's waveform would be, what became of
 * the call. As tall as a recording's row, so the two kinds sit evenly in one
 * list. A call that has a recording is drawn by RecordingRow itself.
 */
@Composable
internal fun CallRow(call: CallHistory.Call, day: Day) {
    when (LocalLook.current) {
        Look.MEMO -> MemoCallRow(call, day)
        Look.DECK -> DeckCallRow(call, day)
        Look.MULTITRACK -> MultitrackCallRow(call, day)
    }
}

/** Whether nobody answered: missed, declined, blocked, voicemail - marked in
 *  the error colour. Not a call answered on another device (Kind.OTHER):
 *  "not incoming and not outgoing" took that in too, and drew it red. */
internal fun unanswered(call: CallHistory.Call) = call.kind in UNANSWERED

private val UNANSWERED = setOf(Kind.MISSED, Kind.DECLINED, Kind.BLOCKED, Kind.VOICEMAIL)

/** The details, as RowMeta's for a phone call: which way, a phone, when. */
@Composable
private fun CallMeta(call: CallHistory.Call, day: Day, style: TextStyle, tint: Color) {
    val names = Language.nameLocale(LocalContext.current)
    DetailsLine(
        style, tint,
        incoming = call.incoming,
        phone = true,
        time = timeUnder(day, call.at, names),
        arrowTint = if (unanswered(call)) MaterialTheme.colorScheme.error else tint,
        arrowWords = kindWord(call),
        sim = call.sim,
    )
}

/**
 * The third line: what became of the call - and its mark, where it has one:
 * a warning for what should not have happened, the not-recorded mark for a
 * call left unrecorded by a setting or a rule, the message mark for the
 * answering machine's, the bin for a recording since deleted. In the error
 * colour for a call nobody answered and for what should not have happened.
 * As tall as a recording's waveform line, Keep and Share included
 * (ThirdLineHeight).
 */
@Composable
private fun Outcome(call: CallHistory.Call, style: TextStyle, tint: Color) {
    val error = MaterialTheme.colorScheme.error
    val alarming = call.status == Status.NOT_RECORDED || call.status == Status.GREETING_FAILED
    val color = if (alarming || (call.status == Status.NOT_CONNECTED && unanswered(call))) error else tint
    Row(
        Modifier.fillMaxWidth().heightIn(min = ThirdLineHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        outcomeMark(call)?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(16.dp)) }
        Text(outcomeWords(call), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun outcomeMark(call: CallHistory.Call): ImageVector? = when (call.status) {
    Status.NOT_RECORDED, Status.GREETING_FAILED -> Icons.Filled.Warning
    Status.SKIPPED, Status.TOO_SHORT, Status.RECORDING_OFF, Status.PHONE_CALLS_OFF, Status.ASK_FIRST, Status.NO_RECORDING -> CallIcons.NotRecorded
    Status.GREETING_HANGUP, Status.HUNG_UP_BY_YOU, Status.TEST_CALL -> messageIcon
    Status.IN_TRASH, Status.DELETED -> Icons.Filled.Delete
    Status.RECORDED, Status.PENDING, Status.NOT_CONNECTED, Status.OUT_OF_REACH -> null
}

/** What became of the call, in a few words, with how long it was where it
 *  connected: "3:12 · Recording was off". */
internal fun outcomeWords(call: CallHistory.Call): String =
    listOfNotNull(callLength(call.seconds).takeIf { call.status != Status.NOT_CONNECTED }, statusWords(call))
        .joinToString(" · ")

/** What became of a call with no recording, in a few words. */
private fun statusWords(call: CallHistory.Call): String = when (call.status) {
    Status.RECORDED -> ""
    Status.GREETING_HANGUP -> Strings.get(R.string.callrows_hung_up_during_the_greeting)
    // The caller's, beside it, is missed in the call log and drawn so: the
    // words say who, or two rows read the same with two arrows (the Honor,
    // 2026-12-06). As long as the caller's: "You hung up during the
    // greeting" was cut short in Deck and Multitrack on the Honor's 359 dp
    // (the user chose these words, 2026-12-06).
    Status.HUNG_UP_BY_YOU -> Strings.get(R.string.callrows_you_hung_up_at_the_greeting)
    Status.GREETING_FAILED -> Strings.get(R.string.callrows_greeting_could_not_play)
    Status.TEST_CALL -> Strings.get(R.string.callrows_answering_machine_test)
    Status.IN_TRASH -> Strings.get(R.string.callrows_in_recently_deleted)
    Status.DELETED -> Strings.get(R.string.callrows_recording_deleted)
    Status.OUT_OF_REACH -> Strings.get(R.string.callrows_recording_out_of_reach)
    Status.SKIPPED -> Strings.get(R.string.callrows_left_out_by_your_rules)
    Status.TOO_SHORT -> Strings.get(R.string.callrows_too_short)
    Status.PENDING -> Strings.get(R.string.callrows_recorded_not_saved_yet)
    Status.RECORDING_OFF -> Strings.get(R.string.callrows_recording_was_off)
    Status.PHONE_CALLS_OFF -> Strings.get(R.string.callrows_phone_calls_off)
    Status.ASK_FIRST -> Strings.get(R.string.callrows_ask_first_not_recorded)
    Status.NOT_RECORDED -> Strings.get(R.string.callrows_not_recorded)
    Status.NO_RECORDING -> Strings.get(R.string.callrows_no_recording)
    Status.NOT_CONNECTED -> kindWord(call)
}

private fun kindWord(call: CallHistory.Call): String = when (call.kind) {
    Kind.INCOMING -> Strings.get(R.string.callrows_incoming)
    Kind.OUTGOING -> if (call.status == Status.NOT_CONNECTED) Strings.get(R.string.callrows_no_answer) else Strings.get(R.string.callrows_outgoing)
    Kind.MISSED -> Strings.get(R.string.callrows_missed)
    Kind.DECLINED -> Strings.get(R.string.callrows_declined)
    Kind.BLOCKED -> Strings.get(R.string.callrows_blocked)
    Kind.VOICEMAIL -> Strings.get(R.string.callrows_voicemail)
    Kind.OTHER -> Strings.get(R.string.callrows_answered_elsewhere)
}

/** "3:21", from the call log's seconds. */
internal fun callLength(seconds: Int): String = minutesSeconds(seconds.toLong())

@Composable
private fun MemoCallRow(call: CallHistory.Call, day: Day) {
    val c = memoColors()
    val scheme = MaterialTheme.colorScheme
    // Nothing to open here, but a finger still lifts the card: the press a
    // clickable row reports, without the click.
    val press = rememberRowPress()
    Column(
        Modifier
            .memoCard(pressedFace(c.card, press.lift), c.cardEdge, lift = { press.lift })
            .reportsPress(press.source),
    ) {
        RowHead(
            modifier = Modifier.memoHead(),
            avatar = { CallerAvatar(call.label, call.photo, size = RowPhoto) },
        ) {
            NameLine(call.label, call.favorite, MaterialTheme.typography.bodyLarge)
            CallMeta(call, day, MaterialTheme.typography.bodySmall, scheme.onSurfaceVariant)
            Outcome(call, MaterialTheme.typography.bodySmall, scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeckCallRow(call: CallHistory.Call, day: Day) {
    val scheme = MaterialTheme.colorScheme
    val c = deckColors()
    val mono = deckMono
    val press = rememberRowPress()
    RowHead(
        modifier = Modifier
            .deckTrack(lift = { press.lift }, press = c.rowPlaying)
            .reportsPress(press.source),
        avatar = { CallerAvatar(call.label, call.photo, size = RowPhoto) },
    ) {
        NameLine(call.label, call.favorite, MaterialTheme.typography.bodyLarge)
        CallMeta(call, day, mono, scheme.onSurfaceVariant)
        Outcome(call, mono, scheme.onSurfaceVariant)
    }
}

/**
 * Multitrack: the lane of a call with no recording holds an empty clip - an
 * outline in the caller's colour, dashed, with nothing inside: a region where
 * no audio was laid down.
 */
@Composable
private fun MultitrackCallRow(call: CallHistory.Call, day: Day) {
    val c = multitrackColors()
    val hue = hueFor(call.label, c)
    val press = rememberRowPress()
    RowHead(
        modifier = Modifier.multitrackRow(c).reportsPress(press.source),
        avatar = {
            // No ring and no shadow of its own, as a recording's photo on a
            // lane (Khaled, 2026-12-07).
            CallerAvatar(call.label, call.photo, size = RowPhoto, container = hue.copy(alpha = c.tint), content = hue, edge = null, lifted = false)
        },
        gap = 10.dp,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // No shadow: an empty region has no face to cast one, and a
                // shadow behind it showed its whole rectangle through the lane
                // (Khaled, 2026-12-07). Under a finger the region fills with
                // the caller's own tint instead - one highlight, in the clip's
                // rounded shape, and the lane under it stays still.
                .drawBehind {
                    val up = press.lift
                    if (up > 0f) {
                        drawRoundRect(
                            color = hue.copy(alpha = c.tint * up),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(8.dp.toPx()),
                        )
                    }
                    val line = 1.dp.toPx()
                    val dash = 4.dp.toPx()
                    drawRoundRect(
                        color = hue.copy(alpha = c.edge),
                        topLeft = Offset(line / 2, line / 2),
                        size = Size(size.width - line, size.height - line),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                        style = Stroke(width = line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.75f))),
                    )
                }
                .padding(MultitrackClipPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NameLine(call.label, call.favorite, multitrackName.copy(color = c.text))
            CallMeta(call, day, multitrackMono, c.muted)
            Outcome(call, multitrackMono, c.muted)
        }
    }
}
