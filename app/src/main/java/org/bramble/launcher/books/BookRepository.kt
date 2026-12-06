package org.bramble.launcher.books

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LibraryBook(val id: String,val title: String,val author: String,val kind: String,val chapters: List<BookChapter>)

class BookRepository(private val context: Context) {
    private val directory=File(context.filesDir,"books").apply { mkdirs() }
    private val catalog=AtomicFile(File(directory,"library.json"))
    private val prefs=context.getSharedPreferences("reading",Context.MODE_PRIVATE)
    var enabled: Boolean get()=prefs.getBoolean("enabled",true); set(value) { check(prefs.edit().putBoolean("enabled",value).commit()) }
    private fun starter(): LibraryBook {
        val story=JSONObject(context.assets.open("books/lantern.json").bufferedReader().use { it.readText() })
        val chapters=story.getJSONArray("chapters")
        return LibraryBook("bramble-lantern",story.getString("title"),story.getString("author"),"starter",(0 until chapters.length()).map { BookChapter(it.toString(),chapters.getJSONObject(it).getString("title")) })
    }
    fun books(): List<LibraryBook> {
        val imported=if(!catalog.baseFile.exists()) emptyList() else runCatching {
            val array=JSONArray(catalog.readFully().toString(Charsets.UTF_8))
            (0 until array.length()).map { i -> val item=array.getJSONObject(i); val chapters=item.getJSONArray("chapters")
                LibraryBook(item.getString("id"),item.getString("title"),item.getString("author"),item.getString("kind"),
                    (0 until chapters.length()).map { n -> chapters.getJSONObject(n).let { BookChapter(it.getString("path"),it.getString("title")) } })
            }.filter { runCatching { source(it).isFile }.getOrDefault(false) }
        }.getOrDefault(emptyList())
        return listOf(starter())+imported
    }
    fun book(id: String)=books().firstOrNull { it.id==id }
    private fun source(book: LibraryBook): File {
        require(book.id.matches(Regex("[a-f0-9-]{36}")) && book.kind in setOf("epub","txt"))
        return File(directory,"${book.id}.${book.kind}")
    }
    private fun save(books: List<LibraryBook>) {
        val array=JSONArray()
        books.filter { it.kind!="starter" }.forEach { book -> array.put(JSONObject().put("id",book.id).put("title",book.title).put("author",book.author).put("kind",book.kind)
            .put("chapters",JSONArray().apply { book.chapters.forEach { put(JSONObject().put("path",it.path).put("title",it.title)) } })) }
        val stream=catalog.startWrite()
        try { stream.write(array.toString().toByteArray()); catalog.finishWrite(stream) } catch(e: Exception) { catalog.failWrite(stream); throw e }
    }
    fun import(uri: Uri): LibraryBook {
        require(books().size<101) { "Your bookshelf is full. Remove a book before adding another." }
        val name=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor -> if(cursor.moveToFirst()) cursor.getString(0) else null } ?: uri.lastPathSegment ?: "book.epub"
        val kind=name.substringAfterLast('.').lowercase(); require(kind in setOf("epub","txt")) { "Choose an EPUB or UTF-8 text book." }
        val id=UUID.randomUUID().toString(); val file=File(directory,"$id.$kind")
        try {
            context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { output ->
                val buffer=ByteArray(65536); var count=0L
                while(true) { val size=input.read(buffer); if(size<0) break; count+=size; require(count<=EpubParser.MAX_FILE) { "Choose a book smaller than 64 MiB." }; output.write(buffer,0,size) }
            } }
            val info=if(kind=="epub") EpubParser.parse(file) else {
                require(file.length()<=8*1024*1024) { "Choose a text book smaller than 8 MiB." }
                EpubInfo(name.substringBeforeLast('.').take(180),"Your library",EpubParser.textChapters(file.readText(Charsets.UTF_8).removePrefix("\uFEFF")))
            }
            val book=LibraryBook(id,info.title,info.author,kind,info.chapters); save(books()+book); return book
        } catch(e: Exception) { file.delete(); throw e }
    }
    fun remove(book: LibraryBook) { require(book.kind!="starter"); save(books().filterNot { it.id==book.id }); source(book).delete(); prefs.edit().remove("${book.id}.chapter").remove("${book.id}.scroll").apply() }
    fun chapter(book: LibraryBook,index: Int): String = when(book.kind) {
        "starter" -> {
            val story=JSONObject(context.assets.open("books/lantern.json").bufferedReader().use { it.readText() })
            EpubParser.plainHtml(story.getJSONArray("chapters").getJSONObject(index).getString("text"))
        }
        "txt" -> {
            val content=source(book).readText(Charsets.UTF_8).removePrefix("\uFEFF")
            val start=book.chapters[index].path.toInt(); val end=book.chapters.getOrNull(index+1)?.path?.toInt() ?: content.length
            EpubParser.plainHtml(content.substring(start,end))
        }
        else -> EpubParser.chapter(source(book),book.chapters[index].path)
    }
    fun image(book: LibraryBook,index: Int,path: String)=EpubParser.image(source(book),book.chapters[index].path,path)
    fun position(book: LibraryBook)=prefs.getInt("${book.id}.chapter",0).coerceIn(0,book.chapters.lastIndex) to prefs.getInt("${book.id}.scroll",0).coerceAtLeast(0)
    fun remember(book: LibraryBook,chapter: Int,scroll: Int) { prefs.edit().putInt("${book.id}.chapter",chapter).putInt("${book.id}.scroll",scroll).apply() }
    var fontSize: Int get()=prefs.getInt("font",22).coerceIn(18,32); set(value) { prefs.edit().putInt("font",value.coerceIn(18,32)).apply() }
    var night: Boolean get()=prefs.getBoolean("night",false); set(value) { prefs.edit().putBoolean("night",value).apply() }
}
