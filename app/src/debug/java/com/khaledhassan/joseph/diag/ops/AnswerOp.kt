package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent

// The answering machine, for tools/emulator_checks.py: a
// greeting from a raw 48 kHz mono PCM file the shell put
// where this app can read it, the switch on, and both
// handed to the recorder.
//   --es op answer --es greeting /data/local/tmp/jemrec-test-greeting.pcm
internal object AnswerOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        val path = intent.getStringExtra("greeting")
        val text = runCatching {
            if (path != null) {
                com.khaledhassan.joseph.answering.Greeting.save(appContext, java.io.File(path).readBytes())
            }
            com.khaledhassan.joseph.answering.AnsweringMachine.setEnabled(appContext, intent.getBooleanExtra("on", true))
            // All of it: the recording mode a check set too.
            com.khaledhassan.joseph.capture.CaptureDaemon.pushMode(appContext)
            val set = com.khaledhassan.joseph.capture.CaptureDaemon.setAnswering(appContext)
            "greeting ${com.khaledhassan.joseph.answering.Greeting.seconds(appContext)} s, " +
                "wire ${com.khaledhassan.joseph.answering.AnsweringMachine.wire(appContext)}, recorder took it: $set, " +
                "recorder has ${com.khaledhassan.joseph.capture.CaptureDaemon.greetingId(appContext)?.bytes} bytes"
        }.getOrElse { "failed: $it" }
        report(appContext, "answer", text)
    }
}
