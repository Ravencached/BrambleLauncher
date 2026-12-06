package org.bramble.launcher.catalog

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Non-exported provider; Android's installer receives a temporary grant to one exact APK. */
class IncludedApkProvider : ContentProvider() {
    override fun onCreate()=true
    private fun file(uri: Uri): File {
        val ctx=requireNotNull(context)
        val segments=uri.pathSegments
        if (segments.size!=2 || segments[0]!="apks" || IncludedApps.entries(ctx).none { it.packageName==segments[1] }) throw FileNotFoundException()
        return File(ctx.cacheDir,"included-apks/${segments[1]}.apk").also { if (!it.isFile) throw FileNotFoundException() }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode!="r") throw FileNotFoundException("Read only")
        return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun getType(uri: Uri)="application/vnd.android.package-archive"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val apk=file(uri); val columns=projection ?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
        return MatrixCursor(columns).apply { addRow(columns.map { when(it) { OpenableColumns.DISPLAY_NAME -> apk.name; OpenableColumns.SIZE -> apk.length(); else -> null } }) }
    }
    override fun insert(uri: Uri, values: ContentValues?): Uri?=throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?)=throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?)=throw UnsupportedOperationException()
}
