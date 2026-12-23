package com.khaledhassan.joseph.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.GUIDE_CARD_TAG
import com.khaledhassan.joseph.ui.PermissionGuideCard
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The card is one compact row (2026-12-23): it came to a fifth of the screen
 * for one sentence, over the very list it asks about. Icon, title, one line,
 * the switch and the close on one line - and it must not grow with a longer
 * word, in either language, which is why the height is held here.
 *
 * The switch keeps its full 48 dp touch target: the card is shorter, not
 * smaller.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class PermissionGuideCardTest : ScreenTest() {

    /** The card in a Box that passes no minimum height down: the harness's own
     *  Surface does (Material3's Surface propagates min constraints), and the
     *  card would be stretched to the screen and measure nothing. */
    private fun card(fontScale: Float = 1f) = show(fontScale) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            PermissionGuideCard(on = false, done = false, onSwitch = {}, onClose = {})
        }
    }

    /** The card's own height, in dp, the padding outside it not counted. */
    private fun height(): Float =
        compose.onNodeWithTag(GUIDE_CARD_TAG).fetchSemanticsNode().size.height / compose.density.density

    @Test fun oneCompactRow() {
        card()
        val dp = height()
        assertTrue("the card is $dp dp tall; it was over 190 and must stay under 120, its own margin counted", dp <= 120f)
    }

    @Test fun itDoesNotGrowWithLargeText() {
        card(fontScale = 1.3f)
        val dp = height()
        assertTrue("at 1.3x text the card is $dp dp tall; it must stay under 152", dp <= 152f)
    }

    @Test @Config(sdk = [36], qualifiers = "ar-rEG-" + ScreenTest.PHONE)
    fun theArabicCardIsTheSameRow() {
        card()
        assertTrue("the card is drawn in Arabic", Strings.isArabic())
        val dp = height()
        assertTrue("the Arabic card is $dp dp tall; it must stay under 132", dp <= 132f)
    }
}
