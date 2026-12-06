package org.bramble.launcher

import android.app.ActivityManager
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.catalog.AppEntry
import org.bramble.launcher.data.Approval
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Only the emulator fixture workflow installs these independently distributed apps. */
class RealAppsTest {
    private val instrument = InstrumentationRegistry.getInstrumentation()
    private val context = instrument.targetContext
    private val device = UiDevice.getInstance(instrument)
    private val packages = (InstrumentationRegistry.getArguments().getString("apps")?.split(',')
        ?: listOf("com.wian.kidorb", "org.fossify.paint", "org.secuso.privacyfriendlymemory")).also { values ->
        require(values.all { it.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) })
    }
    private val report = JSONObject()
    private val checks = JSONArray()
    private fun check(name: String, pass: Boolean, detail: String = "") {
        checks.put(JSONObject().put("check",name).put("pass",pass).put("detail",detail))
    }
    private fun home(): Boolean {
        val args=InstrumentationRegistry.getArguments()
        val x=args.getString("touchHomeX")?.toInt() ?: device.displayWidth/2
        val y=args.getString("touchHomeY")?.toInt() ?: device.displayHeight-(24*context.resources.displayMetrics.density).toInt()
        require(x in 0 until device.displayWidth && y in 0 until device.displayHeight)
        fun touchHome() {
            // Tablet navigation may be right-aligned; use the actual system control when exposed.
            val control = device.findObject(By.res(java.util.regex.Pattern.compile("(com.android.systemui|com.android.launcher3):id/(home|home_button)")))
            val bounds = try { control?.visibleBounds } catch (_: StaleObjectException) { null }
            if (bounds != null && !bounds.isEmpty) device.click(bounds.centerX(),bounds.centerY()) else device.click(x,y)
        }
        touchHome()
        if (device.wait(Until.hasObject(By.text("Bramble")),3_000)) return true
        device.swipe(x,device.displayHeight-2,x,device.displayHeight-140,20)
        SystemClock.sleep(800) // Let immersive navigation finish appearing before touching its visible control.
        touchHome()
        if (device.wait(Until.hasObject(By.text("Bramble")),3_000)) return true
        device.pressHome() // Recovery only; a touch failure still remains a failed check.
        device.wait(Until.hasObject(By.text("Bramble")),3_000)
        return false
    }
    private fun launched(pkg: String): Boolean {
        val end=SystemClock.elapsedRealtime()+15_000
        while (SystemClock.elapsedRealtime()<end) {
            val state=device.executeShellCommand("dumpsys activity activities")
            if (state.lineSequence().any { (it.contains("ResumedActivity") || it.contains("Resumed:")) && it.contains(pkg) }) return true
            SystemClock.sleep(300)
        }
        return false
    }
    private fun exercise(entry: AppEntry, phase: String) {
        if (!device.wait(Until.hasObject(By.desc(entry.label)),5_000)) {
            check("$phase/${entry.packageName}/icon",false,"Approved app icon missing")
            return
        }
        device.findObject(By.desc(entry.label)).click()
        val opened=launched(entry.packageName)
        check("$phase/${entry.packageName}/launch",opened)
        SystemClock.sleep(1_500)
        device.takeScreenshot(File(context.filesDir,"$phase-${entry.packageName}.png"))
        check("$phase/${entry.packageName}/touch-home",home())
        check("$phase/${entry.packageName}/lock-task",context.getSystemService(ActivityManager::class.java).lockTaskModeState==ActivityManager.LOCK_TASK_MODE_LOCKED)
    }

    @Test fun installedApprovalPresentationAndOfflineLaunch() {
        TestEnvironment.requireVm(device)
        device.wakeUp(); device.executeShellCommand("wm dismiss-keyguard")
        val policy=PolicyController(context); assertTrue(policy.isOwner)
        val store=ConfigStore(context)
        val credentials=Credentials(context)
        val createdTestPin=!credentials.configured
        val excluded=InstrumentationRegistry.getArguments().getString("excludeApprovals")?.split(',') ?: emptyList()
        val original=store.approvals().filterNot { it.packageName in excluded }
        report.put("excludedFromChild",JSONArray(excluded))
        val apps=AppCatalog(context).entries()
        val selected=packages.map { pkg -> apps.first { it.packageName==pkg } }
        val wifi=device.executeShellCommand("settings get global wifi_on").trim()
        val data=device.executeShellCommand("settings get global mobile_data").trim()
        try {
            store.save(original.filterNot { it.packageName in packages }); policy.applyChildPolicy()
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            assertTrue(device.wait(Until.hasObject(By.text("Parent")),10_000))
            selected.forEach { check("${it.packageName}/not-auto-approved",!device.hasObject(By.desc(it.label))) }
            if (createdTestPin) {
                credentials.setPin("846291")
                device.findObject(By.text("Parent")).click()
                assertTrue(device.wait(Until.hasObject(By.text("Parent PIN")),5_000))
                device.findObject(By.clazz("android.widget.EditText")).text="846291"
                device.findObject(By.text("UNLOCK")).click()
                assertTrue(device.wait(Until.hasObject(By.text("Parent garden")),10_000))
                selected.forEach { entry ->
                    val scroller=UiScrollable(UiSelector().scrollable(true))
                    val found=scroller.scrollIntoView(UiSelector().description(entry.packageName))
                    check("${entry.packageName}/parent-catalog",found)
                    if (found) device.findObject(By.clazz("android.widget.CheckBox").desc(entry.packageName)).click()
                }
                device.findObject(By.text("Return to child mode")).click()
                check("parent-ui-approval",true)
            } else {
                // Preserve an existing parent's credential. The test authority stages only the requested app approvals.
                store.save(original.filterNot { it.packageName in packages }+selected.map { Approval(it.packageName,it.signer) })
                policy.applyChildPolicy()
                device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
                report.put("parentUiApproval","not rerun: existing parent credential preserved")
            }
            selected.forEach { entry -> check("${entry.packageName}/approved-icon",device.wait(Until.hasObject(By.desc(entry.label)),5_000)) }
            device.takeScreenshot(File(context.filesDir,"real-app-grid.png"))
            val restrictedVm=InstrumentationRegistry.getArguments().getString("networkMode")=="isolated-vm"
            if (restrictedVm) {
                require(android.os.Build.DEVICE=="virtio_x86_64")
                report.put("networkScope","Host QEMU restrict=on; Ethernet retained for loopback ADB. Online connectivity is not tested.")
            }
            selected.forEach { exercise(it,if (restrictedVm) "restricted" else "online") }
            device.executeShellCommand("svc wifi disable"); device.executeShellCommand("svc data disable")
            SystemClock.sleep(2_000)
            val network=device.executeShellCommand("dumpsys connectivity").lineSequence().firstOrNull { it.contains("Active default network") } ?: "Default network status unavailable"
            report.put("offlineNetworkEvidence",network.trim())
            if (restrictedVm) {
                instrument.uiAutomation.adoptShellPermissionIdentity(android.Manifest.permission.ACCESS_NETWORK_STATE)
                val validated=try {
                    val cm=context.getSystemService(android.net.ConnectivityManager::class.java)
                    cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
                } finally { instrument.uiAutomation.dropShellPermissionIdentity() }
                check("restricted-network-not-validated",!validated,"Network isolation additionally depends on recorded host QEMU configuration")
            } else check("offline-network-disconnected",network.contains("none",true) || network.contains("null",true))
            selected.forEach { entry ->
                device.executeShellCommand("am force-stop ${entry.packageName}")
                exercise(entry,if (restrictedVm) "restricted-cold" else "offline-cold")
            }
        } finally {
            if (wifi=="1" || wifi=="2") device.executeShellCommand("svc wifi enable") else device.executeShellCommand("svc wifi disable")
            if (data=="1") device.executeShellCommand("svc data enable") else device.executeShellCommand("svc data disable")
            if (createdTestPin) context.getSharedPreferences("credentials",0).edit().clear().commit()
            // Leave the explicitly requested real apps visible for parent review; preserve all other approvals.
            store.save(original.filterNot { it.packageName in packages }+selected.map { Approval(it.packageName,it.signer) })
            policy.applyChildPolicy()
            device.executeShellCommand("am start -n org.bramble.launcher/.MainActivity")
            report.put("checks",checks).put("api",android.os.Build.VERSION.SDK_INT).put("testCreatedPinRemoved",createdTestPin)
            File(context.filesDir,"real-app-results.json").writeText(report.toString(2))
        }
        val failures=(0 until checks.length()).map { checks.getJSONObject(it) }.filterNot { it.getBoolean("pass") }
        assertTrue(failures.joinToString("\n") { it.toString() },failures.isEmpty())
    }
}
