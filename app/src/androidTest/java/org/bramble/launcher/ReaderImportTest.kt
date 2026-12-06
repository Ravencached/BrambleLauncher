package org.bramble.launcher

import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.bramble.launcher.books.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ReaderImportTest {
    private val instrument=InstrumentationRegistry.getInstrumentation()
    private val context=instrument.targetContext
    private val device=UiDevice.getInstance(instrument)
    private fun fixture(encrypted: Boolean=false): File {
        val file=File.createTempFile("reader-fixture-",".epub",context.cacheDir)
        val entries=linkedMapOf(
            "mimetype" to "application/epub+zip",
            "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="OPS/book.opf"/></rootfiles></container>""",
            "OPS/book.opf" to """<package><metadata><title>Test garden book</title><creator>Bramble validation</creator></metadata><manifest><item id="one" href="one.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="one"/></spine></package>""",
            "OPS/one.xhtml" to "<html><body><h1>Quiet garden</h1><p>Read me safely.</p><a href='https://example.org'>Outside link</a><script>unsafe-sentinel</script></body></html>"
        ).apply { if(encrypted) put("META-INF/encryption.xml","<encryption/>") }
        ZipOutputStream(file.outputStream()).use { zip -> entries.forEach { (name,text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() } }
        return file
    }
    @Test fun importsAndRendersEpubWithoutActiveLinksOrScripts() {
        TestEnvironment.requireVm(device)
        val repository=BookRepository(context); val wasEnabled=repository.enabled; val file=fixture(); var imported: LibraryBook?=null
        try {
            repository.enabled=true; val book=repository.import(Uri.fromFile(file)); imported=book
            assertEquals("Test garden book",book.title); assertEquals(1,book.chapters.size)
            context.startActivity(Intent(context,ReaderActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("book",book.id))
            assertTrue(device.wait(Until.hasObject(By.textContains("Read me safely.")),15_000))
            val body=device.findObject(By.textContains("Outside link")); assertNotNull(body); assertFalse(body.isClickable)
            assertFalse(device.hasObject(By.textContains("unsafe-sentinel")))
        } finally { device.pressHome(); imported?.let { repository.remove(it) }; repository.enabled=wasEnabled; file.delete() }
    }
    @Test fun failedImportLeavesExistingLibraryUntouched() {
        TestEnvironment.requireVm(device)
        val repository=BookRepository(context); val before=repository.books().map { it.id }; val file=fixture(true)
        try {
            assertThrows(IllegalArgumentException::class.java) { repository.import(Uri.fromFile(file)) }
            assertEquals(before,repository.books().map { it.id })
        } finally { file.delete() }
    }
}
