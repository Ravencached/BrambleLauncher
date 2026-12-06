package org.bramble.launcher.books

import android.app.Activity
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.style.URLSpan
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.*
import java.util.concurrent.Executors
import org.bramble.launcher.ui.ImmersiveMode

/** Offline native text rendering: no WebView, JavaScript, active hyperlinks or remote image loading. */
class ReaderActivity : Activity() {
    private lateinit var repository: BookRepository
    private lateinit var book: LibraryBook
    private lateinit var scroll: ScrollView
    private var chapter=0
    private var pendingScroll=0
    private var generation=0
    private val worker=Executors.newSingleThreadExecutor()
    private fun dp(value: Int)=(value*resources.displayMetrics.density).toInt()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state); repository=BookRepository(this)
        val selected=repository.book(intent.getStringExtra("book") ?: "")
        if(selected==null || !repository.enabled) { finish(); return }
        book=selected; val position=repository.position(book); chapter=position.first; pendingScroll=position.second
        showChapter()
    }
    private fun remember() { if(::book.isInitialized && ::scroll.isInitialized) repository.remember(book,chapter,scroll.scrollY) }
    override fun onResume() { super.onResume(); ImmersiveMode.apply(window) }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) ImmersiveMode.apply(window)
    }
    override fun onPause() { remember(); super.onPause() }
    override fun onDestroy() { generation++; worker.shutdown(); super.onDestroy() }
    private fun showChapter() {
        val request=++generation
        val night=repository.night
        val paper=Color.parseColor(if(night) "#182D2B" else "#FFFCF3")
        val ink=Color.parseColor(if(night) "#F3EDDC" else "#244E49")
        val surface=Color.parseColor(if(night) "#2D4842" else "#E8EEDF")
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setBackgroundColor(paper); setPadding(dp(18),dp(14),dp(18),dp(14)) }
        val contentWidth=dp((resources.configuration.screenWidthDp-36).coerceAtMost(820))
        root.setOnApplyWindowInsetsListener { view,insets -> val bars=insets.getInsets(WindowInsets.Type.systemBars()); view.setPadding(dp(18)+bars.left,dp(14)+bars.top,dp(18)+bars.right,dp(14)+bars.bottom); insets }
        fun label(value: String,size: Float)=TextView(this).apply { text=value; textSize=size; setTextColor(ink) }
        fun action(value: String,description: String=value,run: ()->Unit)=Button(this).apply {
            text=value; contentDescription=description; isAllCaps=false; minHeight=dp(48); minWidth=dp(48); setTextColor(ink)
            background=GradientDrawable().apply { setColor(surface); cornerRadius=dp(16).toFloat() }; setPadding(dp(12),dp(8),dp(12),dp(8)); setOnClickListener { run() }
        }
        val toolbar=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        toolbar.addView(action("Books","Return to bookshelf") { remember(); finish() })
        toolbar.addView(label("Story time",19f).apply { gravity=Gravity.CENTER; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL) },LinearLayout.LayoutParams(0,-2,1f))
        toolbar.addView(action(if(night) "Day" else "Night") { remember(); pendingScroll=scroll.scrollY; repository.night=!night; showChapter() })
        root.addView(toolbar,LinearLayout.LayoutParams(contentWidth,-2))
        val tools=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; setPadding(0,dp(12),0,dp(12)) }
        tools.addView(action("Chapters") {
            AlertDialog.Builder(this).setTitle(book.title).setSingleChoiceItems(book.chapters.map { it.title }.toTypedArray(),chapter) { dialog,index -> remember(); chapter=index; pendingScroll=0; dialog.dismiss(); showChapter() }.setNegativeButton("Close",null).show()
        },LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=dp(10) })
        tools.addView(action("A−","Smaller text") { remember(); pendingScroll=scroll.scrollY; repository.fontSize-=2; showChapter() })
        tools.addView(action("A+","Larger text") { remember(); pendingScroll=scroll.scrollY; repository.fontSize+=2; showChapter() },LinearLayout.LayoutParams(-2,-2).apply { marginStart=dp(8) })
        root.addView(tools,LinearLayout.LayoutParams(contentWidth,-2))
        scroll=ScrollView(this).apply { isFillViewport=true }
        val page=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(10),dp(20),dp(10),dp(36)) }
        page.addView(label(book.title,28f).apply { typeface=Typeface.create("serif",Typeface.BOLD); setPadding(0,0,0,dp(6)) })
        page.addView(label(book.author,14f).apply { setPadding(0,0,0,dp(26)) })
        page.addView(label(book.chapters[chapter].title,18f).apply { typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); setPadding(0,0,0,dp(16)) })
        val body=label("Opening your story…",repository.fontSize.toFloat()).apply {
            typeface=Typeface.create("serif",Typeface.NORMAL); setLineSpacing(dp(5).toFloat(),1.25f)
            linksClickable=false; setTextIsSelectable(false)
        }
        page.addView(body); scroll.addView(page); root.addView(scroll,LinearLayout.LayoutParams(contentWidth,0,1f))
        val footer=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; setPadding(0,dp(12),0,0) }
        footer.addView(action("Previous") { remember(); chapter--; pendingScroll=0; showChapter() }.apply { isEnabled=chapter>0; alpha=if(isEnabled) 1f else .4f })
        footer.addView(label("${chapter+1} / ${book.chapters.size}",14f).apply { gravity=Gravity.CENTER; contentDescription="Chapter ${chapter+1} of ${book.chapters.size}" },LinearLayout.LayoutParams(0,-2,1f))
        footer.addView(action("Next") { remember(); chapter++; pendingScroll=0; showChapter() }.apply { isEnabled=chapter<book.chapters.lastIndex; alpha=if(isEnabled) 1f else .4f })
        root.addView(footer,LinearLayout.LayoutParams(contentWidth,-2)); setContentView(root)
        root.post {
            val light=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS or WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            root.windowInsetsController?.setSystemBarsAppearance(if(night) 0 else light,light)
            ImmersiveMode.apply(window)
        }
        val current=chapter; val restore=pendingScroll
        val maximumWidth=(contentWidth-dp(28)).coerceAtLeast(dp(120))
        worker.execute {
            val result=runCatching {
                val html=EpubParser.readableHtml(repository.chapter(book,current))
                var images=0; var pixels=0L
                val formatted=Html.fromHtml(html,Html.FROM_HTML_MODE_LEGACY,Html.ImageGetter { source ->
                    runCatching {
                        require(++images<=12 && book.kind=="epub")
                        val bytes=repository.image(book,current,source)
                        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }; BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                        require(bounds.outWidth>0 && bounds.outHeight>0 && bounds.outWidth.toLong()*bounds.outHeight<=16_000_000)
                        var sample=1
                        while(bounds.outWidth/sample>maximumWidth*2 || bounds.outWidth.toLong()*bounds.outHeight/(sample.toLong()*sample)>4_000_000) sample*=2
                        pixels+=bounds.outWidth.toLong()*bounds.outHeight/(sample.toLong()*sample); require(pixels<=12_000_000)
                        val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply { inSampleSize=sample }) ?: error("Unreadable image")
                        BitmapDrawable(resources,bitmap).apply { val width=bitmap.width.coerceAtMost(maximumWidth); setBounds(0,0,width,(bitmap.height.toLong()*width/bitmap.width).toInt()) }
                    }.getOrNull()
                },null)
                SpannableStringBuilder(formatted).apply { getSpans(0,length,URLSpan::class.java).forEach { removeSpan(it) } }
            }
            runOnUiThread {
                if(isDestroyed || isFinishing || request!=generation) return@runOnUiThread
                body.text=result.getOrElse { "This chapter could not be opened. Return to your bookshelf and ask a parent for help." }
                scroll.post { if(request==generation) scroll.scrollTo(0,restore) }
            }
        }
    }
}
