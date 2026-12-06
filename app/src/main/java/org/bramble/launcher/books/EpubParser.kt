package org.bramble.launcher.books

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.zip.ZipFile

data class BookChapter(val path: String,val title: String)
data class EpubInfo(val title: String,val author: String,val chapters: List<BookChapter>)

/** A deliberately small, offline EPUB subset. No extraction, scripts, external entities or remote resources. */
object EpubParser {
    const val MAX_FILE=64L*1024*1024
    private const val MAX_ENTRY=16L*1024*1024
    fun resolve(base: String,reference: String): String {
        require(reference.isNotBlank() && reference.length<=4096 && '\\' !in reference && '\u0000' !in reference) { "Unsafe book resource path." }
        val ref=URI(reference.replace(" ","%20"))
        require(ref.scheme==null && ref.authority==null) { "Remote book resources are not supported." }
        val path=URI(null,null,base,null).resolve(ref).normalize().path
        require(path.isNotEmpty() && !path.startsWith('/') && '\\' !in path && '\u0000' !in path && ':' !in path && path.split('/').none { it==".." }) { "Unsafe book resource path." }
        return path
    }
    private fun read(zip: ZipFile,path: String,limit: Int): ByteArray {
        val entry=zip.getEntry(path) ?: error("A book resource is missing.")
        require(!entry.isDirectory && entry.size<=limit) { "A book resource is too large." }
        return zip.getInputStream(entry).use { input ->
            val output=ByteArrayOutputStream(); val buffer=ByteArray(16384)
            while(true) { val count=input.read(buffer); if(count<0) break; require(output.size()+count<=limit) { "A book resource is too large." }; output.write(buffer,0,count) }
            output.toByteArray()
        }
    }
    private fun xml(bytes: ByteArray,visit: (XmlPullParser,Int)->Unit) {
        val parser=XmlPullParserFactory.newInstance().apply { isNamespaceAware=true }.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes),null)
        var event=parser.eventType
        while(event!=XmlPullParser.END_DOCUMENT) {
            require(event!=XmlPullParser.DOCDECL) { "Books containing XML document declarations are not supported." }
            visit(parser,event); event=parser.nextToken()
        }
    }
    fun parse(file: File): EpubInfo {
        require(file.length() in 1..MAX_FILE) { "Choose a book smaller than 64 MiB." }
        return ZipFile(file).use { zip ->
            val entries=zip.entries().asSequence().toList(); require(entries.size<=2048) { "This book contains too many resources." }
            val names=HashSet<String>(); var total=0L
            entries.forEach { entry ->
                val path=entry.name.removeSuffix("/")
                require(path.isNotBlank() && resolve("",path)==path && names.add(entry.name)) { "Unsafe or duplicate book resource." }
                require(entry.size in 0..MAX_ENTRY) { "A book resource is too large." }; total+=entry.size
                require(total<=128L*1024*1024) { "The expanded book is too large." }
            }
            require(zip.getEntry("META-INF/encryption.xml")==null) { "Encrypted or DRM-protected books are not supported." }
            require(read(zip,"mimetype",100).toString(Charsets.UTF_8).trim()=="application/epub+zip") { "This is not an EPUB book." }
            var packagePath=""
            xml(read(zip,"META-INF/container.xml",256*1024)) { p,event ->
                if(event==XmlPullParser.START_TAG && p.name=="rootfile" && packagePath.isEmpty()) packagePath=resolve("",p.getAttributeValue(null,"full-path") ?: "")
            }
            require(packagePath.isNotEmpty()) { "The EPUB package document is missing." }
            val resources=HashMap<String,Pair<String,String>>(); val spine=mutableListOf<String>()
            val title=StringBuilder(); val author=StringBuilder(); var field=""
            xml(read(zip,packagePath,1024*1024)) { p,event ->
                if(event==XmlPullParser.START_TAG) when(p.name) {
                    "title","creator" -> field=p.name
                    "item" -> {
                        val id=p.getAttributeValue(null,"id") ?: ""
                        val href=p.getAttributeValue(null,"href") ?: ""
                        resources[id]=href to (p.getAttributeValue(null,"media-type") ?: "")
                    }
                    "itemref" -> if(p.getAttributeValue(null,"linear")!="no") spine.add(p.getAttributeValue(null,"idref") ?: "")
                }
                if(event==XmlPullParser.TEXT || event==XmlPullParser.CDSECT || event==XmlPullParser.ENTITY_REF) {
                    val destination=if(field=="title") title else if(field=="creator") author else null
                    if(destination!=null && destination.length<512) destination.append(p.text ?: "")
                }
                if(event==XmlPullParser.END_TAG && p.name==field) field=""
            }
            require(spine.isNotEmpty() && spine.size<=200) { "This book's reading order is unsupported." }
            val chapters=spine.mapIndexed { index,id ->
                val item=resources[id] ?: error("The book's reading order is incomplete.")
                require(item.second in setOf("application/xhtml+xml","text/html")) { "This book needs an unsupported reading format." }
                val path=resolve(packagePath,item.first); read(zip,path,2*1024*1024)
                BookChapter(path,"Chapter ${index+1}")
            }
            EpubInfo(title.toString().trim().take(180).ifBlank { "Untitled book" },author.toString().trim().take(180).ifBlank { "Unknown author" },chapters)
        }
    }
    fun chapter(file: File,path: String)=ZipFile(file).use { read(it,resolve("",path),2*1024*1024).toString(Charsets.UTF_8) }
    fun image(file: File,chapter: String,reference: String)=ZipFile(file).use { read(it,resolve(chapter,reference),8*1024*1024) }
    fun plainHtml(text: String)=text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n\n","</p><p>").replace("\n","<br>").let { "<p>$it</p>" }
    fun readableHtml(html: String): String {
        val result=StringBuilder(); var cursor=0
        while(cursor<html.length) {
            val start=html.indexOf('<',cursor)
            if(start<0) { result.append(html,cursor,html.length); break }
            result.append(html,cursor,start)
            val end=html.indexOf('>',start)
            if(end<0) { result.append(html,start,html.length); break }
            val tag=html.substring(start+1,end).trimStart().takeWhile { it.isLetter() }.lowercase()
            if(tag in setOf("script","style")) {
                val close=html.indexOf("</$tag",end+1,ignoreCase=true)
                if(close<0) break
                val closeEnd=html.indexOf('>',close); if(closeEnd<0) break
                cursor=closeEnd+1
            } else { result.append(html,start,end+1); cursor=end+1 }
        }
        return result.toString()
    }
    fun textChapters(text: String): List<BookChapter> {
        require(text.isNotBlank()) { "This text book is empty." }
        val chapters=mutableListOf<BookChapter>(); var offset=0
        while(offset<text.length) {
            chapters.add(BookChapter(offset.toString(),"Part ${chapters.size+1}"))
            var end=(offset+8000).coerceAtMost(text.length)
            if(end<text.length) { val paragraph=text.lastIndexOf("\n\n",end); if(paragraph>offset+2000) end=paragraph+2 }
            offset=end
        }
        return chapters
    }
}
