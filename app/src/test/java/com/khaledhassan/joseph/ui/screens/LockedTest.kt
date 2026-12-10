package com.khaledhassan.joseph.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.applock.APP_LOCK_SHEET
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.LinksWhileLocked
import com.khaledhassan.joseph.ui.MESSAGE_SHEET
import com.khaledhassan.joseph.ui.MessageUi
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UPDATE_SHEET
import com.khaledhassan.joseph.ui.UpdateUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    /**
     * The two windows Settings opens. They are sheets like the message's, and
     * would paint over the lock for the same reason: Check Updates' sheet, and
     * the lock's own - the one the switch opens - which must never be drawn
     * over the lock it is setting up.
     */
    @Test fun theUpdatesSheetIsNotDrawnWhileJosephIsLocked() {
        val state = settingsWithUpdates()
        show(locked = true) { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithTag(UPDATE_SHEET).assertDoesNotExist()
    }

    /** The same state with the lock open, so the pair is about the lock. */
    @Test fun theUpdatesSheetIsDrawnOnceJosephIsOpen() {
        val state = settingsWithUpdates()
        show(locked = false) { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithTag(UPDATE_SHEET).assertExists()
    }

    @Test fun theLockSheetWaitsWhileJosephIsLocked() {
        assertFalse(
            "the lock's own sheet was drawn over the lock",
            theLockSheetWhile(locked = true),
        )
    }

    /** The control: on an open Joseph the switch does open it, so the test
     *  above is about the lock and not about a switch that never works. */
    @Test fun theLockSheetIsDrawnOnceJosephIsOpen() {
        assertTrue(
            "the switch did not open the lock's sheet on an open Joseph",
            theLockSheetWhile(locked = false),
        )
    }

    private fun settingsWithUpdates() = Fixtures.ready().copy(
        screen = Screen.SETTINGS,
        update = UpdateUi(sheet = true),
    )

    /** Settings with the lock's switch tapped: whether the sheet it opens is
     *  there. The switch is the only way in, so the tap is what a finger does;
     *  the lock is the only thing that decides whether it draws. */
    private fun theLockSheetWhile(locked: Boolean): Boolean {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS)
        show(locked = locked) { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithText(Strings.get(R.string.settings_lock_joseph))
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        return compose.onAllNodesWithTag(APP_LOCK_SHEET).fetchSemanticsNodes().isNotEmpty()
    }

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
