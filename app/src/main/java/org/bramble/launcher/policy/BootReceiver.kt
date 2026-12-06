package org.bramble.launcher.policy
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) return
        try { PolicyController(context).applyChildPolicy() }
        catch (e: Exception) { context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE).edit().putString("policy", e.javaClass.simpleName).apply() }
    }
}
