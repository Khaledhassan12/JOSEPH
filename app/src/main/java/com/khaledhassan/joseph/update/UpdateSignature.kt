package com.khaledhassan.joseph.update

import android.content.Context
import android.content.pm.PackageManager
import com.khaledhassan.joseph.hex
import java.io.File
import java.security.MessageDigest

/**
 * Whether the downloaded APK is signed with the key of the app that is running.
 *
 * Android installs an update over an app only when the signing certificate is
 * the same, so a different one would end in the system's refusal. Released
 * builds all carry one key; a debug build from the Actions tab does not. This
 * lets the sheet say so in plain words before the installer is opened, instead
 * of leaving the system's refusal to explain it.
 *
 * Read from the file with the package manager, nothing is installed. Null
 * (unknown) is never treated as a difference: the installer opens as before.
 */
internal object UpdateSignature {

    /** True only when both sets are known and the APK's signers do not include
     *  the running app's. An APK that was rotated from the running key lists
     *  it in its history, which the caller passes in [apk]. */
    fun differs(installed: Set<String>, apk: Set<String>): Boolean =
        installed.isNotEmpty() && apk.isNotEmpty() && installed.none { it in apk }

    /** Null when either side cannot be read. */
    fun differs(context: Context, file: File): Boolean? = runCatching {
        val pm = context.packageManager
        val flag = PackageManager.GET_SIGNING_CERTIFICATES
        val mine = pm.getPackageInfo(context.packageName, flag).signingInfo ?: return null
        val theirs = pm.getPackageArchiveInfo(file.path, flag)?.signingInfo ?: return null
        val installed = mine.signingCertificateHistory.orEmpty().toList().map { sha(it.toByteArray()) }.toSet()
        // The history lists every key the APK has been signed with, so a
        // rotation from the running key still counts as the same app.
        val apk = (theirs.signingCertificateHistory.orEmpty().toList() + theirs.apkContentsSigners.orEmpty().toList())
            .map { sha(it.toByteArray()) }.toSet()
        differs(installed, apk)
    }.getOrNull()

    private fun sha(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))
}
