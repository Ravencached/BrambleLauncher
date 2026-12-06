package org.bramble.launcher

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.policy.BrambleAdmin
import org.bramble.launcher.policy.PolicyController
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AvailabilityTest {
    @Test fun hiddenAndSuspendedAppsDisappearWithoutLosingApproval() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        val dpm=context.getSystemService(DevicePolicyManager::class.java); val admin=ComponentName(context,BrambleAdmin::class.java)
        val store=ConfigStore(context); val original=store.approvals()
        val entry=AppCatalog(context).entries().first { it.packageName=="com.wian.kidorb" }
        assertTrue(original.any { it.packageName==entry.packageName })
        val results=JSONArray()
        fun check(name:String,pass:Boolean) { results.put(JSONObject().put("check",name).put("pass",pass)) }
        try {
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.desc(entry.label)),5_000))
            dpm.setApplicationHidden(admin,entry.packageName,true)
            check("hidden-icon-removed",device.wait(Until.gone(By.desc(entry.label)),8_000))
            check("hidden-approval-preserved",store.approvals()==original)
            dpm.setApplicationHidden(admin,entry.packageName,false)
            check("unhidden-icon-restored",device.wait(Until.hasObject(By.desc(entry.label)),8_000))
            assertTrue(dpm.setPackagesSuspended(admin,arrayOf(entry.packageName),true).isEmpty())
            check("suspended-icon-removed",device.wait(Until.gone(By.desc(entry.label)),8_000))
            check("suspended-not-launchable-in-catalog",AppCatalog(context).entries().none { it.packageName==entry.packageName })
            check("suspended-approval-preserved",store.approvals()==original)
            dpm.setPackagesSuspended(admin,arrayOf(entry.packageName),false)
            check("unsuspended-icon-restored",device.wait(Until.hasObject(By.desc(entry.label)),8_000))
        } finally {
            dpm.setApplicationHidden(admin,entry.packageName,false); dpm.setPackagesSuspended(admin,arrayOf(entry.packageName),false)
            PolicyController(context).applyChildPolicy()
            File(context.filesDir,"availability-results.json").writeText(JSONObject().put("checks",results).toString(2))
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
        }
        val failures=(0 until results.length()).map { results.getJSONObject(it) }.filterNot { it.getBoolean("pass") }
        assertTrue(failures.joinToString("\n") { it.toString() },failures.isEmpty())
    }
}
