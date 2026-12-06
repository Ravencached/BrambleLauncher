package org.bramble.launcher.policy

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import android.os.Build
import android.content.pm.ApplicationInfo
import org.bramble.launcher.MainActivity
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.catalog.AppEntry
import org.bramble.launcher.data.ConfigStore

class PolicyController(private val context: Context) {
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val admin = ComponentName(context, BrambleAdmin::class.java)
    val isOwner get() = dpm.isDeviceOwnerApp(context.packageName)
    private val restrictions = listOf(
        UserManager.DISALLOW_ADD_USER, UserManager.DISALLOW_USER_SWITCH,
        UserManager.DISALLOW_MODIFY_ACCOUNTS, UserManager.DISALLOW_INSTALL_APPS,
        UserManager.DISALLOW_UNINSTALL_APPS, UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_CREATE_WINDOWS
    )
    fun applyChildPolicy(entries: List<AppEntry>? = null) {
        if (!isOwner) return
        val installed = (entries ?: AppCatalog(context).entries()).associateBy { it.packageName }
        val packages = ConfigStore(context).approvals().filter { installed[it.packageName]?.signer == it.signer }.map { it.packageName }
        dpm.setLockTaskPackages(admin, (listOf(context.packageName) + packages).toTypedArray())
        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_HOME or DevicePolicyManager.LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK)
        val filter = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME); addCategory(Intent.CATEGORY_DEFAULT) }
        dpm.addPersistentPreferredActivity(admin, filter, ComponentName(context, MainActivity::class.java))
        restrictions.forEach { dpm.addUserRestriction(admin, it) }
        // Do not disable development ADB: this build's documented independent recovery relies on it.
        dpm.setUninstallBlocked(admin, context.packageName, true)
        // AOSP 12L+ Quickstep owns a tablet taskbar even when another HOME is selected.
        // Validated only on disposable AOSP emulators; never apply this to physical/vendor launchers.
        if (Build.VERSION.SDK_INT >= 32 && Build.HARDWARE in setOf("ranchu", "goldfish") &&
            context.applicationInfo.flags and ApplicationInfo.FLAG_TEST_ONLY != 0) {
            if (!dpm.isApplicationHidden(admin,"com.android.launcher3")) {
                check(dpm.setApplicationHidden(admin,"com.android.launcher3",true)) { "AOSP taskbar could not be contained" }
            }
        }
    }
    fun lockHome(activity: Activity) {
        if (isOwner && context.getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_LOCKED) {
            check(dpm.isLockTaskPermitted(context.packageName)) { "Bramble is not allowlisted" }
            activity.startLockTask()
        }
    }
    fun launch(activity: Activity, packageName: String) {
        val approval = ConfigStore(context).approvals().find { it.packageName == packageName } ?: error("Application is not approved")
        val entry = AppCatalog(context).find(packageName)?.takeIf { it.signer == approval.signer } ?: error("Application is unavailable or its signing identity changed")
        val intent = context.packageManager.getLaunchIntentForPackage(entry.packageName) ?: error("No launch activity")
        if (isOwner) {
            check(dpm.isLockTaskPermitted(packageName)) { "Application policy has not been applied" }
            activity.startActivity(intent, ActivityOptions.makeBasic().apply { setLockTaskEnabled(true) }.toBundle())
        } else activity.startActivity(intent)
    }
    /** Authentication is enforced by the caller; never exported as a component. */
    fun enterMaintenance(activity: Activity) {
        if (!isOwner) return
        // A process-local timer cannot revoke persistent device policy after a crash.
        // Keep installation restrictions enforced until a dedicated parent installer exists.
        applyChildPolicy()
    }
    fun status(): String = if (!isOwner) "Standard launcher mode — device containment is unavailable." else {
        val state = context.getSystemService(ActivityManager::class.java).lockTaskModeState
        "Managed device • lock task ${if (state == ActivityManager.LOCK_TASK_MODE_LOCKED) "active" else "inactive"}\nApproved policy packages: ${dpm.getLockTaskPackages(admin).size}"
    }
}
