package org.bramble.launcher

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.bramble.launcher.catalog.*
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Test
import java.security.MessageDigest

class IncludedAppsTest {
    private val instrument=InstrumentationRegistry.getInstrumentation()
    private val context=instrument.targetContext
    private val device=UiDevice.getInstance(instrument)
    @Test fun defaultsRespectNewExistingAndRemovedChoices() {
        TestEnvironment.requireVm(device)
        val name="included-app-contract-test"; context.deleteSharedPreferences(name)
        val defaults=IncludedApps.entries(context).filter { it.default }.map { it.approval }
        try {
            assertEquals(setOf("com.wian.kidorb","net.gcompris.full"),defaults.map { it.packageName }.toSet())
            val store=ConfigStore(context,name); store.initializeDefaults(defaults); assertEquals(defaults,store.approvals())
            store.save(emptyList()); ConfigStore(context,name).initializeDefaults(defaults)
            assertTrue("A removed default must stay removed",store.approvals().isEmpty())
            context.deleteSharedPreferences(name)
            val existing=ConfigStore(context,name); existing.save(listOf(defaults.first())); existing.initializeDefaults(defaults)
            assertEquals("An existing parent's choices must not be expanded",listOf(defaults.first()),existing.approvals())
            context.deleteSharedPreferences(name)
            val emptyExisting=ConfigStore(context,name); emptyExisting.initializeDefaults(defaults,true); emptyExisting.initializeDefaults(defaults)
            assertTrue("An existing parent with no app choices must remain unchanged",emptyExisting.approvals().isEmpty())
        } finally { context.deleteSharedPreferences(name) }
    }
    @Test fun bundledFilesAndReadOnlyProviderArePinned() {
        TestEnvironment.requireVm(device)
        IncludedApps.entries(context).forEach { item ->
            val digest=MessageDigest.getInstance("SHA-256")
            context.assets.open(item.asset).use { input -> val buffer=ByteArray(65536); while(true) { val count=input.read(buffer); if(count<0) break; digest.update(buffer,0,count) } }
            assertEquals(item.sha256,digest.digest().joinToString("") { "%02x".format(it) })
            if(item.supported) {
                val uri=IncludedInstaller.stage(context,item)
                context.contentResolver.openFileDescriptor(uri,"r").use { assertNotNull(it) }
                assertThrows(java.io.FileNotFoundException::class.java) { context.contentResolver.openFileDescriptor(uri,"rw") }
            }
        }
        val info=context.packageManager.resolveContentProvider("${context.packageName}.included",0)!!
        assertFalse(info.exported); assertTrue(info.grantUriPermissions)
        assertThrows(java.io.FileNotFoundException::class.java) {
            context.contentResolver.openFileDescriptor(Uri.parse("content://${context.packageName}.included/apks/../../configuration"),"r")
        }
    }
    @Test fun parentCanApproveAndLaunchJellyfinInManagedMode() {
        TestEnvironment.requireVm(device)
        val credentials=Credentials(context); assumeFalse("Existing parent credential preserved",credentials.configured)
        val entry=AppCatalog(context).entries().firstOrNull { it.packageName=="org.jellyfin.mobile" }
        assertNotNull("Jellyfin must be eligible without allowing general browsers",entry)
        val store=ConfigStore(context); val original=store.approvals(); val policy=PolicyController(context)
        try {
            credentials.setPin("846291")
            device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard")
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),15_000)); device.findObject(By.text("Parent")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),15_000))
            device.findObject(By.clazz("android.widget.EditText")).text="846291"; device.findObject(By.text("UNLOCK")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent garden")),15_000))
            assertTrue(UiScrollable(UiSelector().scrollable(true)).scrollIntoView(UiSelector().description(entry!!.packageName)))
            val check=device.findObject(By.clazz("android.widget.CheckBox").desc(entry!!.packageName))
            if(!check.isChecked) check.click()
            device.findObject(By.text("Return to child mode")).click()
            assertTrue(device.wait(Until.hasObject(By.desc(entry.label)),15_000)); device.findObject(By.desc(entry.label)).click()
            var launched=false
            repeat(30) {
                if(device.executeShellCommand("dumpsys activity activities").lineSequence().any { it.contains("ResumedActivity") && it.contains(entry.packageName) }) launched=true
                if(!launched) SystemClock.sleep(500)
            }
            assertTrue("Jellyfin should launch from the child tile",launched)
            assertEquals(ActivityManager.LOCK_TASK_MODE_LOCKED,context.getSystemService(ActivityManager::class.java).lockTaskModeState)
        } finally {
            context.getSharedPreferences("credentials",Context.MODE_PRIVATE).edit().clear().commit()
            val keep=InstrumentationRegistry.getArguments().getString("keepReviewApps")=="true"
            store.save(if(keep) original.filterNot { it.packageName in setOf("org.bramble.fixture","org.jellyfin.mobile") }+entry!!.let { org.bramble.launcher.data.Approval(it.packageName,it.signer) } else original)
            policy.applyChildPolicy(); device.pressHome()
        }
    }
}
