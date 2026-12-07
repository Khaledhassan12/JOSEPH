package com.khaledhassan.joseph.applock

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs

/**
 * The app lock: which protection Joseph asks for, or none.
 *
 * ONE KEY, AND ITS ABSENCE IS "OFF". The switch in Settings is off until a
 * method is written here, and the method is only written when the sheet has
 * actually seen the phone check the user - so a half-finished setup leaves
 * Joseph as it was, open, rather than locked behind something never proved to
 * work. Turning the lock off removes the key.
 *
 * In [Prefs] with every other setting, so a Start fresh clears it with the
 * rest: a phone handed on to someone else comes up open, as it does today.
 */
internal object AppLock {

    const val KEY_METHOD = "app_lock_method"

    /** The method the user picked, or null when Joseph is not locked. */
    fun method(context: Context): LockMethod? = runCatching {
        Prefs.of(context).getString(KEY_METHOD, null)
            ?.let { saved -> LockMethod.entries.firstOrNull { it.name == saved } }
    }.getOrNull()

    fun lock(context: Context, method: LockMethod) {
        Prefs.of(context).edit { putString(KEY_METHOD, method.name) }
    }

    fun unlock(context: Context) {
        Prefs.of(context).edit { remove(KEY_METHOD) }
    }

    /**
     * Whether this run of the process has been unlocked already.
     *
     * The lock is not a flag in a saved-state bundle, and not a preference
     * either. A bundle survives the phone turning the window round - which
     * must not lock the app again, the user did nothing - and also survives
     * Android ending the process and bringing it back, which must. This lives
     * with the process: turned round, the same process keeps it; killed and
     * started again, the next process begins locked.
     */
    @Volatile
    var open: Boolean = false
}
