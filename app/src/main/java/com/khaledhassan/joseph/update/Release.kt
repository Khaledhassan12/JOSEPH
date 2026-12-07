package com.khaledhassan.joseph.update

import com.khaledhassan.joseph.ui.ReleaseNotesText

/**
 * A release published on the project's own GitHub, as Settings' Check Updates
 * sheet shows it: the version, the words its author wrote for it, and the APK
 * that goes with it.
 *
 * ONLY WHAT THE SHEET DRAWS. GitHub's answer carries twenty-odd fields per
 * release; these are the ones a person reads on the sheet, and the ones the
 * download and the install need. Anything else the API adds later is ignored
 * rather than stored.
 */
data class Release(
    /** The version as its tag gives it, without the "v": "1.9.0". */
    val versionName: String,
    /** [versionName] as the versionCode convention counts it (Versions.codeOf). */
    val versionCode: Int,
    /** The release's title, as published - "Joseph 1.9.0" when it has none. */
    val title: String,
    /** The release's notes, as written: markdown, drawn as text. */
    val notes: String,
    val publishedAt: Long,
    /** Its page on GitHub, for the releases that ship no APK. */
    val pageUrl: String,
    /** The .apk asset's download URL, or null for a release that has none -
     *  a source-only release, or one published before the workflow attached
     *  one. */
    val apkUrl: String?,
    val apkSize: Long,
    /** The `.apk.sha256` asset's download URL, or null for a release published
     *  before the workflow wrote one. */
    val apkShaUrl: String? = null,
    /** The APK's SHA-256, lowercase hex, once it has been read - the check the
     *  phone makes on the file it downloaded before handing it to Android. */
    val apkSha256: String? = null,
) {
    val hasApk: Boolean get() = apkUrl != null

    /**
     * The first of [notes], in one line, as a notification says it: the
     * markdown taken off - its headings, its bullets, its emphasis - and the
     * words after [max] left out with an ellipsis. Empty for a release with no
     * notes, which the caller words itself.
     */
    /**
     * What the notification says: the "what is new" part of the notes in one
     * language ([arabic] or English), without the title, the section labels or
     * the "good to know" part after the first label, and cut at [max].
     */
    fun noticeText(arabic: Boolean, max: Int = 300): String {
        val label = Regex("""\*\*[^*]+\*\*""")
        var labels = 0
        val kept = ReleaseNotesText.forLanguage(notes, arabic).lineSequence().map { it.trim() }.filter { line ->
            when {
                line.isEmpty() || line.startsWith("#") -> false
                line.matches(Regex("""([-*_]\s*){3,}""")) -> false
                line.matches(label) -> { labels++; false }
                else -> labels < 2
            }
        }.joinToString("\n")
        return copy(notes = kept).summary(max)
    }

    fun summary(max: Int = 140): String {
        val plain = notes.lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("#").removePrefix(">").trim()
                    .removePrefix("-").removePrefix("*").trim()
                    .replace("**", "").replace("__", "").replace("`", "")
            }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
        return cut(plain, max)
    }

    /**
     * The first thing the notes say, in one line, in the language asked for:
     * what a list of versions shows beside each number. Headings, section
     * labels, bullets and emphasis come off, and the line is cut at [max] - a
     * version's one line, not its changelog.
     */
    fun headline(arabic: Boolean, max: Int = 90): String {
        val first = ReleaseNotesText.forLanguage(notes, arabic).lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotEmpty() && !line.startsWith("#") && !line.matches(RULE) && !line.matches(LABEL)
            } ?: return ""
        val plain = first
            .removePrefix("-").removePrefix("*").removePrefix(">").trim()
            .replace("**", "").replace("__", "").replace("`", "")
            .replace(Regex("\\s+"), " ")
        return cut(plain, max)
    }

    /** [text] cut at [max] on a word, with an ellipsis when anything is left out. */
    private fun cut(text: String, max: Int): String {
        if (text.length <= max) return text
        val head = text.take(max)
        val lastSpace = head.lastIndexOf(' ')
        return (if (lastSpace > max / 2) head.take(lastSpace) else head).trimEnd() + "…"
    }
}

private val RULE = Regex("""([-*_]\s*){3,}""")
private val LABEL = Regex("""\*\*[^*]+\*\*""")

/**
 * One release as a compact line, in both languages: what the sheet shows
 * beside a version number, read in whichever language the app is set to.
 * Stored, so a phone with no network can still show what it missed.
 */
data class ReleaseLine(
    val versionName: String,
    val english: String,
    val arabic: String,
) {
    fun line(arabic: Boolean): String = if (arabic) this.arabic else english

    companion object {
        fun of(release: Release): ReleaseLine = ReleaseLine(
            versionName = release.versionName,
            english = release.headline(arabic = false),
            arabic = release.headline(arabic = true),
        )
    }
}

/**
 * The version numbers the app compares, and nothing else.
 *
 * ONE CONVENTION, THE ONE gradle.properties WRITES DOWN: versionCode is
 * MAJOR * 10000 + MINOR * 100 + PATCH, and a release's tag is that version
 * with or without a leading "v". The release workflow refuses a tag that does
 * not match gradle.properties, so the tag and the APK inside it agree - and
 * comparing codes rather than names is what keeps "1.10.0" from reading as
 * older than "1.9.0", which a string comparison would.
 */
object Versions {

    /**
     * "1.9.0" as 10900; null for anything that is not a version - a tag with
     * a suffix ("1.9.0-rc1" reads as 1.9.0), or words.
     *
     * A minor or patch of 100 or more is refused rather than allowed to carry
     * into the major: 1.100.0 would otherwise read as 2.0.0 and be installed
     * as a version nobody published.
     */
    fun codeOf(version: String): Int? {
        val trimmed = version.trim().removePrefix("v").removePrefix("V")
        val match = Regex("""^(\d{1,3})(?:\.(\d{1,3}))?(?:\.(\d{1,3}))?""").find(trimmed) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
        val patch = match.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
        if (minor > 99 || patch > 99) return null
        return major * 10000 + minor * 100 + patch
    }

    /** Whether [remote] is a version to install over [installed]. */
    fun isNewer(remote: Int, installed: Int): Boolean = remote > installed
}
