package org.bramble.launcher

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.data.Approval
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.policy.BrambleAdmin
import org.bramble.launcher.policy.PolicyController
import org.junit.Assert.*
import org.junit.Test

class TaskbarTest {
    @Test fun hidingAospStockLauncherPreservesHomeAndRemovesTaskbar() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val context = instrument.targetContext
        val device = UiDevice.getInstance(instrument)
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context,BrambleAdmin::class.java)
        val store = ConfigStore(context); val old = store.approvals()
        try {
            assertTrue("Supported DPM hiding must succeed",dpm.setApplicationHidden(admin,"com.android.launcher3",true))
            val fixture = AppCatalog(context).entries().first { it.packageName == "org.bramble.fixture" }
            store.save(listOf(Approval(fixture.packageName,fixture.signer))); PolicyController(context).applyChildPolicy()
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.desc(fixture.label)),10_000))
            device.findObject(By.desc(fixture.label)).click()
            assertTrue(device.wait(Until.hasObject(By.text(java.util.regex.Pattern.compile("System settings",2))),10_000))
            SystemClock.sleep(2_000)
            assertFalse(device.hasObject(By.pkg("com.android.launcher3")))
            device.pressHome()
            assertTrue(device.wait(Until.hasObject(By.text("Bramble")),5_000))
        } finally {
            dpm.setApplicationHidden(admin,"com.android.launcher3",false)
            store.save(old); PolicyController(context).applyChildPolicy()
        }
    }
}
