package org.bramble.launcher.ui

import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController

/** App-local presentation only. Android retains edge-swipe navigation and controls other apps. */
object ImmersiveMode {
    fun apply(window: Window) {
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    }
}
