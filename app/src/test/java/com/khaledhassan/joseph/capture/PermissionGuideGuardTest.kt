package com.khaledhassan.joseph.capture

import com.khaledhassan.joseph.contract.Repo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The permission guide's promises, held against the files that ship: it reads
 * no screen, it never turns the service on, and its window is an ordinary
 * overlay that cannot take the keys or a touch meant for the screen under it.
 *
 * A guard rather than a unit test: these are the things a later change could
 * add in one line without noticing (an accessibility client is one import
 * away), and nothing else in the suite would fail.
 */
class PermissionGuideGuardTest {

    private val guide = "app/src/main/java/com/khaledhassan/joseph/capture/PermissionGuide.kt"
    private val window = "app/src/main/java/com/khaledhassan/joseph/capture/PermissionGuideWindow.kt"
    private val card = "app/src/main/java/com/khaledhassan/joseph/ui/PermissionGuideCard.kt"
    private val flow = "app/src/main/java/com/khaledhassan/joseph/capture/GuideFlow.kt"

    private fun all(): String = listOf(guide, window, card, flow).joinToString("\n") { Repo.text(it) }

    @Test fun itReadsNoScreen() {
        val code = all()
        for (reading in listOf(
            "AccessibilityNodeInfo",
            "getRootInActiveWindow",
            "getWindows(",
            "AccessibilityEvent(",
            "canRetrieveWindowContent",
        )) {
            assertFalse("$reading is not in the guide", code.contains(reading))
        }
    }

    @Test fun itNeverTurnsTheServiceOn() {
        val code = all()
        assertFalse("Android's list of enabled services is never written", code.contains("ENABLED_ACCESSIBILITY_SERVICES"))
        assertFalse("nothing is put to Settings.Secure", code.contains("Settings.Secure.put"))
    }

    @Test fun theCardIsAnOrdinaryOverlayThatCannotTakeTheKeys() {
        val source = Repo.text(window)
        assertTrue("an overlay window", source.contains("TYPE_APPLICATION_OVERLAY"))
        assertTrue("not focusable, so Back and the keys stay with the screen under it", source.contains("FLAG_NOT_FOCUSABLE"))
        assertTrue("a touch through another app's window is not taken", source.contains("filterTouchesWhenObscured = true"))
    }

    @Test fun theGuideAsksNoPermissionOfItsOwn() {
        // The manifest is the app's own, and this feature adds nothing to it:
        // the overlay permission was already there for the in-call button.
        val manifest = Repo.text("app/src/main/AndroidManifest.xml")
        val declared = Regex("""android:name="android\.permission\.([A-Z_]+)"""")
            .findAll(manifest).map { it.groupValues[1] }.toSet()
        assertTrue("SYSTEM_ALERT_WINDOW, which the card draws with", "SYSTEM_ALERT_WINDOW" in declared)
        assertFalse("no usage-access step", "PACKAGE_USAGE_STATS" in declared)
    }
}
