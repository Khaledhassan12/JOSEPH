package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.khaledhassan.joseph.answering.Greeting
import com.khaledhassan.joseph.answering.GreetingFile
import java.io.File

// An audio file made the greeting as a picked one is (GreetingFile), without
// the picker: for tools/emulator_checks.py's greeting_file, which has nine
// formats to read and picks one of them in Android's own picker. Kept by the
// app alone, not sent to the recorder.
//   --es op greetingfile --es path /data/local/tmp/jemrec-test-file.flac
internal object GreetingFileOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        val read = GreetingFile.read(appContext, Uri.fromFile(File(intent.getStringExtra("path")!!)))
        val take = (read as? GreetingFile.Read.Made)?.take
        val text = if (take is Greeting.Take.Usable) {
            Greeting.save(appContext, take.pcm)
            "made ${take.pcm.size} bytes"
        } else {
            "not made: ${take ?: read}"
        }
        report(appContext, "greetingfile", text)
    }
}
