package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The Developer, as drawn: the row in Settings that opens it, and the page -
 * his name and the version, what the app has recorded, the two charts, the
 * stack, the three links, the version history and the credit line.
 *
 * The numbers on it are the fixtures' own recordings, counted the way the
 * screen counts them: nothing is typed in for the picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class DeveloperScreenshots : ScreenTest() {

    private fun page(state: UiState) {
        val vm = viewModel(state)
        show { AppScaffold(state, vm) }
    }

    private fun developer(version: String = "1.17.3") =
        Fixtures.ready().copy(screen = Screen.DEVELOPER, appVersion = version)

    /** The row, at the bottom of Settings where it lives: under About, after
     *  the version. */
    @Test fun theRowInSettings() {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS, appVersion = "1.17.3")
        page(state)
        compose.onNodeWithText("The Developer").performScrollTo()
        snap("settings-developer")
    }

    @Config(qualifiers = "+night")
    @Test fun thePageDark() {
        page(developer())
        snap("developer-dark")
    }

    @Test fun thePageLight() {
        page(developer())
        snap("developer")
    }

    /** Arabic, where the page reads from the right. */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-night-hdpi")
    @Test fun thePageArabic() {
        page(developer())
        snap("developer-arabic")
    }

    /** A phone with nothing recorded yet: the page says so rather than
     *  drawing empty charts. */
    @Test fun nothingRecordedYet() {
        page(developer().copy(recordings = emptyList()))
        snap("developer-nothing-yet")
    }
}
