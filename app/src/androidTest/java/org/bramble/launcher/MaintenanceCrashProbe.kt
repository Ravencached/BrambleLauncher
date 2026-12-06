package org.bramble.launcher

import android.app.Activity
import android.os.UserManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.bramble.launcher.policy.PolicyController
import org.json.JSONObject
import org.junit.Test
import java.io.File

/** Intentional process-death probe. The host must collect policy state and restart Home afterward. */
class MaintenanceCrashProbe {
    @Test fun probePolicyAfterAbruptMaintenanceTermination() {
        org.junit.Assume.assumeTrue("Opt-in destructive emulator probe",InstrumentationRegistry.getArguments().getString("maintenanceCrashProbe")=="true")
        val instrument=InstrumentationRegistry.getInstrumentation()
        val context=instrument.targetContext
        val device=UiDevice.getInstance(instrument)
        check(device.executeShellCommand("getprop ro.kernel.qemu").trim()=="1")
        val policy=PolicyController(context); check(policy.isOwner)
        instrument.runOnMainSync { policy.enterMaintenance(Activity()) }
        val restricted=context.getSystemService(UserManager::class.java).hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS)
        File(context.filesDir,"maintenance-before-kill.json").writeText(JSONObject().put("installRestrictedBeforeKill",restricted).toString())
        // Expected to terminate this test process; this is not an ordinary successful JUnit run.
        device.executeShellCommand("am force-stop ${context.packageName}")
    }
}
