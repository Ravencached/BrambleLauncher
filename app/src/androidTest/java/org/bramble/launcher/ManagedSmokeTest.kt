package org.bramble.launcher

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.UserManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import org.bramble.launcher.catalog.AppCatalog
import org.bramble.launcher.data.Approval
import org.bramble.launcher.data.ConfigStore
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.BrambleAdmin
import org.bramble.launcher.policy.PolicyController

/** Runs only when explicitly installed on the disposable, provisioned emulator. */
@Suppress("DEPRECATION")
class ManagedSmokeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    @Test
    fun testOwnerHomeAndAllowlist() {
        val context = instrumentation.targetContext
        TestEnvironment.requireVm(androidx.test.uiautomator.UiDevice.getInstance(instrumentation))
        val policy = PolicyController(context)
        assertTrue("Provision test emulator first", policy.isOwner)
        val fixture = AppCatalog(context).entries().first { it.packageName == "org.bramble.fixture" }
        val store = ConfigStore(context)
        val old = store.approvals()
        try {
            store.save(listOf(Approval(fixture.packageName, fixture.signer)))
            policy.applyChildPolicy()
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(context, BrambleAdmin::class.java)
            assertTrue(dpm.isLockTaskPermitted(context.packageName))
            assertTrue(dpm.isLockTaskPermitted(fixture.packageName))
            assertFalse(dpm.isLockTaskPermitted("com.android.settings"))
            assertEquals(DevicePolicyManager.LOCK_TASK_FEATURE_HOME or DevicePolicyManager.LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK, dpm.getLockTaskFeatures(admin))
            val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            assertEquals(context.packageName, home?.activityInfo?.packageName)
            assertTrue(context.getSystemService(UserManager::class.java).hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS))
            store.save(listOf(Approval(fixture.packageName,"wrong-signing-identity")))
            policy.applyChildPolicy()
            assertFalse("Signer mismatch must revoke launch authority", dpm.isLockTaskPermitted(fixture.packageName))
        } finally { store.save(old); policy.applyChildPolicy() }
    }
    @Test fun testPinRecoveryAndPersistentThrottle() {
        val context = instrumentation.targetContext
        // Refuse to replace an existing parent's credentials.
        val credentials = Credentials(context)
        assertFalse("Credential tests require a fresh disposable emulator", credentials.configured)
        try {
            val recovery = credentials.setPin("846291")
            assertTrue(credentials.verify("846291"))
            assertTrue(credentials.verify(recovery,true))
            repeat(5) { assertFalse(credentials.verify("000000")) }
            assertTrue(Credentials(context).waitMillis() > 0)
            assertFalse("Correct PIN is also throttled", credentials.verify("846291"))
        } finally { context.getSharedPreferences("credentials",0).edit().clear().commit() }
    }
}
