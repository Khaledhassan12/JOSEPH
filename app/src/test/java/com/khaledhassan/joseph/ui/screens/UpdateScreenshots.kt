package com.khaledhassan.joseph.ui.screens

import com.khaledhassan.joseph.update.Release
import com.khaledhassan.joseph.update.UpdateDownload
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.UpdateUi
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.LookChoice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * Check for updates' sheet, as drawn, against the PNGs in
 * app/src/test/screenshots: a release found, a download going, a finished
 * download (Install ready, and Download again under it), a failure with its
 * reason, a file that came down wrong, and the one screen Android sends the
 * user to when it has not been allowed to install from Joseph.
 *
 * The sheet is a window of its own over Settings, so these are taken with
 * snapWithDialog: the sheet is the screen here, and the settings behind it
 * only show at its edges.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class UpdateScreenshots : ScreenTest() {

    private companion object {
        const val SIZE = 13_400_000L

        /** A release as GitHub would hand it over, hash and all. */
        val RELEASE = Release(
            versionName = "1.16.1",
            versionCode = 11601,
            title = "Joseph 1.16.1",
            notes = "**What is new**\n\n" +
                "- The sheet and the notification show the same download, and one Cancel stops both.\n" +
                "- A finished download says Install ready, even after Android's installer is closed.\n" +
                "- Download again, when a download came down wrong.\n",
            publishedAt = Fixtures.NOW,
            pageUrl = "https://github.com/Khaledhassan12/JOSEPH/releases/tag/1.16.1",
            apkUrl = "https://github.com/Khaledhassan12/JOSEPH/releases/download/1.16.1/joseph-1.16.1.apk",
            apkSize = SIZE,
            apkShaUrl = "https://github.com/Khaledhassan12/JOSEPH/releases/download/1.16.1/joseph-1.16.1.apk.sha256",
            apkSha256 = "9f2c4a7b1e5d8063c41b9a2e7f05d3b6c8e1a4f7092b5d3c6e8a1f4b7d0c2e59",
        )
    }

    /** The sheet open over Settings, as the app draws it: [update] is what the
     *  controller has said so far. */
    private fun sheet(update: UpdateUi, look: LookChoice = LookChoice()) {
        val state: UiState = Fixtures.ready().copy(screen = Screen.SETTINGS, update = update)
        show(1f, look) { AppScaffold(state, viewModel(state)) }
        compose.waitForIdle()
    }

    /** A release found, and nothing started yet. */
    private fun found(download: UpdateDownload.State? = null, cannotInstall: Boolean = false) = UpdateUi(
        installedVersion = "1.16.0",
        installedCode = 11600,
        release = RELEASE,
        sheet = true,
        answered = true,
        cannotInstall = cannotInstall,
        download = download,
    )

    @Test fun aReleaseIsFound() {
        sheet(found())
        snapWithDialog("update-available")
    }

    @Test fun theDownloadGoes() {
        sheet(found(UpdateDownload.State(UpdateDownload.Status.RUNNING, 5_360_000, SIZE)))
        snapWithDialog("update-downloading")
    }

    /** The end Khaled asked for: Install ready, with Download again under it,
     *  and no way to start a second download by accident. */
    @Test fun theDownloadIsWhole() {
        sheet(found(UpdateDownload.State(UpdateDownload.Status.DONE, SIZE, SIZE)))
        snapWithDialog("update-done")
    }

    @Test fun theDownloadFailsWithItsReason() {
        sheet(
            found(
                UpdateDownload.State(
                    UpdateDownload.Status.FAILED, 2_100_000, SIZE, UpdateDownload.Failure.NETWORK,
                ),
            ),
        )
        snapWithDialog("update-failed")
    }

    /** A file whose hash is not the release's: its own words, and the same
     *  way out. */
    @Test fun aFileThatCameDownWrong() {
        sheet(
            found(
                UpdateDownload.State(
                    UpdateDownload.Status.FAILED, 0, 0, UpdateDownload.Failure.CORRUPT,
                ),
            ),
        )
        snapWithDialog("update-corrupt")
    }

    /** Android has not been allowed to install from Joseph: the sheet says
     *  which screen, and the tap goes there. */
    @Test fun installsAreNotAllowedYet() {
        sheet(found(cannotInstall = true))
        snapWithDialog("update-allow-installs")
    }

    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun theDownloadIsWholeInArabic() {
        sheet(found(UpdateDownload.State(UpdateDownload.Status.DONE, SIZE, SIZE)))
        snapWithDialog("update-done-arabic")
    }

    @Test fun theDownloadIsWholeInTheDark() {
        sheet(
            found(UpdateDownload.State(UpdateDownload.Status.DONE, SIZE, SIZE)),
            LookChoice(Look.DECK, LightDark.DARK),
        )
        snapWithDialog("update-done-dark")
    }
}
