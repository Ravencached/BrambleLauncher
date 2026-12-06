package org.bramble.launcher.catalog

import android.content.Context
import android.os.Build
import org.bramble.launcher.data.Approval
import org.json.JSONArray

data class IncludedApp(
    val packageName: String, val label: String, val category: String, val description: String,
    val signer: String, val asset: String, val sha256: String, val abis: List<String>,
    val license: String, val source: String, val sourceUrl: String, val version: String, val default: Boolean
) {
    val approval get() = Approval(packageName, signer)
    val supported get() = abis.isEmpty() || Build.SUPPORTED_ABIS.any { it in abis }
}

object IncludedApps {
    @Volatile private var cached: List<IncludedApp>? = null
    fun entries(context: Context): List<IncludedApp> = cached ?: synchronized(this) {
        cached ?: run {
            val array=JSONArray(context.assets.open("included-apps/catalog.json").bufferedReader().use { it.readText() })
            (0 until array.length()).map { index ->
                val item=array.getJSONObject(index); val abis=item.getJSONArray("abis")
                IncludedApp(item.getString("packageName"),item.getString("label"),item.getString("category"),
                    item.getString("description"),item.getString("signer"),item.getString("asset"),item.getString("sha256"),
                    (0 until abis.length()).map { abis.getString(it) },item.getString("license"),item.getString("source"),
                    item.getString("sourceUrl"),item.getString("version"),item.getBoolean("default"))
            }.also { cached=it }
        }
    }
}
