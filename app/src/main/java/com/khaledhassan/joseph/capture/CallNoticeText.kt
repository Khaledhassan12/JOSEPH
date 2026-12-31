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
        CallNotice.Line.CHECKING_JOSEPH -> R.string.calls_now_checking
        CallNotice.Line.KEEPS_RUNNING -> R.string.calls_now_checking_text
        CallNotice.Line.CHECKING_RECORDER -> R.string.calls_now_cable
        CallNotice.Line.CABLE_CHANGED -> R.string.calls_now_cable_text
        CallNotice.Line.TESTING_MACHINE -> R.string.calls_now_testing
        CallNotice.Line.GREETING_TO_CALLER -> R.string.calls_now_testing_text
        CallNotice.Line.TAKING_MESSAGE -> R.string.calls_now_message
        CallNotice.Line.GREETING_MIC_MUTED -> R.string.calls_now_message_text
        CallNotice.Line.RECORDING_STOPPED -> R.string.calls_now_stopped
        CallNotice.Line.TRYING_AGAIN -> R.string.calls_now_stopped_trying
        CallNotice.Line.REST_NOT_RECORDED -> R.string.calls_now_stopped_for_good
        CallNotice.Line.RECORDING_CALL -> R.string.calls_now_recording
        CallNotice.Line.SAVING_CALL -> R.string.calls_now_recording_text
        CallNotice.Line.NOT_RECORDING -> R.string.calls_now_not_recording
        CallNotice.Line.TAP_RECORD -> R.string.calls_now_not_recording_tap_record
        CallNotice.Line.TAP_TO_SEE_WHY -> R.string.callnotice_tap_to_see_why
        CallNotice.Line.PHONE_CALLS_OFF -> R.string.calls_now_not_recording_phone_calls_off
        CallNotice.Line.MESSENGER_OFF -> R.string.calls_now_not_recording_app_off
        CallNotice.Line.CALL_IN_PROGRESS -> R.string.calls_ask_text_app_other
        CallNotice.Line.HANDLING_CALL -> R.string.calls_now_in_progress_text
}

/** The line's text, in the app's language. */
internal fun CallNotice.Line.localized(): String = Strings.get(res())
