package org.bramble.launcher.books

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubParserTest {
    private fun book(extra: Map<String,String> = emptyMap(),packageXml: String?=null): File {
        val file=File.createTempFile("bramble-book-",".epub").apply { deleteOnExit() }
        val entries=linkedMapOf(
            "mimetype" to "application/epub+zip",
            "META-INF/container.xml" to """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/book.opf"/></rootfiles></container>""",
            "OEBPS/book.opf" to (packageXml ?: """<package xmlns="http://www.idpf.org/2007/opf"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Little &amp; Lovely</dc:title><dc:creator>Bramble</dc:creator></metadata><manifest><item id="one" href="Text/one.xhtml" media-type="application/xhtml+xml"/><item id="two" href="Text/two.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="two"/><itemref idref="one"/></spine></package>"""),
            "OEBPS/Text/one.xhtml" to "<html><body><p>First chapter.</p></body></html>",
            "OEBPS/Text/two.xhtml" to "<html><body><p>Second chapter.</p></body></html>"
        ).apply { putAll(extra) }
        ZipOutputStream(file.outputStream()).use { zip -> entries.forEach { (name,text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() } }
        return file
    }
    @Test fun followsPackageSpineRatherThanZipEntryOrder() {
        val file=book(); val info=EpubParser.parse(file)
        assertEquals("Little & Lovely",info.title); assertEquals("Bramble",info.author)
        assertEquals(listOf("OEBPS/Text/two.xhtml","OEBPS/Text/one.xhtml"),info.chapters.map { it.path })
        assertTrue(EpubParser.chapter(file,info.chapters.first().path).contains("Second chapter"))
        assertEquals("OEBPS/Images/fox.png",EpubParser.resolve("OEBPS/Text/one.xhtml","../Images/fox.png"))
    }
    @Test fun refusesExternalAndEscapingResources() {
        listOf("https://example.org/a","file:///etc/passwd","//host/book","../../outside","%2e%2e/outside","a\\b").forEach { path ->
            assertThrows("Must refuse $path",IllegalArgumentException::class.java) { EpubParser.resolve("",path) }
        }
        assertThrows(IllegalArgumentException::class.java) { EpubParser.parse(book(mapOf("../outside" to "bad"))) }
    }
    @Test fun refusesDocumentDeclarationsAndEncryption() {
        val xml="""<!DOCTYPE package [<!ENTITY leak SYSTEM "file:///etc/passwd">]><package><metadata><title>&leak;</title></metadata></package>"""
        assertThrows(IllegalArgumentException::class.java) { EpubParser.parse(book(packageXml=xml)) }
        assertThrows(IllegalArgumentException::class.java) { EpubParser.parse(book(mapOf("META-INF/encryption.xml" to "<encryption/>"))) }
    }
    @Test fun boundsFileSizeBeforeOpeningZip() {
        val file=File.createTempFile("bramble-large-",".epub").apply { deleteOnExit() }
        RandomAccessFile(file,"rw").use { it.setLength(EpubParser.MAX_FILE+1) }
        assertThrows(IllegalArgumentException::class.java) { EpubParser.parse(file) }; file.delete()
    }
    @Test fun textChunksKeepEveryCharacterAndEscapeMarkup() {
        val text=("A little story.\n\n".repeat(1300))+"<script>not active</script>"
        val chapters=EpubParser.textChapters(text); assertTrue(chapters.size>1)
        val reconstructed=chapters.mapIndexed { index,chapter -> text.substring(chapter.path.toInt(),chapters.getOrNull(index+1)?.path?.toInt() ?: text.length) }.joinToString("")
        assertEquals(text,reconstructed); assertTrue(EpubParser.plainHtml(text).contains("&lt;script&gt;"))
    }
    @Test fun removesStylesAndScriptsWithoutExecutingOrFollowingResources() {
        assertEquals("<p>Hello</p><p>World</p>",EpubParser.readableHtml("<style>p{color:red}</style><p>Hello</p><script src='https://example.org'>evil()</script><p>World</p>"))
        assertEquals("<p>Safe</p>",EpubParser.readableHtml("<p>Safe</p><script>".plus("<script>".repeat(10000))))
    }
}
