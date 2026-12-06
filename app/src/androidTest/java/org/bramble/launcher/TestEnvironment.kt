package org.bramble.launcher

import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertTrue

/** Test-only admission guard; host scripts separately restrict the transport to a verified VM. */
object TestEnvironment {
    fun requireVm(device: UiDevice) {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val testOnly = instrument.targetContext.applicationInfo.flags and ApplicationInfo.FLAG_TEST_ONLY != 0
        val aosp = device.executeShellCommand("getprop ro.kernel.qemu").trim() == "1" &&
            Build.HARDWARE in setOf("ranchu", "goldfish")
        val lineage = InstrumentationRegistry.getArguments().getString("allowLineageVm") == "true" &&
            Build.DEVICE == "virtio_x86_64" && Build.SUPPORTED_ABIS.firstOrNull() == "x86_64" &&
            device.executeShellCommand("getprop ro.lineage.version").trim().startsWith("24.0-")
        assertTrue("Only the testOnly app on an explicitly admitted disposable VM is supported", testOnly && (aosp || lineage))
    }
}
