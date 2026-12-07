package com.khaledhassan.joseph.language

import android.content.Context
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * The app's words, for the code that has no Compose scope or Context at hand:
 * the helpers that build a summary, a notification's text, a report line.
 *
 * It reads from the resources of the language the app is set to
 * ([Language.wrap]), made when the process starts ([init]) and again when
 * Settings changes the language ([Language.set]). A screen reads its words
 * through stringResource instead, which is the same thing in the same
 * language. Arguments are all formatted as text (%1$s), so a number is in
 * Latin digits in every language, as the looks' fonts need.
 */
object Strings {
    @Volatile private var resources: Resources? = null

    /**
     * Only for tests: where to get a context when [init] never ran. Robolectric
     * runs its tests under the plain Application, not JemRecApp (see
     * robolectric.properties), so nothing there starts the words; the supplier is
     * asked on the first use, when the test's Application exists.
     */
    @Volatile private var testSource: (() -> Context)? = null

    /** Takes the language from [context]'s application: call at the start of the process, and after a change. */
    fun init(context: Context) {
        resources = Language.wrap(context.applicationContext).resources
    }

    /** Test setup: forget the last test's words and take them from [source] when first needed. */
    fun useForTest(source: () -> Context) {
        resources = null
        testSource = source
    }

    /** Whether the app's words are Arabic now: its choice, or the phone's when it follows the phone. */
    fun isArabic(): Boolean = resources().configuration.locales[0].language == "ar"

    /**
     * [id]'s words, with nothing to put in them.
     *
     * An overload of the one below rather than a call to it with no
     * arguments: that one hands every string to String.format, placeholder or
     * none - a formatter, a parse of the format and a StringBuilder for a
     * word like "Missed", which rows ask for as they compose, three times a
     * second while a recording plays. This is the resources' own lookup, and
     * the compiler picks it wherever nothing is to be put in.
     */
    fun get(@StringRes id: Int): String = resources().getString(id)

    fun get(@StringRes id: Int, vararg args: Any?): String = resources().getString(id, *args)

    /** The text for [count], in the language's own plural forms; [args] fill the placeholders. */
    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any?): String =
        resources().getQuantityString(id, count, *args)

    private fun resources(): Resources =
        resources ?: testSource?.let { Language.wrap(it().applicationContext).resources } ?: error("Strings.init(context) has not been called: it runs in JemRecApp.onCreate")
}
