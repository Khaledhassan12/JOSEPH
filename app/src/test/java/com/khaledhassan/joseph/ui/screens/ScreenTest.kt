package com.khaledhassan.joseph.ui.screens

import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.khaledhassan.joseph.applock.LocalAppLocked
import com.khaledhassan.joseph.ui.AnswerUi
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.LocalNow
import com.khaledhassan.joseph.ui.MainViewModel
import com.khaledhassan.joseph.ui.SUMMARY_TAG
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.forgetAppIcons
import com.khaledhassan.joseph.ui.iconsLoadOn
import com.khaledhassan.joseph.ui.theme.JemRecTheme
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.LocalLookChoice
import com.khaledhassan.joseph.ui.theme.LookChoice
import com.khaledhassan.joseph.ui.theme.Looks
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.Locale
import java.util.TimeZone

/**
 * What the screen tests share: the real composables drawn under Robolectric,
 * at a fixed time, in a fixed language and time zone, so the same state draws
 * the same pixels on any machine on any day.
 *
 * Each test class runs with Robolectric's own Conscrypt off (@ConscryptMode):
 * the app ships Android's Conscrypt, whose classes would shadow Robolectric's
 * desktop copy and fail to find their native library - and nothing drawn here
 * needs TLS.
 *
 * The screens are given a UiState of the test's own and a real MainViewModel
 * that only the taps reach - nothing here starts the recorder, reads the call
 * log or touches the disk. AppScaffold is what MainScreen draws, without
 * MainScreen's reaching out to the device.
 */
abstract class ScreenTest {

    // An empty activity to draw into. Declaring one in the app's manifest
    // would put it in the debug APK - the build that runs on phones - so it
    // is registered with Robolectric's package manager instead.
    private val emptyActivity = object : ExternalResource() {
        override fun before() {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }

    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(emptyActivity).around(compose)

    private val locale = Locale.getDefault()
    private val zone = TimeZone.getDefault()

    @Before fun fixLanguageAndZone() {
        Locale.setDefault(Locale.UK)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    /** A phone already on the battery allowlist, as the screens here were
     *  made for: Robolectric's is not, and the Home card that says so
     *  (BatteryExemption.notice) moved every list a card lower. */
    @Before fun onTheBatteryAllowlist() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(android.os.PowerManager::class.java))
            .setIgnoringBatteryOptimizations(app.packageName, true)
    }

    @After fun restoreLanguageAndZone() {
        Locale.setDefault(locale)
        TimeZone.setDefault(zone)
    }

    /** show() reads the icons inline; the next test class, a screen test or
     *  not, gets the app's own way back. */
    @After fun restoreIconLoading() {
        iconsLoadOn = kotlinx.coroutines.Dispatchers.IO
    }

    /** A view model over [state] - and the answering machine's [answer] -
     *  that only the taps reach. Its playback session never connects, unless
     *  [connectSession] says otherwise: a tap that plays changes the screen as
     *  the app does before the session answers, and no further. */
    fun viewModel(
        state: UiState = UiState(),
        answer: AnswerUi? = null,
        connectSession: (Application) -> ListenableFuture<MediaController> = { SettableFuture.create() },
        /** How Check Updates answers: nothing newer unless a test says
         *  otherwise, and never a network - Robolectric has none, and a look
         *  that waited out its timeout would hold the test. */
        checkForUpdates: (Application) -> Result<com.khaledhassan.joseph.update.Release?> = { Result.success(null) },
    ) = MainViewModel(
        RuntimeEnvironment.getApplication(), state, answer,
        connectSession = connectSession, checkForUpdates = checkForUpdates,
    ).also { models += it }

    private val models = mutableListOf<MainViewModel>()

