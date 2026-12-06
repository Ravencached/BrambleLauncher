package org.bramble.launcher

import android.app.ActivityManager
import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.data.Approval
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.junit.Assert.*
import org.junit.Test

class NavigationTest {
    @Test fun authenticatedParentAndDeniedSettingsNavigation() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val context = instrument.targetContext
        val policy = PolicyController(context)
        assertTrue(policy.isOwner)
        val credentials = Credentials(context)
        assertFalse("Fresh disposable emulator required", credentials.configured)
        val store = ConfigStore(context); val old = store.approvals()
        val device = UiDevice.getInstance(instrument)
        try {
            credentials.setPin("846291")
            val fixture = AppCatalog(context).entries().first { it.packageName == "org.bramble.fixture" }
            store.save(listOf(Approval(fixture.packageName,fixture.signer))); policy.applyChildPolicy()
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),10_000))
            device.findObject(By.text("Parent")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),5_000))
            device.findObject(By.clazz("android.widget.EditText")).text = "846291"
            device.findObject(By.text("UNLOCK")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent garden")),10_000))
            device.findObject(By.text("Return to child mode")).click()
            assertTrue(device.wait(Until.hasObject(By.desc(fixture.label)),5_000))
            assertEquals(ActivityManager.LOCK_TASK_MODE_LOCKED,context.getSystemService(ActivityManager::class.java).lockTaskModeState)
            device.findObject(By.desc(fixture.label)).click()
            val settingsButton = By.text(java.util.regex.Pattern.compile("System settings",java.util.regex.Pattern.CASE_INSENSITIVE))
            assertTrue(device.wait(Until.hasObject(settingsButton),10_000))
            assertFalse("Stock launcher taskbar must not expose app discovery", SystemSurfaces.appDiscovery(device))
            device.findObject(settingsButton).click()
            SystemClock.sleep(800)
            val activities = device.executeShellCommand("dumpsys activity activities")
            val resumed = activities.lineSequence().filter { it.contains("ResumedActivity") || it.contains("Resumed:") || it.contains("mLockTaskModeState") }.joinToString("\n")
            assertFalse("Settings must not become resumed: $resumed", resumed.contains("com.android.settings"))
            assertTrue("Only fixture or Android's blocked-app notice may be resumed: $resumed", resumed.contains("org.bramble.fixture") || resumed.contains("com.android.internal.app.BlockedAppActivity"))
            if (resumed.contains("BlockedAppActivity")) {
                device.pressBack()
                assertTrue(device.wait(Until.hasObject(settingsButton),5_000))
            }
            device.pressHome()
            assertTrue(device.wait(Until.hasObject(By.text("Bramble")),5_000))
            SystemClock.sleep(1_000)
            assertFalse("Stock app drawer must not be visible on child Home", SystemSurfaces.appDiscovery(device))
            device.takeScreenshot(java.io.File(context.getExternalFilesDir(null),"bramble-home.png"))
        } finally {
            store.save(old); context.getSharedPreferences("credentials",0).edit().clear().commit(); policy.applyChildPolicy()
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
        }
    }
}
