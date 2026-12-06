package org.bramble.launcher.catalog

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import java.io.File
import java.security.MessageDigest

/** Only fixed, locally bundled, hash- and certificate-pinned APKs can be staged. */
object IncludedInstaller {
    fun stage(context: Context, app: IncludedApp): Uri {
        require(app.supported) { "This application needs an ARM device." }
        val directory=File(context.cacheDir,"included-apks").apply { mkdirs() }
        val file=File(directory,"${app.packageName}.apk")
        val temporary=File(directory,"${app.packageName}.tmp")
        try {
            context.assets.open(app.asset).use { input -> temporary.outputStream().use { input.copyTo(it) } }
            val digest=MessageDigest.getInstance("SHA-256")
            temporary.inputStream().use { input -> val buffer=ByteArray(65536); while (true) { val count=input.read(buffer); if (count<0) break; digest.update(buffer,0,count) } }
            check(digest.digest().joinToString("") { "%02x".format(it) }==app.sha256) { "Included application failed its integrity check." }
            @Suppress("DEPRECATION")
            val archive=context.packageManager.getPackageArchiveInfo(temporary.path,PackageManager.GET_SIGNING_CERTIFICATES)
                ?: error("Included application could not be read.")
            check(archive.packageName==app.packageName && AppCatalog.signer(archive)==app.signer) { "Included application identity does not match." }
            check(!file.exists() || file.delete())
            check(temporary.renameTo(file))
        } finally { temporary.delete() }
        return Uri.parse("content://${context.packageName}.included/apks/${app.packageName}")
    }
    @Suppress("DEPRECATION")
    fun intent(uri: Uri) = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
