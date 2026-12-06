package org.bramble.launcher

import android.app.ActivityManager
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.bramble.launcher.books.BookRepository
import org.junit.Assert.*
import org.junit.Test

class ReaderTest {
    @Test fun nativeStoryControlsAndPositionSurviveHomeReturn() {
        val instrument=InstrumentationRegistry.getInstrumentation(); val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument); TestEnvironment.requireVm(device)
        val repository=BookRepository(context); val prefs=context.getSharedPreferences("reading",Context.MODE_PRIVATE)
        val keys=listOf("enabled","font","night","bramble-lantern.chapter","bramble-lantern.scroll"); val before=prefs.all.filterKeys { it in keys }
        try {
            repository.enabled=true; repository.fontSize=22; repository.night=false
            val book=repository.book("bramble-lantern")!!; repository.remember(book,0,0)
            device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard"); device.pressHome()
            assertTrue(device.wait(Until.hasObject(By.text("Read a story")),15_000)); device.findObject(By.text("Read a story")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Your bookshelf")),10_000))
            device.findObject(By.desc("Read The Fox and the Little Lantern")).click()
            assertTrue(device.wait(Until.hasObject(By.text("A light in the leaves")),10_000))
            device.findObject(By.desc("Larger text")).click(); assertEquals(24,repository.fontSize)
            device.findObject(By.desc("Night")).click(); assertTrue(repository.night)
            device.findObject(By.desc("Next")).click(); assertTrue(device.wait(Until.hasObject(By.text("A friend on the path")),10_000))
            device.pressHome(); assertTrue(device.wait(Until.hasObject(By.text("Bramble")),10_000))
            assertEquals(1,repository.position(book).first)
            device.findObject(By.text("Read a story")).click(); device.findObject(By.desc("Read The Fox and the Little Lantern")).click()
            assertTrue(device.wait(Until.hasObject(By.text("A friend on the path")),10_000))
            assertEquals(ActivityManager.LOCK_TASK_MODE_LOCKED,context.getSystemService(ActivityManager::class.java).lockTaskModeState)
        } finally {
            device.pressHome()
            prefs.edit().apply {
                keys.forEach { remove(it) }; before.forEach { (key,value) -> when(value) { is Boolean->putBoolean(key,value); is Int->putInt(key,value) } }
            }.commit()
        }
    }
}
