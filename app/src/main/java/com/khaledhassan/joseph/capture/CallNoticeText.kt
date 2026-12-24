package com.khaledhassan.joseph.capture

import androidx.annotation.StringRes
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The call notification's lines in the language the user picked. CallNotice
 * itself is plain Kotlin, compiled without Android so its tests run on the
 * JVM, so it names each line and this file gives the line its text.
 */
@StringRes
private fun CallNotice.Line.res(): Int = when (this) {
        CallNotice.Line.CHECKING_JOSEPH -> R.string.callnotice_checking_joseph
        CallNotice.Line.KEEPS_RUNNING -> R.string.callnotice_keeps_running
        CallNotice.Line.CHECKING_RECORDER -> R.string.callnotice_checking_recorder
        CallNotice.Line.CABLE_CHANGED -> R.string.callnotice_cable_changed
        CallNotice.Line.TESTING_MACHINE -> R.string.callnotice_testing_machine
        CallNotice.Line.GREETING_TO_CALLER -> R.string.callnotice_greeting_to_caller
        CallNotice.Line.TAKING_MESSAGE -> R.string.callnotice_taking_message
        CallNotice.Line.GREETING_MIC_MUTED -> R.string.callnotice_greeting_mic_muted
        CallNotice.Line.RECORDING_STOPPED -> R.string.callnotice_recording_stopped
        CallNotice.Line.TRYING_AGAIN -> R.string.callnotice_trying_again
        CallNotice.Line.REST_NOT_RECORDED -> R.string.callnotice_rest_not_recorded
        CallNotice.Line.RECORDING_CALL -> R.string.callnotice_recording_call
        CallNotice.Line.SAVING_CALL -> R.string.callnotice_saving_call
        CallNotice.Line.NOT_RECORDING -> R.string.callnotice_not_recording
        CallNotice.Line.TAP_RECORD -> R.string.callnotice_tap_record
        CallNotice.Line.TAP_TO_SEE_WHY -> R.string.callnotice_tap_to_see_why
        CallNotice.Line.PHONE_CALLS_OFF -> R.string.callnotice_phone_calls_off
        CallNotice.Line.MESSENGER_OFF -> R.string.callnotice_messenger_off
        CallNotice.Line.CALL_IN_PROGRESS -> R.string.callnotice_call_in_progress
        CallNotice.Line.HANDLING_CALL -> R.string.callnotice_handling_call
}

/** The line's text, in the app's language. */
internal fun CallNotice.Line.localized(): String = Strings.get(res())
