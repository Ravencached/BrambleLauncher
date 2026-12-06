package org.bramble.launcher

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice

/** Launcher3 also owns permitted navigation buttons; its package alone is not app discovery. */
object SystemSurfaces {
    fun appDiscovery(device: UiDevice): Boolean {
        val button=device.findObject(By.res("com.android.launcher3","all_apps_button"))
        return (button!=null && button.isEnabled && button.isClickable) ||
            device.hasObject(By.res("com.android.launcher3","apps_view")) ||
            device.hasObject(By.res("com.android.launcher3","apps_list_view"))
    }
    fun overview(device: UiDevice)=device.hasObject(By.res("com.android.launcher3","overview_panel"))
}
