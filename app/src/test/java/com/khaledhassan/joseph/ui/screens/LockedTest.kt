package com.khaledhassan.joseph.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithTag
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.LinksWhileLocked
import com.khaledhassan.joseph.ui.MESSAGE_SHEET
import com.khaledhassan.joseph.ui.MessageUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * Joseph locked: nothing opens, nothing acts.
 *
 * The lock is a drawing over the app, inside the app's own window (LockGate),
 * and a sheet is a window of its own, above it - which is how the announcement
 * sheet came to be drawn over the lock screen (Khaled, 2026-12-10). So the
 * lock is published (LocalAppLocked) and every window Joseph would open asks
 * it, and a notification's link waits where it is until the phone says yes.
 *
 * These are the tests that fail without that: a message drawn while locked,
 * and a link acted on while locked.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class LockedTest : ScreenTest() {

    private val message = MessageUi(
        title = "Joseph 1.18 is out",
        body = "One small thing changed: the messages you read here come straight from me.",
    )

    /** The notice's tap, with the app locked: the message is kept, and the
     *  sheet it would open is not drawn - not in a window of its own, over the
     *  lock. */
    @Test fun aMessageIsNotDrawnWhileJosephIsLocked() {
        val state = Fixtures.ready().copy(message = message)
        show(locked = true) { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithTag(MESSAGE_SHEET).assertDoesNotExist()
    }

    /** The same state with the lock open: the sheet is there, so the test
     *  above is about the lock and not about a message that never draws. */
    @Test fun theSameMessageIsDrawnOnceJosephIsOpen() {
        val state = Fixtures.ready().copy(message = message)
        show(locked = false) { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithTag(MESSAGE_SHEET).assertExists()
    }

    /**
     * Every kind of link waits, and the one that is waiting runs the moment
     * the lock opens: a message's sheet, an update's sheet and Settings, the
     * folder picker, a recording played, a plain open at Home. Not one of them
     * may act while the lock is up.
     */
    @Test fun noLinkActsWhileJosephIsLocked() {
        val acted = mutableListOf<DeepLink.Link>()
        val kinds = listOf(
            DeepLink.Kind.MESSAGE,
            DeepLink.Kind.UPDATE,
            DeepLink.Kind.CHOOSE_FOLDER,
            DeepLink.Kind.PLAY,
            DeepLink.Kind.HOME,
        )
        var link by mutableStateOf<DeepLink.Link?>(null)
        var locked by mutableStateOf(true)
        show { LinksWhileLocked(link, locked) { acted += it } }

        for (kind in kinds) {
            link = DeepLink.Link(kind, "a-slug")
            compose.waitForIdle()
            assertTrue("$kind acted while Joseph was locked: $acted", acted.isEmpty())
        }

        locked = false
        compose.waitForIdle()
        assertEquals("the waiting link did not run once Joseph opened", listOf(DeepLink.Link(kinds.last(), "a-slug")), acted)
    }
}
