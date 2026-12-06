package org.bramble.launcher.policy

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build

/** Debug source set only; shell's signature DUMP permission is required by the manifest. */
class DevelopmentRecoveryReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.HARDWARE !in setOf("ranchu","goldfish") || context.applicationInfo.flags and ApplicationInfo.FLAG_TEST_ONLY == 0) return
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        if (dpm.isDeviceOwnerApp(context.packageName)) {
            val admin = ComponentName(context,BrambleAdmin::class.java)
            if (dpm.isApplicationHidden(admin,"com.android.launcher3")) {
                dpm.setApplicationHidden(admin,"com.android.launcher3",false)
                check(!dpm.isApplicationHidden(admin,"com.android.launcher3"))
            }
            // Android exposes this specifically for development/testing, never production recovery.
            dpm.clearDeviceOwnerApp(context.packageName)
        }
        resultCode = Activity.RESULT_OK
    }
}
