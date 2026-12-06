package org.bramble.launcher.catalog

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import java.security.MessageDigest

data class AppEntry(val packageName: String, val label: String, val signer: String, val icon: Drawable)

class AppCatalog(private val context: Context) {
    companion object {
        fun signer(info: PackageInfo): String? = info.signingInfo?.apkContentsSigners?.map { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }?.sorted()?.joinToString(":")
    }
    private fun forbiddenPackages(): Set<String> {
        val pm=context.packageManager
        return setOf("com.android.settings", "com.android.vending", "com.amazon.venezia", "com.android.packageinstaller", "com.google.android.packageinstaller", "org.fdroid.fdroid", "com.aurora.store") +
            listOf("https://example.org", "market://search?q=apps").flatMap { uri ->
                pm.queryIntentActivities(Intent(Intent.ACTION_VIEW,Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE),0).map { it.activityInfo.packageName }
            }
    }
    @Suppress("DEPRECATION")
    private fun entry(result: ResolveInfo): AppEntry? = try {
        val pm=context.packageManager; val pkg=result.activityInfo.packageName
        if(pm.isPackageSuspended(pkg)) null else {
            val info=pm.getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES)
            signer(info)?.let { AppEntry(pkg,result.loadLabel(pm).toString(),it,result.loadIcon(pm)) }
        }
    } catch (_: Exception) { null }

    /** Revalidate only the tapped package; do not load every installed app's icon on the UI thread. */
    fun find(packageName: String): AppEntry? {
        if(packageName==context.packageName || packageName in forbiddenPackages()) return null
        return context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName),0)
            .firstOrNull()?.let { entry(it) }
    }
    @Suppress("DEPRECATION")
    fun entries(): List<AppEntry> {
        val pm = context.packageManager
        val forbidden = forbiddenPackages()
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.packageName !in forbidden }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { entry(it) }.sortedBy { it.label.lowercase() }
    }
}
