package org.bramble.launcher

import android.app.Activity
import android.app.AlertDialog
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.*
import org.bramble.launcher.books.BookRepository
import org.bramble.launcher.catalog.IncludedApps
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.junit.Assert.*
import org.junit.Assume.*
import org.junit.Test
import java.io.File

/** Explicit documentation-only capture using disposable credentials; never shipped in the app APK. */
class GuideCaptureTest {
    @Test fun captureFinishedPortraitPages() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("captureGuide")=="true")
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        val credentials=Credentials(context); assumeFalse("Existing parent credential preserved",credentials.configured)
        val store=ConfigStore(context); val original=store.approvals(); val books=BookRepository(context)
        val reading=context.getSharedPreferences("reading",0); val before=reading.all
        val output=File(context.filesDir,"guide").apply { mkdirs() }
        fun capture(name: String,secure: Boolean=false) {
            var activity: Activity?=null; var dialogs=emptyList<AlertDialog>()
            if(secure) instrument.runOnMainSync {
                activity=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                val main=activity as? MainActivity
                if(main!=null) {
                    val field=MainActivity::class.java.getDeclaredField("sensitiveDialogs").apply { isAccessible=true }
                    @Suppress("UNCHECKED_CAST")
                    dialogs=(field.get(main) as List<AlertDialog>).filter { it.isShowing }
                    dialogs.forEach { it.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
                }
            }
            try { android.os.SystemClock.sleep(600); assertTrue(device.takeScreenshot(File(output,"$name.png"))) }
            finally { if(secure) instrument.runOnMainSync { activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE); dialogs.forEach { it.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) } } }
        }
        fun showParentSection(label: String) { assertTrue(UiScrollable(UiSelector().scrollable(true)).scrollIntoView(UiSelector().text(label))) }
        try {
            val curated=IncludedApps.entries(context).filter { it.default || it.packageName=="org.jellyfin.mobile" }.map { it.approval }
            store.save(curated); PolicyController(context).applyChildPolicy(); books.enabled=true; books.fontSize=22; books.night=false
            books.remember(books.book("bramble-lantern")!!,0,0)
            credentials.setPin("846291"); device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard"); device.pressHome()
            assertTrue(device.wait(Until.hasObject(By.text("Bramble")),15_000)); capture("01-child-home")
            device.findObject(By.text("Parent")).click(); assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),10_000))
            capture("02-parent-pin",true) // Empty input only; never capture a filled credential or recovery code.
            device.findObject(By.clazz("android.widget.EditText")).text="846291"; device.findObject(By.text("UNLOCK")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Parent garden")),15_000)); capture("03-parent-included",true)
            showParentSection("Your child's apps"); device.swipe(device.displayWidth/2,device.displayHeight*3/4,device.displayWidth/2,device.displayHeight/4,20); capture("04-parent-apps",true)
            showParentSection("Story corner"); device.swipe(device.displayWidth/2,device.displayHeight*3/4,device.displayWidth/2,device.displayHeight*2/5,20); capture("05-parent-books",true)
            showParentSection("Open-source apps & credits"); device.findObject(By.text("Open-source apps & credits")).click()
            val done=By.text(java.util.regex.Pattern.compile("Done",java.util.regex.Pattern.CASE_INSENSITIVE))
            assertTrue(device.wait(Until.hasObject(done),5_000)); capture("06-open-source-credits",true); device.findObject(done).click()
            assertTrue(device.wait(Until.hasObject(By.text("Return to child mode")),10_000)); device.findObject(By.text("Return to child mode")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Read a story")),10_000)); device.findObject(By.text("Read a story")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Your bookshelf")),10_000)); capture("07-bookshelf")
            device.findObject(By.desc("Read The Fox and the Little Lantern")).click()
            assertTrue(device.wait(Until.hasObject(By.textContains("At the edge")),15_000)); capture("08-reader-day")
            device.findObject(By.desc("Night")).click(); assertTrue(device.wait(Until.hasObject(By.desc("Day")),5_000))
            assertTrue(device.wait(Until.hasObject(By.textContains("At the edge")),10_000)); capture("09-reader-night")
            val close=By.text(java.util.regex.Pattern.compile("Close",java.util.regex.Pattern.CASE_INSENSITIVE))
            device.findObject(By.desc("Chapters")).click(); assertTrue(device.wait(Until.hasObject(close),5_000)); capture("10-chapters"); device.findObject(close).click()
        } finally {
            device.pressHome(); context.getSharedPreferences("credentials",0).edit().clear().commit(); store.save(original); PolicyController(context).applyChildPolicy()
            reading.edit().clear().apply {
                before.forEach { (key,value) -> when(value) { is Boolean->putBoolean(key,value); is Int->putInt(key,value); is Long->putLong(key,value); is String->putString(key,value) } }
            }.commit()
        }
    }
}
