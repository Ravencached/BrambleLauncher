package org.bramble.launcher

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.junit.Assert.*
import org.junit.Assume.*
import org.junit.Test

/** Disposable standard-mode emulator only. Never changes a physical parent's PIN or Home choice. */
class AdultExitTest {
    @Test fun exitNeedsPinAndReturnClosesParentSession() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        assumeFalse(PolicyController(context).isOwner)
        val credentials=Credentials(context); assumeFalse(credentials.configured)
        fun openBramble() { context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        fun unlock() {
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),10_000)); device.findObject(By.text("Parent")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),10_000))
            device.findObject(By.clazz("android.widget.EditText")).text="846291"
            device.findObject(By.text("UNLOCK")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Adult exit")),10_000))
        }
        try {
            credentials.setPin("846291"); device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard"); openBramble()
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),10_000)); assertFalse(device.hasObject(By.text("Adult exit")))
            unlock(); device.findObject(By.text("Adult exit")).click()
            val settings=By.text(java.util.regex.Pattern.compile("Android settings",java.util.regex.Pattern.CASE_INSENSITIVE))
            assertTrue(device.wait(Until.hasObject(settings),5_000)); device.findObject(settings).click()
            assertTrue(device.wait(Until.hasObject(By.pkg("com.android.settings").depth(0)),10_000))
            openBramble(); assertTrue(device.wait(Until.hasObject(By.text("Parent")),10_000))
            assertFalse(device.hasObject(By.text("Adult exit"))); assertFalse(device.hasObject(By.text("Parent garden")))
            unlock(); device.findObject(By.text("Adult exit")).click()
            val home=By.text(java.util.regex.Pattern.compile("Choose Home app",java.util.regex.Pattern.CASE_INSENSITIVE))
            assertTrue(device.wait(Until.hasObject(home),5_000)); device.findObject(home).click()
            assertTrue(device.wait(Until.hasObject(By.pkg("com.android.permissioncontroller").depth(0)),10_000))
        } finally { context.getSharedPreferences("credentials",0).edit().clear().commit(); openBramble() }
    }
    @Test fun singlePackageLookupPreservesCatalogEligibility() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val device=UiDevice.getInstance(instrument)
        TestEnvironment.requireVm(device)
        val catalog=AppCatalog(instrument.targetContext)
        catalog.entries().forEach { entry -> assertEquals(entry.signer,catalog.find(entry.packageName)?.signer) }
        listOf("com.android.settings","com.android.vending","com.aurora.store","org.bramble.launcher","invalid.missing.application").forEach {
            assertNull("Excluded or missing packages cannot launch: $it",catalog.find(it))
        }
    }
}
