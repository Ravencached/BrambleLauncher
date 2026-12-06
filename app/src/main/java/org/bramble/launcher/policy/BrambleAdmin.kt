package org.bramble.launcher.policy
import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
class BrambleAdmin : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) { super.onEnabled(context, intent) }
}