    /**
     * Each view model's work stopped, and waited for, before Robolectric
     * takes the app down. Left running, a refresh on the IO dispatcher
     * outlived its test and called into a context already gone - measured
     * under JaCoCo (-Pcoverage), whose slower run made BehaviourTest fail
     * with "activityThread is null" in CallLogLookup.granted.
     *
     * The waiting keeps the main looper turning: part of that work finishes
     * on the main thread, and blocking it to join (runBlocking) hung the
     * whole run. Capped, so a stuck job cannot hang it either.
     *
     * Then what the test started that outlives the screen - the recorder's
     * sends (Actions.OUTLIVING, AnswerController's), which the screen's end
     * does not cancel - is let end too, and a test that leaves one running
     * fails by its own name. Left over, a send's return to the main thread
     * was dropped when Robolectric made the next test's looper, and the
     * send never ended: every later settle() waited for it in vain, and it
     * kept the recorder's settings lock (DaemonClient.settingSends) - 23 of
     * BusyPolicyTest's tests failed after BehaviourTest's sends (1.14's
     * review of round 2's fixes).
     */
    @After fun stopViewModels() {
        models.forEach { it.viewModelScope.cancel() }
        val main = shadowOf(Looper.getMainLooper())
        val until = System.currentTimeMillis() + 5_000
        while (models.any { !it.viewModelScope.coroutineContext.job.isCompleted } &&
            System.currentTimeMillis() < until
        ) {
            main.idle()
            Thread.sleep(5)
        }
        val outliving = listOf(com.khaledhassan.joseph.ui.OUTLIVING, com.khaledhassan.joseph.ui.AnswerController.outliving)
        fun running() = outliving.flatMap { it.coroutineContext.job.children.filter { child -> !child.isCompleted } }
        val sendsUntil = System.currentTimeMillis() + 15_000
        while (running().isNotEmpty() && System.currentTimeMillis() < sendsUntil) {
            main.idle()
            Thread.sleep(5)
        }
        // One still running after the cap is cancelled before the test fails
        // by name: left, it would call into a context already gone during
        // the next test, M1's failure with the blame moved (1.14's second
        // review of fixes, n7).
        val left = running()
        if (left.isNotEmpty()) {
            left.forEach { it.cancel() }
            val cancelledUntil = System.currentTimeMillis() + 5_000
            while (running().isNotEmpty() && System.currentTimeMillis() < cancelledUntil) {
                main.idle()
                Thread.sleep(5)
            }
        }
        check(left.isEmpty()) { "a send this test started outlived it: $left" }
    }

    /**
     * Whether WhatsApp, Telegram, Viber and Google Meet are "installed", so their icons
     * mark messenger calls as they do on a phone. A test of the rarer case -
     * an app uninstalled since, its name in words instead - turns it off.
     */
    var messengersInstalled = true

    /**
     * A picture cannot hold the phone's wallpaper colours: "follow the phone"
     * takes its palette from a wallpaper no two phones share, so a golden
     * taken in that mode would be a different picture on every machine. A
     * screen drawn for a picture therefore takes that mode as the platform's
     * own light or dark - the screen the app draws on a phone in it, in the
     * colours the app's own choice gives it (the theme's rules, Theme.kt).
     */
    private fun pinned(choice: LookChoice): LookChoice = if (choice.lightDark != LightDark.PHONE) {
        choice
    } else {
        choice.copy(lightDark = if (night()) LightDark.DARK else LightDark.LIGHT)
    }

