package org.bramble.fixture
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
class FixtureActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40,40,40,40) }
        layout.addView(TextView(this).apply { text = "Test garden — containment fixture"; textSize = 28f })
        fun button(label: String, action: () -> Unit) { layout.addView(Button(this).apply { text = label; setOnClickListener { action() } }) }
        fun attempt(intent: Intent) { try { startActivity(intent) } catch (_: Exception) { AlertDialog.Builder(this).setMessage("No permitted handler").setPositiveButton("OK", null).show() } }
        button("External browser") { attempt(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))) }
        button("System settings") { attempt(Intent(Settings.ACTION_SETTINGS)) }
        button("Share text") { attempt(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"Bramble fixture"), "Share")) }
        button("File picker") { attempt(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE)) }
        button("Home") { attempt(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        button("Finish") { finish() }
        setContentView(layout)
    }
}
