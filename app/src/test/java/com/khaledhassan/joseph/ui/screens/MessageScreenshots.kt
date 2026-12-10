package com.khaledhassan.joseph.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.MessageUi
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.LookChoice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A message from the developer, open in the app, against the PNGs in
 * app/src/test/screenshots: its words in English, the same in Arabic, the dark
 * look, and a message that came with a picture.
 *
 * The sheet is a window of its own over the screen the app is on, whatever that
 * is: MainScreen draws it once, above the screen under it (MainScreen, the end),
 * so the notice's tap brings it up over Home as readily as over Settings, and
 * never moves the user anywhere. These are taken with snapWithDialog, as Check
 * for updates' sheet is: the sheet is the picture, the screen behind it at its
 * edges.
 *
 * The words are the ones the last look kept (AnnouncementCheck), already picked
 * out of the message's two languages, so what is drawn here is the sheet and
 * not the fetch - which has its own tests, without a screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class MessageScreenshots : ScreenTest() {

    private companion object {
        val ENGLISH = MessageUi(
            title = "Joseph 1.18 is out",
            body = "One small thing changed: the messages you read here now come " +
                "straight from me, without waiting for a new version of the app.",
        )

        val ARABIC = MessageUi(
            title = "نسخة 1.18 نزلت",
            body = "حاجة صغيرة اتغيرت: الرسايل اللي بتقراها هنا بقت توصلك منّي على طول، " +
                "من غير ما تستنى نسخة جديدة من التطبيق.",
        )
    }

    /** The sheet open over [screen] - Home unless a test says otherwise - as
     *  the app draws it: [message] is what the app knows when the notice's tap
     *  brings it up. */
    private fun sheet(
        message: MessageUi,
        look: LookChoice = LookChoice(),
        screen: Screen = Screen.HOME,
    ) {
        val state: UiState = Fixtures.ready().copy(
            screen = screen,
            message = message,
        )
        show(1f, look) { AppScaffold(state, viewModel(state)) }
        compose.waitForIdle()
    }

    @Test fun aMessageOverHome() {
        sheet(ENGLISH)
        snapWithDialog("message")
    }

    /** Not Settings' sheet and not Home's: the tap brings it up over whatever
     *  page is open, and the page stays where it was. */
    @Test fun aMessageOverAnotherPage() {
        sheet(ENGLISH, screen = Screen.ANSWERING_MACHINE)
        snapWithDialog("message-over-another-page")
    }

    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun aMessageInArabic() {
        sheet(ARABIC)
        snapWithDialog("message-arabic")
    }

    @Test fun aMessageInTheDark() {
        sheet(ENGLISH, LookChoice(Look.DECK, LightDark.DARK))
        snapWithDialog("message-dark")
    }

    /** The picture that came with it, drawn at the size it was meant to be
     *  seen: the file the last look kept, decoded here as the sheet does. */
    @Test fun aMessageWithItsPicture() {
        sheet(ENGLISH.copy(imagePath = picture()), screen = Screen.ANSWERING_MACHINE)
        snapWithDialog("message-picture")
    }

    /** A picture of the developer's own in the sheet's shape: written here
     *  rather than taken from the network, which Robolectric has none of. */
    private fun picture(): String {
        val file = File(RuntimeEnvironment.getApplication().cacheDir, "message-picture.png")
        val bitmap = Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF1F6FEB.toInt())
        val paint = Paint().apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 96f
            isAntiAlias = true
        }
        canvas.drawText("Joseph", 80f, 340f, paint)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }
}
