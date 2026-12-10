package com.khaledhassan.joseph.applock

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether Joseph is locked right now: true from the moment the lock is seen
 * until the phone says yes.
 *
 * WHY EVERY WINDOW ASKS. The lock is drawn over the app, inside the app's own
 * window (LockGate). A sheet or a dialog is not in that window: it opens one of
 * its own, above the activity's, so anything composed while locked paints over
 * the lock instead of under it - the announcement sheet drawn over the lock
 * screen, 2026-12-10. So everything that opens a window asks this first, and
 * nothing a notification's link asks for happens while it is true (MainScreen,
 * LinksWhileLocked): the link waits, and runs over the page the user lands on
 * once the lock opens.
 *
 * False by default: a screen drawn without the gate - a preview, or a test
 * that is not about the lock - is an open Joseph, as it always was.
 *
 * STATIC, AND WHY. The value turns twice in a session, locked and unlocked,
 * and when it turns the whole tree behind the lock is drawn again anyway -
 * there is nothing to be saved by having each reader watch it on its own.
 */
val LocalAppLocked = staticCompositionLocalOf { false }
