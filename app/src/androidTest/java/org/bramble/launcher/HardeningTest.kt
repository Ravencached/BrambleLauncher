package org.bramble.launcher

import android.app.Activity
import android.app.ActivityManager
import android.os.SystemClock
import android.os.UserManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.data.Approval
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.policy.PolicyController
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

class HardeningTest {
    @Test fun externalIntentsSystemSurfacesAndMaintenance() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument)
        TestEnvironment.requireVm(device)
        val policy=PolicyController(context); assertTrue(policy.isOwner)
        val store=ConfigStore(context); val original=store.approvals()
        val fixture=AppCatalog(context).entries().first { it.packageName=="org.bramble.fixture" }
        val results=JSONArray()
        fun check(name:String,pass:Boolean,detail:String="") { results.put(JSONObject().put("check",name).put("pass",pass).put("detail",detail)) }
        fun state()=device.executeShellCommand("dumpsys activity activities").lineSequence().filter { it.contains("ResumedActivity") || it.contains("Resumed:") }.joinToString(" ")
        fun home() { device.pressHome(); device.wait(Until.hasObject(By.text("Bramble")),5_000) }
        try {
            store.save(original.filterNot { it.packageName==fixture.packageName }+Approval(fixture.packageName,fixture.signer))
            policy.applyChildPolicy(); device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            for (action in listOf("External browser","System settings","Share text","File picker","Finish")) {
                home()
                assertTrue(device.wait(Until.hasObject(By.desc(fixture.label)),5_000))
                device.findObject(By.desc(fixture.label)).click()
                val button=By.text(Pattern.compile(action,Pattern.CASE_INSENSITIVE))
                assertTrue(device.wait(Until.hasObject(button),5_000)); device.findObject(button).click()
                SystemClock.sleep(800)
                val resumed=state()
                check("fixture/$action/contained",resumed.contains("org.bramble.fixture") || resumed.contains("org.bramble.launcher") || resumed.contains("android/com.android.internal.app.BlockedAppActivity"),resumed)
                check("fixture/$action/lock-task",context.getSystemService(ActivityManager::class.java).lockTaskModeState==ActivityManager.LOCK_TASK_MODE_LOCKED)
                device.takeScreenshot(File(context.filesDir,"escape-${action.replace(' ','-')}.png"))
                device.pressBack(); home()
            }
            device.swipe(device.displayWidth/2,1,device.displayWidth/2,device.displayHeight/2,30)
            SystemClock.sleep(600)
            check("notification-shade-blocked",!device.hasObject(By.res("com.android.systemui","qs_panel")) && !device.hasObject(By.res("com.android.systemui","notification_stack_scroller")))
            device.takeScreenshot(File(context.filesDir,"notification-attempt.png")); home()
            device.pressRecentApps(); SystemClock.sleep(600)
            check("recents-blocked",device.hasObject(By.text("Bramble")) && !SystemSurfaces.overview(device) && !SystemSurfaces.appDiscovery(device))
            home(); device.sleep(); SystemClock.sleep(600); device.wakeUp(); SystemClock.sleep(1_000)
            check("sleep-wake-home",device.hasObject(By.text("Bramble")))
            check("sleep-wake-lock-task",context.getSystemService(ActivityManager::class.java).lockTaskModeState==ActivityManager.LOCK_TASK_MODE_LOCKED)
            instrument.runOnMainSync { policy.enterMaintenance(Activity()) }
            val users=context.getSystemService(UserManager::class.java)
            check("maintenance-install-still-restricted",users.hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS))
            check("maintenance-uninstall-still-restricted",users.hasUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS))
        } finally {
            store.save(original); policy.applyChildPolicy()
            File(context.filesDir,"hardening-results.json").writeText(JSONObject().put("checks",results).toString(2))
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
        }
        val failures=(0 until results.length()).map { results.getJSONObject(it) }.filterNot { it.getBoolean("pass") }
        assertTrue(failures.joinToString("\n") { it.toString() },failures.isEmpty())
    }
}
