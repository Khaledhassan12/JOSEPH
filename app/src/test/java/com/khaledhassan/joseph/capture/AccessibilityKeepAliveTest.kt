package com.khaledhassan.joseph.capture

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.provider.Settings
import com.khaledhassan.joseph.contract.Repo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Joseph's keep-alive accessibility service: what it asks Android for (nothing
 * it can read), that its state comes from Android, and that only the user can
 * turn it on.
 *
 * The declaration is the privacy promise here, so it is read from the file
 * that ships rather than trusted to a comment: no accessibility event types at
 * all, no window content, Joseph's own package only, and not declared as an
 * accessibility tool.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@ConscryptMode(ConscryptMode.Mode.OFF)
class AccessibilityKeepAliveTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
        const val PACKAGE = "com.khaledhassan.joseph"
    }

    private fun declaration(): Element {
        val document = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(Repo.file("app/src/main/res/xml/accessibility_keep_alive.xml"))
        return document.documentElement
    }

    private fun Element.android(name: String): String? =
        if (hasAttributeNS(ANDROID, name)) getAttributeNS(ANDROID, name) else null

    /** The whole of what it asks for, and nothing else: no events to read, no
     *  window content to read, and Joseph's own windows if an event ever came. */
    @Test fun theServiceAsksAndroidForNothing() {
        val declared = declaration()
        assertNull("no accessibility event types are asked for", declared.android("accessibilityEventTypes"))
        assertNull("no accessibility flags are asked for", declared.android("accessibilityFlags"))
        assertEquals("false", declared.android("canRetrieveWindowContent"))
        assertEquals("Joseph's own windows only", PACKAGE, declared.android("packageNames"))
        assertEquals("not declared as an accessibility tool", "false", declared.android("isAccessibilityTool"))
        assertNotNull("a description the system can show", declared.android("description"))
    }

    /** The manifest hands it only to the system: exported for the bind, and
     *  guarded by the signature-level permission, so no other app can reach it. */
    @Test fun onlyAndroidMayBindIt() {
        val info = context.packageManager.getServiceInfo(
            ComponentName(context, AccessibilityKeepAlive::class.java),
            PackageManager.GET_META_DATA,
        )
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", info.permission)
        assertTrue("the system binds it, so it is exported", info.exported)
    }

    /** The switch says what Android says: a service listed for Joseph is on,
     *  one listed for anyone else is not, and neither is Joseph's own under
     *  another package. */
    @Test fun onMeansAndroidListsJosephsOwn() {
        fun listed(packageName: String, name: String): AccessibilityServiceInfo {
            val info = AccessibilityServiceInfo()
            val resolve = ResolveInfo().apply {
                serviceInfo = ServiceInfo().apply {
                    this.packageName = packageName
                    this.name = name
                }
            }
            // compileSdk 37 gives resolveInfo a getter and no setter, and only
            // the system builds these: the field is there, and this is the
            // list Android would hand the app.
            AccessibilityServiceInfo::class.java.getDeclaredField("resolveInfo")
                .apply { isAccessible = true }
                .set(info, resolve)
            return info
        }

        val ours = AccessibilityKeepAlive::class.java.name
        assertFalse("nothing enabled", AccessibilityKeepAlive.ours(emptyList(), PACKAGE))
        assertTrue(
            "Joseph's own",
            AccessibilityKeepAlive.ours(listOf(listed(PACKAGE, ours)), PACKAGE),
        )
        assertFalse(
            "another app's",
            AccessibilityKeepAlive.ours(listOf(listed("com.example.other", ours)), PACKAGE),
        )
        assertFalse(
            "Joseph's package, another service",
            AccessibilityKeepAlive.ours(listOf(listed(PACKAGE, "$ours.Other")), PACKAGE),
        )
    }

    /** Off until the user turns it on, and it is Android that is asked. */
    @Test fun offUntilTheUserTurnsItOn() {
        assertFalse("never on by itself", AccessibilityKeepAlive.isOn(context))
    }

    /** The tap opens Android's own screen, and Joseph writes nothing: it holds
     *  WRITE_SECURE_SETTINGS and must never use it for this. */
    @Test fun theTapOnlyOpensAndroidsScreen() {
        assertTrue("Android's accessibility screen opened", AccessibilityKeepAlive.open(context))
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, started.action)
        assertNull(
            "Joseph never enables it for the user",
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
        )
        assertFalse("and it is still off", AccessibilityKeepAlive.isOn(context))
    }
}