    private fun night(): Boolean {
        val mode = RuntimeEnvironment.getApplication().resources.configuration.uiMode
        return mode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /** Draws [content] as the app would: its theme - [look], Memo unless
     *  said, or with null the saved choice as it changes, as the activity
     *  draws it - its background, the fixed clock, and the text at
     *  [fontScale] times the phone's size.
     *
     *  [settle] false leaves the first frame to the caller: a test that holds
     *  the clock still to watch an animation go (`mainClock.autoAdvance =
     *  false`) must not wait for it to come to rest here first, or the motion
     *  it came to see has already finished. */
    fun show(
        fontScale: Float = 1f,
        look: LookChoice? = LookChoice(),
        settle: Boolean = true,
        /** Whether the app lock is over the screen. Anything that opens a
         *  window of its own asks it (LocalAppLocked), so a test of the lock
         *  draws the app behind it and finds no sheet. */
        locked: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        forgetAppIcons()
        // Read inline, so waitForIdle below waits for the icons too (iconsLoadOn).
        iconsLoadOn = kotlinx.coroutines.Dispatchers.Unconfined
        if (messengersInstalled) {
            val pm = shadowOf(RuntimeEnvironment.getApplication().packageManager)
            // A plain coloured circle each, standing in for the apps' icons -
            // not their logos, which are theirs.
            for ((pkg, colour) in listOf(
                "com.whatsapp" to 0xFF25D366.toInt(),
                "org.telegram.messenger" to 0xFF2AABEE.toInt(),
                // Telegram from telegram.org (issue #93): the same circle.
                "org.telegram.messenger.web" to 0xFF2AABEE.toInt(),
                "com.viber.voip" to 0xFF7360F2.toInt(),
                "com.google.android.apps.tachyon" to 0xFF00897B.toInt(),
            )) {
                pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ApplicationInfo().apply { packageName = pkg } })
                pm.setApplicationIcon(pkg, ShapeDrawable(OvalShape()).apply { paint.color = colour })
            }
        }
        shownFontScale = fontScale
        compose.setContent {
            val density = LocalDensity.current
            // The choice the screen is drawn in. A picture pins the colours of
            // "follow the phone" (pinned), but the screen still says what the
            // user chose: a golden of the Theme screen shows System picked, in
            // the platform's light or dark.
            val chosen = look ?: Looks.changes(RuntimeEnvironment.getApplication()).collectAsState().value
            CompositionLocalProvider(
                LocalNow provides { Fixtures.NOW },
                LocalDensity provides Density(density.density, fontScale),
                LocalAppLocked provides locked,
            ) {
                JemRecTheme(pinned(chosen)) {
                    CompositionLocalProvider(LocalLookChoice provides chosen) {
                        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                            content()
                        }
                    }
                }
            }
        }
        if (settle) compose.waitForIdle()
    }

    /** What MainScreen draws (AppScaffold) over [vm]'s state as it changes,
     *  as [show] draws anything. */
    fun showApp(vm: MainViewModel, fontScale: Float = 1f, look: LookChoice? = LookChoice()) = show(fontScale, look) {
        val state by vm.state.collectAsState()
        AppScaffold(state, vm)
    }

    private var shownFontScale = 1f

    /** Compares the screen with app/src/test/screenshots/[name].png - and at
     *  the default text size, first holds every row's supporting text to
     *  seven lines (SUMMARY_TAG). Material asks for three, and the upstream
     *  wording met it; Joseph's own wording for the same rows is longer and
     *  reaches seven at 360 dp, so the check catches a row that grows past
     *  today's longest rather than Material's three. */
    fun snap(name: String) {
        if (shownFontScale == 1f) {
            val long = summaryLines().filter { it.second > 7 }
            assertTrue("$name: supporting text past three lines: $long", long.isEmpty())
        }
        compose.onRoot().captureRoboImage(path(name), roborazziOptions = OPTIONS)
    }

    /** Each row's supporting text on screen now, with its line count. */
    fun summaryLines(): List<Pair<String, Int>> =
        compose.onAllNodesWithTag(SUMMARY_TAG, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val laid = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(laid)
            laid.firstOrNull()?.let { it.layoutInput.text.text to it.lineCount }
        }

    /** The same, for a dialog - which is a window of its own, over the screen. */
    @OptIn(ExperimentalRoborazziApi::class)
    fun snapWithDialog(name: String) = captureScreenRoboImage(path(name), roborazziOptions = OPTIONS)

    private fun path(name: String) = "src/test/screenshots/$name.png"

    companion object {
        val OPTIONS = RoborazziOptions()

        /** The phone the screenshots are taken on: 360 dp wide, 1.5x. */
        const val PHONE = "w360dp-h800dp-hdpi"
    }
}
