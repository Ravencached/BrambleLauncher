package org.bramble.launcher

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.BrambleAdmin
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Test
import java.io.File

class ParentSecurityTest {
    @Test fun guessingDelaySurvivesClockChanges() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        val credentials=Credentials(context); assumeFalse("Existing parent's credential preserved",credentials.configured)
        val dpm=context.getSystemService(DevicePolicyManager::class.java); val admin=ComponentName(context,BrambleAdmin::class.java)
        val originalTime=System.currentTimeMillis(); val elapsed=SystemClock.elapsedRealtime()
        val autoTime=Settings.Global.getInt(context.contentResolver,Settings.Global.AUTO_TIME,1)==1
        val results=JSONArray()
        fun check(name:String,pass:Boolean) { results.put(JSONObject().put("check",name).put("pass",pass)) }
        try {
            val recovery=credentials.setPin("846291")
            val values=context.getSharedPreferences("credentials",0).all.values
            check("no-plaintext-pin-or-recovery",values.none { it=="846291" || it==recovery || it==recovery.replace("-","") })
            repeat(5) { check("wrong-pin-${it+1}-rejected",!credentials.verify("000000")) }
            val before=credentials.waitMillis(); check("guessing-delay-active",before>0)
            check("new-instance-preserves-delay",Credentials(context).waitMillis()>0)
            dpm.setAutoTimeEnabled(admin,false)
            check("clock-forward-applied",dpm.setTime(admin,originalTime+86_400_000))
            check("forward-clock-does-not-clear-delay",credentials.waitMillis()>0 && credentials.waitMillis()<=before)
            check("clock-backward-applied",dpm.setTime(admin,originalTime-86_400_000))
            check("backward-clock-does-not-clear-delay",credentials.waitMillis()>0 && credentials.waitMillis()<=before)
            check("correct-pin-throttled-too",!credentials.verify("846291"))
        } finally {
            dpm.setTime(admin,originalTime+(SystemClock.elapsedRealtime()-elapsed)); dpm.setAutoTimeEnabled(admin,autoTime)
            context.getSharedPreferences("credentials",0).edit().clear().commit()
            File(context.filesDir,"parent-clock-results.json").writeText(JSONObject().put("checks",results).toString(2))
        }
        val failures=(0 until results.length()).map { results.getJSONObject(it) }.filterNot { it.getBoolean("pass") }
        assertTrue(failures.joinToString("\n") { it.toString() },failures.isEmpty())
    }
    @Test fun parentSessionExpiresAndRequiresAuthenticationAgain() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        val credentials=Credentials(context); assumeFalse("Existing parent's credential preserved",credentials.configured)
        val results=JSONArray()
        fun check(name:String,pass:Boolean) { results.put(JSONObject().put("check",name).put("pass",pass)) }
        val started=SystemClock.elapsedRealtime()
        try {
            credentials.setPin("846291")
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),5_000)); device.findObject(By.text("Parent")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),5_000))
            device.findObject(By.clazz("android.widget.EditText")).text="846291"; device.findObject(By.text("UNLOCK")).click()
            check("parent-authentication",device.wait(Until.hasObject(By.text("Parent garden")),10_000))
            check("parent-session-expires",device.wait(Until.gone(By.text("Parent garden")),125_000))
            check("expiry-returns-child-home",device.hasObject(By.text("Bramble")))
            device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard")
            device.findObject(By.text("Parent")).click()
            check("expiry-requires-pin-again",device.wait(Until.hasObject(By.text("Parent PIN")),15_000))
            check("expiry-install-restriction",context.getSystemService(UserManager::class.java).hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS))
            device.pressBack()
        } finally {
            context.getSharedPreferences("credentials",0).edit().clear().commit()
            File(context.filesDir,"parent-session-results.json").writeText(JSONObject().put("checks",results).put("elapsedMillis",SystemClock.elapsedRealtime()-started).toString(2))
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
        }
        val failures=(0 until results.length()).map { results.getJSONObject(it) }.filterNot { it.getBoolean("pass") }
        assertTrue(failures.joinToString("\n") { it.toString() },failures.isEmpty())
    }
}
