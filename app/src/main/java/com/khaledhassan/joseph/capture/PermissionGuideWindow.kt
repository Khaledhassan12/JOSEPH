package com.khaledhassan.joseph.capture

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.PermissionGuideCard
import com.khaledhassan.joseph.ui.theme.JemRecTheme
import com.khaledhassan.joseph.ui.theme.Looks

/**
 * The permission guide's card as a window at the foot of the screen, over
 * whatever is in front - Android's accessibility list, which is the point, or
 * Joseph itself when he comes back to it (PermissionGuide).
 *
 * As small as what it draws: FLAG_NOT_FOCUSABLE, so Back and the keys stay
 * with the screen under it and every touch outside the card reaches that
 * screen - the list's own rows are above the card and stay tappable. A touch
 * that passes through another app's window over the card is not taken
 * (filterTouchesWhenObscured), as with the in-call button: no tap meant for
 * something else turns this on.
 *
 * Drawn in Compose, which wants a lifecycle and a saved state from the tree it
 * hangs in; a window of an app's has neither, so it brings its own.
 */
internal class PermissionGuideWindow(
    private val context: Context,
    /** The card's switch, tapped: Android's own list, as the row does. */
    private val onSwitch: () -> Unit,
    /** The card's close: the ask ends and the service is left as it was. */
    private val onClose: () -> Unit,
) {

    private val manager = context.getSystemService(WindowManager::class.java)
    private val owner = Owner()
    private val serviceOn = mutableStateOf(false)
    private val done = mutableStateOf(false)
    private val view = FrameLayout(context)

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = TITLE
        gravity = Gravity.BOTTOM
    }

    fun add() {
        view.filterTouchesWhenObscured = true
        view.accessibilityPaneTitle = Strings.get(R.string.settings_stay_running)
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.addView(
            ComposeView(context).apply {
                setContent {
                    val look by Looks.changes(context).collectAsState()
                    JemRecTheme(look) {
                        PermissionGuideCard(
                            on = serviceOn.value,
                            done = done.value,
                            onSwitch = onSwitch,
                            onClose = onClose,
                        )
                    }
                }
            },
        )
        owner.resume()
        manager.addView(view, params)
    }

    /** Android's answer about the service, and whether it has just come on.
     *  Called on the main thread, from the guide's watch. */
    fun render(on: Boolean, done: Boolean) {
        serviceOn.value = on
        this.done.value = done
    }

    fun remove() {
        runCatching { manager.removeViewImmediate(view) }
        owner.destroy()
    }

    /** The lifecycle and saved state Compose asks of the tree it is in. */
    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        fun resume() {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    internal companion object {
        /** The window's name, as `dumpsys window` lists it. */
        const val TITLE = "JemRecGuide"
    }
}
