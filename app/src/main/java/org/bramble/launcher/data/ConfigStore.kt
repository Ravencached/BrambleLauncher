package org.bramble.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Approval(val packageName: String, val signer: String)

class ConfigStore(context: Context, preferencesName: String = "configuration") {
    private val prefs = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    /** Seed a new garden once; existing approvals and deliberate removals always win. */
    fun initializeDefaults(defaults: List<Approval>, preserveExisting: Boolean = false) {
        if (prefs.getBoolean("defaults_initialized",false)) return
        val edit=prefs.edit().putBoolean("defaults_initialized",true)
        if (!prefs.contains("approved") && !preserveExisting) edit.putString("approved",encode(defaults))
        check(edit.commit()) { "Default applications could not be saved" }
    }
    fun approvals(): List<Approval> = try {
        val list = JSONArray(prefs.getString("approved", "[]"))
        (0 until list.length()).map { val a = list.getJSONObject(it); Approval(a.getString("package"), a.getString("signer")) }
    } catch (_: Exception) { emptyList() }
    fun save(items: List<Approval>) {
        require(items.map { it.packageName }.distinct().size == items.size)
        check(prefs.edit().putString("approved", encode(items)).commit()) { "Configuration could not be saved" }
    }
    private fun encode(items: List<Approval>): String = JSONArray().apply {
        items.forEach { put(JSONObject().put("package",it.packageName).put("signer",it.signer)) }
    }.toString()
}
