package com.khaledhassan.joseph.capture

/**
 * What the call service's own notification says (CallMonitorService), from
 * what the service knows at that moment. Pure.
 */
internal object CallNotice {

    data class State(
        /** The recorder's wakes say a call is up. */
        val callUp: Boolean,
        /** The recorder is recording it. */
        val recording: Boolean,
        /** A save failed: the user is told why, by tapping. */
        val notRecording: Boolean,
        /** The recording stopped mid-call, and whether it is tried again. */
        val stopped: Stopped? = null,
        /** The ticket of the message the answering machine is taking, if one is. */
        val messageTicket: String?,
        /** That message is a test call of the answering machine. */
        val testing: Boolean,
        /** Watching the recorder after a USB cable went in or came out. */
        val checkingRecorder: Boolean,
        /** Up only to post the background-kill warning. */
        val warningOnly: Boolean,
        /** Ask first's ticket for the call up, while Record can still be
         *  tapped (RecordPrompt.ticket): not answered, or answered Not now. */
        val recordTicket: String? = null,
        /** A phone call, and phone calls are switched off: up here only once
         *  the user took one the answering machine answered, its message
         *  kept and the rest not recorded, or once a recorder lost during a
         *  recorded one came back to the switch off. */
        val phoneCallsOff: Boolean = false,
        /** The same for a messenger's call, its app switched off since it
         *  began. */
        val messengerOff: Boolean = false,
    )

    data class Notice(
        val title: String,
        val text: String,
        /** Shown after Android's ten seconds, if still up, rather than at once. */
        val deferred: Boolean,
        /** The ticket Talk to them and Hang up carry; no buttons without one. */
        val buttonTicket: String?,
        /** The ticket Record carries; no Record without one. */
        val recordTicket: String? = null,
    )

    enum class Stopped {
        /** Being tried again: the recorder's capture, failed too often,
         *  every 10 s (RestartPolicy), or stalled - nothing reached the
         *  recording for 5 s, no read failing (StallWatch) - or the recorder
         *  itself, found gone mid-call, every 30 s or at once on Wi-Fi's
         *  return (RecorderWatch). */
        TRYING,

        /** The encoder or its file ended: nothing more of this call. */
        FOR_GOOD,
    }

    /** Every line the notification can say, with its English wording. The
     *  wording the user sees comes through [of]'s `say`, which the service
     *  gives the phone's language; the English here is what the plain JVM
     *  tests read. */
    enum class Line(val english: String) {
        CHECKING_JOSEPH("Checking Joseph"),
        KEEPS_RUNNING("Making sure it keeps running"),
        CHECKING_RECORDER("Checking the recorder"),
        CABLE_CHANGED("A USB cable went in or came out"),
        TESTING_MACHINE("Testing the answering machine"),
        GREETING_TO_CALLER("Your greeting is playing to the caller"),
        TAKING_MESSAGE("Taking a message"),
        GREETING_MIC_MUTED("Your greeting is playing; your microphone is muted"),
        RECORDING_STOPPED("Recording stopped"),
        TRYING_AGAIN("Trying again - this part of the call is not recorded"),
        REST_NOT_RECORDED("The rest of this call is not recorded"),
        RECORDING_CALL("Recording call"),
        SAVING_CALL("Saving this call"),
        NOT_RECORDING("Not recording this call"),
        TAP_RECORD("Tap Record to record it from now on"),
        TAP_TO_SEE_WHY("Tap to see why"),
        PHONE_CALLS_OFF("Phone calls are off in Settings"),
        MESSENGER_OFF("This app\'s calls are off in Settings"),
        CALL_IN_PROGRESS("Call in progress"),
        HANDLING_CALL("Joseph is handling this call"),
    }

    fun of(s: State, say: (Line) -> String = { it.english }): Notice {
        val ticket = s.messageTicket
        // Only the cable watch, no call: a check that ends in seconds when the
        // cable changed nothing, and so the one notification here that waits.
        val cableOnly = s.checkingRecorder && !s.callUp && !s.recording && ticket == null
        // The background-kill warning's wake, no call and no cable watch: over
        // as soon as the warning is posted, so it waits, and is never seen.
        val warningWake = s.warningOnly && !s.checkingRecorder && !s.callUp && !s.recording && ticket == null
        // Ask first, the call not recorded: Record here to its end, whatever
        // became of the question - answered Not now, swiped away, or still up.
        // Until 1.8 Not now was the last word on a call, and a user on One UI,
        // where a banner goes by itself, found no way back to it.
        val record = s.recordTicket?.takeIf { s.callUp && !s.recording && ticket == null }
        // This service only exists during a call, so the notification only
        // says what it is doing about THIS call. "Recording call" while it
        // records; "Call in progress" in the gap before recording starts.
        val (title, text) = when {
            warningWake -> Line.CHECKING_JOSEPH to Line.KEEPS_RUNNING
            cableOnly -> Line.CHECKING_RECORDER to Line.CABLE_CHANGED
            ticket != null && s.testing -> Line.TESTING_MACHINE to Line.GREETING_TO_CALLER
            ticket != null -> Line.TAKING_MESSAGE to Line.GREETING_MIC_MUTED
            s.recording && s.stopped == Stopped.TRYING -> Line.RECORDING_STOPPED to Line.TRYING_AGAIN
            s.recording && s.stopped == Stopped.FOR_GOOD -> Line.RECORDING_STOPPED to Line.REST_NOT_RECORDED
            s.recording -> Line.RECORDING_CALL to Line.SAVING_CALL
            record != null -> Line.NOT_RECORDING to Line.TAP_RECORD
            s.notRecording -> Line.NOT_RECORDING to Line.TAP_TO_SEE_WHY
            s.callUp && s.phoneCallsOff -> Line.NOT_RECORDING to Line.PHONE_CALLS_OFF
            s.callUp && s.messengerOff -> Line.NOT_RECORDING to Line.MESSENGER_OFF
            else -> Line.CALL_IN_PROGRESS to Line.HANDLING_CALL
        }
        return Notice(say(title), say(text), deferred = cableOnly || warningWake, buttonTicket = ticket, recordTicket = record)
    }
}
