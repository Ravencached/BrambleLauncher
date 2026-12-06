package org.bramble.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*
import org.bramble.launcher.catalog.*
import org.bramble.launcher.books.*
import org.bramble.launcher.data.*
import org.bramble.launcher.parent.Credentials
import org.bramble.launcher.policy.PolicyController
import org.bramble.launcher.ui.WoodlandDrawable
import org.bramble.launcher.ui.ImmersiveMode
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var config: ConfigStore
    private lateinit var credentials: Credentials
    private lateinit var policy: PolicyController
    private lateinit var books: BookRepository
    private var childPage="home"
    private var selectedBook: android.net.Uri?=null
    private var importingBook=false
    private var apps=emptyList<AppEntry>()
    @Volatile private var catalogGeneration=0
    private var parentUntil=0L
    private var error=""
    private var foreground=false
    private var authGeneration=0
    private var parentScroll: ScrollView?=null
    private val sensitiveDialogs=mutableListOf<AlertDialog>()
    private val worker=Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    private val expire=Runnable { leaveParent() }
    private val packages=object: BroadcastReceiver() { override fun onReceive(context: Context,intent: Intent) { refresh() } }
    private val green=Color.rgb(36,78,73)
    private val secondary=Color.rgb(81,111,105)
    private val cream=Color.rgb(240,248,242)
    private val woodland by lazy { WoodlandDrawable(resources) }
    private fun dp(value: Int)=(value*resources.displayMetrics.density).toInt()
    private val parentActive get()=parentUntil>SystemClock.elapsedRealtime()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state); window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        config=ConfigStore(this); credentials=Credentials(this); policy=PolicyController(this)
        books=BookRepository(this)
        config.initializeDefaults(IncludedApps.entries(this).filter { it.default }.map { it.approval },credentials.configured)
        registerReceiver(packages,IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package")
        })
        registerReceiver(packages,IntentFilter().apply { addAction(Intent.ACTION_PACKAGES_SUSPENDED); addAction(Intent.ACTION_PACKAGES_UNSUSPENDED) })
    }
    override fun onResume() { super.onResume(); foreground=true; ImmersiveMode.apply(window); refresh() }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) ImmersiveMode.apply(window)
    }
    override fun onStop() {
        foreground=false; authGeneration++; parentUntil=0; handler.removeCallbacks(expire)
        sensitiveDialogs.forEach { it.dismiss() }; sensitiveDialogs.clear(); parentScroll=null
        applyPolicy(); super.onStop()
    }
    override fun onDestroy() { unregisterReceiver(packages); handler.removeCallbacks(expire); worker.shutdown(); super.onDestroy() }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); childPage="home"; leaveParent() }
    @Deprecated("Legacy Back is deliberately inert on child Home")
    override fun onBackPressed() { if(parentActive) leaveParent() else if(childPage=="books") { childPage="home"; showHome() } }
    private fun applyPolicy() {
        try { policy.applyChildPolicy(apps) } catch(e: Exception) { error="Policy could not be applied: ${e.javaClass.simpleName}" }
    }
    private fun refresh() {
        val request=++catalogGeneration
        worker.execute {
            if(request!=catalogGeneration) return@execute
            val found=AppCatalog(this).entries()
            runOnUiThread {
                if(isDestroyed || isFinishing || request!=catalogGeneration) return@runOnUiThread
                apps=found
                if(!foreground) { applyPolicy(); return@runOnUiThread }
                if(!parentActive) {
                    applyPolicy()
                    try { policy.lockHome(this) } catch(e: Exception) { error="Containment unavailable: ${e.javaClass.simpleName}" }
                }
                if(parentActive) showParent() else if(childPage=="books" && books.enabled) showBookshelf() else showHome()
            }
        }
    }
    private fun rounded(color: Int,radius: Int)=RippleDrawable(ColorStateList.valueOf(0x30365E66),GradientDrawable().apply { setColor(color); cornerRadius=dp(radius).toFloat() },null)
    private fun text(value: String)=TextView(this).apply { text=value; textSize=16f; setTextColor(green); setPadding(0,dp(8),0,dp(8)) }
    private fun title(value: String)=text(value).apply { textSize=28f; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); setPadding(0,0,0,dp(12)) }
    private fun button(label: String,action: ()->Unit)=Button(this).apply {
        text=label; isAllCaps=false; minHeight=dp(52); textSize=15f; setTextColor(green)
        typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); background=rounded(Color.rgb(207,235,218),18)
        setPadding(dp(22),dp(10),dp(22),dp(10)); stateListAnimator=null; setOnClickListener { action() }
    }
    private fun page(): LinearLayout {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(24),dp(20),dp(24),dp(20)); setBackgroundColor(cream) }
        root.setOnApplyWindowInsetsListener { view,insets ->
            val bars=insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(dp(24)+bars.left,dp(20)+bars.top,dp(24)+bars.right,dp(20)+bars.bottom); insets
        }
        setContentView(root)
        root.post {
            val light=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS or WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            root.windowInsetsController?.setSystemBarsAppearance(light,light)
            ImmersiveMode.apply(window)
        }
        return root
    }
    private fun bounded(root: LinearLayout): LinearLayout {
        val frame=FrameLayout(this); val content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        frame.addView(content,FrameLayout.LayoutParams(dp((resources.configuration.screenWidthDp-48).coerceAtMost(1120)),-1,Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        root.addView(frame,LinearLayout.LayoutParams(-1,0,1f)); return content
    }
    private fun approvedApps()=config.approvals().mapNotNull { a -> apps.find { it.packageName==a.packageName && it.signer==a.signer } }
    private fun showHome() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val root=bounded(page().apply { background=woodland })
        val visible=approvedApps()
        val landscape=resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE && resources.configuration.screenWidthDp>=840 && visible.isNotEmpty()
        val controls=if(landscape) LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            root.orientation=LinearLayout.HORIZONTAL
            root.addView(this,LinearLayout.LayoutParams(dp(264),-1).apply { marginEnd=dp(24) })
        } else root
        val header=LinearLayout(this).apply { orientation=if(landscape) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(24),dp(16),dp(16),dp(16)); background=rounded(Color.argb(242,255,253,245),28) }
        val brand=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        brand.addView(title("Bramble").apply { textSize=32f; letterSpacing=.015f; setPadding(0,0,0,0) })
        brand.addView(text("A little room for wonder.").apply { textSize=14f; setTextColor(secondary); setPadding(0,dp(2),0,0) })
        header.addView(brand,if(landscape) LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))
        header.addView(button("Parent") { if(credentials.configured) authenticate() else setupPin() }.apply { background=rounded(Color.rgb(226,239,226),22); minWidth=dp(96) },LinearLayout.LayoutParams(if(landscape) -1 else -2,-2).apply { if(landscape) topMargin=dp(16) })
        controls.addView(header)
        if(visible.isEmpty()) {
            val space=FrameLayout(this).apply { setPadding(0,dp(16),0,dp(72)) }
            val welcome=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(dp(28),dp(28),dp(28),dp(32)); background=rounded(Color.argb(232,255,255,249),36) }
            welcome.addView(title("Hello, little explorer!").apply { textSize=28f; gravity=Gravity.CENTER })
            welcome.addView(text("Your little world is nearly ready.").apply { gravity=Gravity.CENTER; textSize=18f })
            welcome.addView(text("Ask a grown-up to help your garden grow.").apply { gravity=Gravity.CENTER; textSize=15f; setTextColor(secondary) })
            if(books.enabled) welcome.addView(button("Read a little story") { childPage="books"; showBookshelf() })
            space.addView(welcome,FrameLayout.LayoutParams(dp((resources.configuration.screenWidthDp-80).coerceIn(240,520)),-2,Gravity.CENTER))
            root.addView(space,LinearLayout.LayoutParams(-1,0,1f)); return
        }
        val intro=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(22),dp(16),dp(22),dp(16)); background=rounded(Color.argb(238,255,253,245),24) }
        intro.addView(title("What shall we discover?").apply { textSize=25f; setPadding(0,0,0,dp(3)) })
        intro.addView(text("Pick a favourite and make it your own.").apply { textSize=15f; setTextColor(secondary); setPadding(0,0,0,0) })
        controls.addView(intro,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(24); bottomMargin=dp(18) })
        if(books.enabled) controls.addView(button("Read a story") { childPage="books"; showBookshelf() },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(16) })
        val width=(resources.configuration.screenWidthDp-48).coerceAtMost(1120)-(if(landscape) 288 else 0); val columns=(width/(if(landscape) 220 else 238)).coerceIn(1,4)
        val scroll=ScrollView(this).apply { isFillViewport=true; clipToPadding=false; setPadding(0,0,0,dp(32)); isVerticalScrollBarEnabled=false }
        val grid=GridLayout(this).apply { columnCount=columns; alignmentMode=GridLayout.ALIGN_MARGINS }
        val included=IncludedApps.entries(this).associateBy { it.packageName }
        val colors=listOf("#FFE1A6","#BDE7E8","#DDCEF3","#FFD0BC","#C9E4BD","#F4DCAD")
        visible.forEachIndexed { index,entry ->
            val detail=included[entry.packageName]
            val presentation=AppPresentations.forPackage(entry.packageName)
            val color=presentation?.color ?: when(entry.packageName) { "com.wian.kidorb"->"#FFE1A6"; "net.gcompris.full"->"#BDE7E8"; "org.jellyfin.mobile"->"#DDCEF3"; else->colors[index%colors.size] }
            val tile=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(dp(18),dp(20),dp(18),dp(18))
                isClickable=true; isFocusable=true; contentDescription=entry.label; background=rounded(Color.parseColor(color),30); elevation=dp(2).toFloat()
                setOnClickListener {
                    try { policy.launch(this@MainActivity,entry.packageName) }
                    catch(e: Exception) { error="${entry.label}: ${e.message}"; Toast.makeText(this@MainActivity,"This app is resting. Ask a parent for help.",Toast.LENGTH_SHORT).show(); refresh() }
                }
            }
            tile.addView(text(detail?.category ?: presentation?.category ?: "Explore").apply { textSize=12f; letterSpacing=.12f; gravity=Gravity.CENTER; setPadding(0,0,0,dp(14)); importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO })
            tile.addView(ImageView(this).apply { setImageDrawable(entry.icon); importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO; setPadding(dp(15),dp(15),dp(15),dp(15)); background=rounded(Color.argb(242,255,255,255),30) },LinearLayout.LayoutParams(dp(if(landscape) 84 else 100),dp(if(landscape) 84 else 100)))
            tile.addView(text(detail?.label ?: presentation?.label ?: entry.label).apply { gravity=Gravity.CENTER; textSize=if(landscape) 18f else 21f; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); maxLines=2; ellipsize=android.text.TextUtils.TruncateAt.END; setPadding(0,dp(15),0,dp(4)) })
            tile.addView(text(detail?.description ?: presentation?.description ?: "Something lovely to explore.").apply { gravity=Gravity.CENTER; textSize=13f; maxLines=if(landscape) 1 else 2; ellipsize=android.text.TextUtils.TruncateAt.END; setTextColor(Color.rgb(65,88,83)); setPadding(0,0,0,0); importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO })
            grid.addView(tile,GridLayout.LayoutParams().apply { this.width=dp(width/columns-20); height=dp(if(landscape) 246 else 272); setMargins(dp(10),dp(6),dp(10),dp(16)) })
        }
        scroll.addView(grid); root.addView(scroll,if(landscape) LinearLayout.LayoutParams(0,-1,1f) else LinearLayout.LayoutParams(-1,0,1f))
    }
    private fun showBookshelf() {
        if(!books.enabled) { childPage="home"; showHome(); return }
        childPage="books"; window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val root=bounded(page().apply { background=woodland })
        val header=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; setPadding(dp(20),dp(18),dp(16),dp(18)); background=rounded(Color.argb(244,255,253,245),28) }
        header.addView(LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            addView(title("Your bookshelf").apply { textSize=26f; setPadding(0,0,0,dp(4)) })
            addView(text("Stories to settle into.").apply { textSize=14f; setTextColor(secondary); setPadding(0,0,0,0) })
        },LinearLayout.LayoutParams(0,-2,1f))
        header.addView(button("Home") { childPage="home"; showHome() }); root.addView(header)
        val scroll=ScrollView(this).apply { isVerticalScrollBarEnabled=false }
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(0,dp(22),0,dp(24)) }
        books.books().forEach { book ->
            val card=LinearLayout(this).apply {
                gravity=Gravity.CENTER_VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(16)); background=rounded(Color.argb(245,255,253,245),26)
                isClickable=true; isFocusable=true; contentDescription="Read ${book.title}"
                setOnClickListener { startActivity(Intent(this@MainActivity,ReaderActivity::class.java).putExtra("book",book.id)) }
            }
            if(book.kind=="starter") card.addView(ImageView(this).apply { setImageResource(org.bramble.launcher.R.drawable.woodland_painted); scaleType=ImageView.ScaleType.CENTER_CROP; importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO },LinearLayout.LayoutParams(dp(88),dp(120)).apply { marginEnd=dp(18) })
            val copy=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
            copy.addView(title(book.title).apply { textSize=21f; typeface=Typeface.create("serif",Typeface.BOLD); setPadding(0,0,0,dp(6)) })
            copy.addView(text(book.author).apply { textSize=14f; setTextColor(secondary); setPadding(0,0,0,dp(12)) })
            val position=books.position(book)
            copy.addView(text(if(position.first>0 || position.second>0) "Continue your story · ${position.first+1} / ${book.chapters.size}" else "Open your story · ${book.chapters.size} ${if(book.chapters.size==1) "chapter" else "chapters"}").apply { textSize=13f; setPadding(0,0,0,0) })
            card.addView(copy,LinearLayout.LayoutParams(0,-2,1f)); list.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(16) })
        }
        scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
    }
    private fun sensitiveInput(recovery: Boolean=false)=EditText(this).apply {
        inputType=if(recovery) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS; setSingleLine(); setPadding(dp(16),dp(12),dp(16),dp(12))
    }
    private fun authenticate(recovery: Boolean=false) {
        val wait=credentials.waitMillis()
        if(wait>0) { Toast.makeText(this,"Try again in ${(wait+999)/1000} seconds",Toast.LENGTH_LONG).show(); return }
        val input=sensitiveInput(recovery)
        val dialog=AlertDialog.Builder(this).setTitle(if(recovery) "Offline recovery code" else "Parent PIN").setView(input)
            .setPositiveButton("Unlock",null).setNegativeButton("Cancel",null)
            .setNeutralButton(if(recovery) "Use PIN" else "Forgot PIN") { _,_->authenticate(!recovery) }.create().also { sensitiveDialogs.add(it) }
        dialog.setOnShowListener {
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value=input.text.toString(); input.text.clear(); val generation=authGeneration
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
                worker.execute {
                    val valid=try { credentials.verify(value,recovery) } catch(_: Exception) { false }
                    runOnUiThread {
                        dialog.dismiss()
                        if(!foreground || isFinishing || generation!=authGeneration) return@runOnUiThread
                        if(valid) { beginParent(); if(recovery) setupPin() } else Toast.makeText(this,"Credential not accepted",Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }; dialog.show()
    }
    private fun setupPin() {
        if(credentials.configured && !parentActive) return
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),0,dp(20),0) }
        val pin=sensitiveInput().apply { hint="6–12 digit PIN" }; val confirm=sensitiveInput().apply { hint="Repeat PIN" }
        box.addView(pin); box.addView(confirm)
        val dialog=AlertDialog.Builder(this).setTitle("Set parent PIN").setView(box).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create().also { sensitiveDialogs.add(it) }
        dialog.setOnShowListener {
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value=pin.text.toString()
                if(!Rules.pinValid(value) || value!=confirm.text.toString()) { pin.error="Use matching PINs with 6–12 digits"; return@setOnClickListener }
                if(credentials.configured && !parentActive) { dialog.dismiss(); return@setOnClickListener }
                pin.text.clear(); confirm.text.clear(); dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
                worker.execute {
                    val result=runCatching { credentials.setPin(value) }
                    runOnUiThread {
                        dialog.dismiss()
                        if(isDestroyed || isFinishing || !foreground) return@runOnUiThread
                        if(result.isSuccess) {
                            beginParent()
                            AlertDialog.Builder(this).setTitle("Save your offline recovery code")
                                .setMessage("Write this code down and keep it away from the tablet. It replaces any previous code.\n\n${result.getOrThrow()}")
                                .setCancelable(false).setPositiveButton("I saved the code",null).show().also { sensitiveDialogs.add(it) }.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else Toast.makeText(this,"Credentials could not be saved",Toast.LENGTH_LONG).show()
                    }
                }
            }
        }; dialog.show()
    }
    private fun beginParent() { parentUntil=SystemClock.elapsedRealtime()+120_000; handler.removeCallbacks(expire); handler.postDelayed(expire,120_000); showParent() }
    private fun leaveParent() {
        parentUntil=0; authGeneration++; handler.removeCallbacks(expire); parentScroll=null; childPage="home"
        sensitiveDialogs.forEach { it.dismiss() }; sensitiveDialogs.clear(); applyPolicy(); showHome()
        try { policy.lockHome(this) } catch(_: Exception) { }
    }
    private fun showParent() {
        if(!parentActive) { leaveParent(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val restoreScroll=parentScroll?.scrollY ?: 0; val root=bounded(page())
        val header=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(22),dp(18),dp(22),dp(18)); background=rounded(Color.rgb(255,253,247),26) }
        header.addView(title("Parent garden").apply { setPadding(0,0,0,dp(4)) })
        header.addView(text("Choose what grows here.").apply { setPadding(0,0,0,dp(12)); setTextColor(secondary) })
        header.addView(button("Return to child mode") { leaveParent() })
        header.addView(button("Adult exit") { adultExit() },LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(8) })
        root.addView(header)
        val scroll=ScrollView(this).apply { isVerticalScrollBarEnabled=false }; parentScroll=scroll
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(0,dp(20),0,dp(24)) }
        if(error.isNotBlank()) list.addView(text(error))
        list.addView(text(if(policy.isOwner) "Managed child mode is active" else "Device setup is not finished").apply { textSize=14f; setTextColor(secondary) })
        val includedApps=IncludedApps.entries(this)
        if(includedApps.isNotEmpty()) list.addView(title("Included with Bramble").apply { textSize=21f; setPadding(0,dp(12),0,dp(8)) })
        val approvals=config.approvals()
        includedApps.forEach { item ->
            val installed=apps.firstOrNull { it.packageName==item.packageName }; val ready=installed?.signer==item.signer
            val status=when {
                installed!=null && !ready->"A different signing identity is installed. Ask your device administrator to check it."
                ready->if(approvals.any { it==item.approval }) "Ready in the child garden" else "Installed · not shown to your child"
                !item.supported->"Included for ARM tablets · unavailable in this PC test device"
                policy.isOwner->"Included · add during device setup"
                else->"Included · ready to install"
            }
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(18),dp(14),dp(18),dp(14)); background=rounded(Color.rgb(255,253,247),22) }
            card.addView(text(item.label+if(item.default) " · Starter app" else " · Optional").apply { textSize=17f; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); setPadding(0,0,0,dp(4)) })
            card.addView(text(status).apply { textSize=14f; setTextColor(secondary); setPadding(0,0,0,dp(4)) })
            if(installed==null && item.supported && !policy.isOwner) card.addView(button("Install ${item.label}") { installIncluded(item) })
            list.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(10) })
        }
        if(includedApps.isNotEmpty()) list.addView(button("Restore starter apps") {
            if(!parentActive) { leaveParent(); return@button }
            val defaults=IncludedApps.entries(this).filter { it.default }.map { it.approval }
            updateApprovals(defaults+config.approvals().filterNot { old->defaults.any { it.packageName==old.packageName } })
        })
        list.addView(title("Your child's apps").apply { textSize=21f; setPadding(0,dp(28),0,dp(4)) })
        list.addView(text("Choose the apps your child can open. Check each app's ads, purchases and content before adding it.").apply { textSize=14f; setTextColor(secondary) })
        val included=IncludedApps.entries(this).associateBy { it.packageName }
        approvals.filter { a->apps.none { it.packageName==a.packageName && it.signer==a.signer } }.forEach { approval ->
            if(included[approval.packageName]==null) {
                list.addView(text("${approval.packageName} is unavailable and hidden from your child."))
                list.addView(button("Remove unavailable app") { updateApprovals(config.approvals().filterNot { it.packageName==approval.packageName }) })
            }
        }
        val ordered=approvedApps()+apps.filter { a->approvals.none { it.packageName==a.packageName && it.signer==a.signer } }
        ordered.forEach { entry ->
            val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(8)); background=rounded(Color.rgb(255,253,247),20); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(10) } }
            val approved=approvals.any { it.packageName==entry.packageName && it.signer==entry.signer }
            val check=CheckBox(this).apply {
                text=entry.label; contentDescription=entry.packageName; isChecked=approved; minHeight=dp(64); textSize=16f; setTextColor(green); buttonTintList=ColorStateList.valueOf(green)
                setOnCheckedChangeListener { _,checked ->
                    if(!parentActive) { leaveParent(); return@setOnCheckedChangeListener }
                    val next=config.approvals().filterNot { it.packageName==entry.packageName }.toMutableList()
                    if(checked) next.add(Approval(entry.packageName,entry.signer)); updateApprovals(next)
                }
            }
            row.addView(check,LinearLayout.LayoutParams(0,-2,1f))
            if(approved) {
                row.addView(button("↑") { move(entry.packageName,-1) }.apply { contentDescription="Move ${entry.label} earlier"; minWidth=dp(48); setPadding(dp(12),dp(10),dp(12),dp(10)) })
                row.addView(button("↓") { move(entry.packageName,1) }.apply { contentDescription="Move ${entry.label} later"; minWidth=dp(48); setPadding(dp(12),dp(10),dp(12),dp(10)) })
            }
            list.addView(row)
        }
        list.addView(title("Story corner").apply { textSize=21f; setPadding(0,dp(24),0,dp(8)) })
        list.addView(CheckBox(this).apply {
            text="Show the bookshelf"; textSize=16f; setTextColor(green); minHeight=dp(56); isChecked=books.enabled
            setOnCheckedChangeListener { _,enabled -> if(parentActive) books.enabled=enabled else leaveParent() }
        })
        if(selectedBook!=null) list.addView(button(if(importingBook) "Adding your book…" else "Finish adding selected book") { importSelectedBook() }.apply { isEnabled=!importingBook })
        if(!policy.isOwner) list.addView(button("Add an EPUB or text book") { chooseBook() })
        else list.addView(text("Books are added during device setup. Reading is completely offline once they are on the bookshelf.").apply { textSize=14f; setTextColor(secondary) })
        books.books().filter { it.kind!="starter" }.forEach { book -> list.addView(button("Remove ${book.title}") {
            if(!parentActive) { leaveParent(); return@button }
            AlertDialog.Builder(this).setTitle("Remove this book?").setMessage(book.title+" will leave the bookshelf. Your original file will not be changed.")
                .setPositiveButton("Remove") { _,_ -> if(parentActive) { books.remove(book); showParent() } else leaveParent() }
                .setNegativeButton("Keep book",null).show().also { sensitiveDialogs.add(it) }
        }) }
        list.addView(title("Parent settings").apply { textSize=21f; setPadding(0,dp(24),0,dp(8)) })
        list.addView(button("Change PIN and recovery code") { if(parentActive) setupPin() else leaveParent() })
        list.addView(button("Open-source apps & credits") { showCredits() })
        list.addView(button("Device details") {
            if(!parentActive) { leaveParent(); return@button }
            AlertDialog.Builder(this).setTitle("Device details").setMessage(policy.status()+"\n\nAndroid API ${Build.VERSION.SDK_INT}\nFree app storage: ${filesDir.usableSpace/(1024*1024)} MiB\n\nParent access closes after two minutes. Bramble has no network permission. Included apps remain separate open-source programs.")
                .setPositiveButton("Done",null).show().also { sensitiveDialogs.add(it) }
        })
        scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); scroll.post { scroll.scrollTo(0,restoreScroll) }
    }
    private fun adultExit() {
        if(!foreground || !parentActive) { leaveParent(); return }
        val generation=authGeneration
        if(policy.isOwner) {
            AlertDialog.Builder(this).setTitle("Managed device recovery")
                .setMessage("This device is managed. Leaving its protected environment needs the administrator's recovery procedure. This alpha cannot safely release a production device owner.")
                .setPositiveButton("Stay in Bramble",null).show().also { sensitiveDialogs.add(it) }
            return
        }
        fun open(action: String) {
            if(!foreground || !parentActive || generation!=authGeneration) { leaveParent(); return }
            runCatching { startActivity(Intent(action)) }.onFailure {
                Toast.makeText(this,"Android could not open this setting on this device.",Toast.LENGTH_LONG).show()
            }
        }
        AlertDialog.Builder(this).setTitle("Adult exit")
            .setMessage("Open Android settings to manage this tablet, or choose another Home app to leave Bramble as the default launcher. Returning to Bramble closes parent access.")
            .setPositiveButton("Android settings") { _,_ -> open(android.provider.Settings.ACTION_SETTINGS) }
            .setNeutralButton("Choose Home app") { _,_ -> open(android.provider.Settings.ACTION_HOME_SETTINGS) }
            .setNegativeButton("Stay in Bramble",null).show().also { sensitiveDialogs.add(it) }
    }
    private fun installIncluded(item: IncludedApp) {
        if(!parentActive || policy.isOwner) { if(!parentActive) leaveParent(); return }
        if(!packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this).setTitle("Allow Bramble to add included apps")
                .setMessage("Android needs you to allow installation from Bramble. Turn on that permission, then return here to continue.")
                .setPositiveButton("Open Android setting") { _,_->if(parentActive) startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:$packageName"))) }
                .setNegativeButton("Cancel",null).show().also { sensitiveDialogs.add(it) }; return
        }
        Toast.makeText(this,"Preparing ${item.label}…",Toast.LENGTH_SHORT).show(); val generation=authGeneration
        worker.execute {
            val result=runCatching { IncludedInstaller.stage(this,item) }
            runOnUiThread {
                if(!foreground || !parentActive || generation!=authGeneration) return@runOnUiThread
                result.onSuccess { startActivity(IncludedInstaller.intent(it)) }.onFailure { error=it.message ?: "This app could not be prepared."; showParent() }
            }
        }
    }
    @Suppress("DEPRECATION")
    private fun chooseBook() {
        if(!parentActive || policy.isOwner) return
        val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES,arrayOf("application/epub+zip","text/plain"))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        runCatching { startActivityForResult(intent,71) }.onFailure { Toast.makeText(this,"A file picker is not available on this device.",Toast.LENGTH_LONG).show() }
    }
    @Deprecated("Legacy result callback for the platform file picker")
    override fun onActivityResult(requestCode: Int,resultCode: Int,data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==71 && resultCode==RESULT_OK && data?.data!=null) {
            selectedBook=data.data
            runCatching { contentResolver.takePersistableUriPermission(data.data!!,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Toast.makeText(this,"Book selected. Open Parent to add it to the bookshelf.",Toast.LENGTH_LONG).show()
        }
    }
    private fun importSelectedBook() {
        if(!parentActive || importingBook) return
        val uri=selectedBook ?: return; importingBook=true; showParent()
        worker.execute {
            val result=runCatching { books.import(uri) }
            runOnUiThread {
                importingBook=false
                if(result.isSuccess) {
                    selectedBook=null; runCatching { contentResolver.releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    Toast.makeText(this,"Your book is on the bookshelf.",Toast.LENGTH_SHORT).show()
                } else error=result.exceptionOrNull()?.message ?: "This book could not be added."
                if(!isDestroyed && foreground) { if(parentActive) showParent() else refresh() }
            }
        }
    }
    private fun showCredits() {
        if(!parentActive) { leaveParent(); return }
        val body=IncludedApps.entries(this).joinToString("\n\n") { "${it.label} ${it.version}\n${it.license}\nSource: ${it.source}\nCorresponding source: ${it.sourceUrl}" }
        AlertDialog.Builder(this).setTitle("Open-source apps & credits").setMessage("BrambleLauncher · MIT\n\nIncluded apps keep their original authors, licenses and signatures.\n\n$body")
            .setPositiveButton("Done",null).show().also { sensitiveDialogs.add(it) }
    }
    private fun updateApprovals(next: List<Approval>) {
        if(!parentActive) { leaveParent(); return }
        try { config.save(next); applyPolicy() } catch(e: Exception) { error="Save failed: ${e.javaClass.simpleName}" }
        showParent()
    }
    private fun move(pkg: String,delta: Int) {
        if(!parentActive) { leaveParent(); return }
        val next=config.approvals().toMutableList(); val index=next.indexOfFirst { it.packageName==pkg }; val target=index+delta
        if(index>=0 && target in next.indices) { val item=next.removeAt(index); next.add(target,item); updateApprovals(next) }
    }
}
