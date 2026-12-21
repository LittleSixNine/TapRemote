package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity:LocalizedActivity() {
    private data class Candidate(val name: String, val address: String, val port: Int)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private val visibleNames = linkedSetOf<String>()
    private val candidates = linkedMapOf<String, Candidate>()
    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var scanGen = 0
    private var isResolving = false
    private var scanError: String? = null
    private var selector: TextView? = null
    private var showingWelcome = false
    private var suppressAutoOpen = false
    private var hasAutoOpened = false
    private var listContainer: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nsdManager = getSystemService(NSD_SERVICE) as? NsdManager
        configureSystemBars()
        suppressAutoOpen = intent?.getBooleanExtra(EXTRA_CHOOSE, false) == true

        val restored=savedInstanceState?.getInt("step")
        val replay=intent.getBooleanExtra(Welcome.EXTRA,false)
        intent.removeExtra(Welcome.EXTRA)
        when {
            watch->setContentView(buildDeviceView())
            restored==2->setupPage(2)
            restored==1 || replay || (restored==null && !Welcome.isCompleted(this))->setupPage(1)
            else->setContentView(buildDeviceView())
        }
    }

    private var step=0
    override fun onSaveInstanceState(out:Bundle){
        out.putInt("step",step)
        super.onSaveInstanceState(out)
    }

    private fun setupPage(page:Int){
        stopScan()
        showingWelcome=true
        step=page
        listContainer=null
        if(page==1){
            setContentView(Welcome(this,1).apply { intro { setupPage(2);startScan() } })
        }else{
            val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            listContainer=list
            setContentView(Welcome(this,2,back={setupPage(1)}).apply {
                devices(list,::networkHelp,::startScan)
            })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(!watch && intent.getBooleanExtra(Welcome.EXTRA,false)){
            intent.removeExtra(Welcome.EXTRA)
            setupPage(1)
            return
        }
        if(intent.getBooleanExtra(EXTRA_CHOOSE,false)){
            suppressAutoOpen=true
            if(showingWelcome && Welcome.isCompleted(this))enterDevicePage()
        }
        resumeSaved()
    }

    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request==SETUP_REQUEST && result==RESULT_OK && showingWelcome){
            suppressAutoOpen=true
            enterDevicePage()
        }
    }

    override fun onBackPressed(){
        if(step==2)setupPage(1)
        else if(step==1 && Welcome.isCompleted(this))enterDevicePage()
        else super.onBackPressed()
    }

    private fun resumeSaved():Boolean {
        if(!intent.getBooleanExtra("resumeSaved",false) || showingWelcome)return false
        intent.removeExtra("resumeSaved")
        val tv=TelevisionList(this).selected() ?: return false
        openRemote(Candidate(tv.name,tv.host,tv.port))
        return true
    }

    override fun onStart() {
        super.onStart()
        if (discoveryListener==null && (step==2 || (!showingWelcome && !resumeSaved()))) {
            startScan()
        }
    }

    override fun onStop() {
        super.onStop()
        stopScan()
    }

    override fun onDestroy() {
        stopScan()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun enterDevicePage() {
        step=0
        showingWelcome = false
        setContentView(buildDeviceView())
        startScan()
    }

    private fun startScan() {
        stopScan()
        scanError = null
        val manager = nsdManager ?: return reportScanFailure(getString(R.string.unsupported_scan))
        val gen = ++scanGen
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = postIfCurrent(gen) {
                discoveryListener = null
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = postIfCurrent(gen) {
                reportScanFailure(getString(R.string.scan_failed))
            }

            override fun onServiceFound(info: NsdServiceInfo) = postIfCurrent(gen) {
                if (info.serviceType.contains(SERVICE_TYPE_PREFIX) && visibleNames.add(info.serviceName)) {
                    resolveQueue.addLast(info)
                    pumpResolveQueue(gen)
                }
            }

            override fun onServiceLost(info: NsdServiceInfo) = postIfCurrent(gen) {
                visibleNames.remove(info.serviceName)
                resolveQueue.removeAll { it.serviceName == info.serviceName }
                if (candidates.remove(info.serviceName) != null) {
                    renderCandidates()
                }
            }
        }
        discoveryListener = listener
        renderCandidates()
        try {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: SecurityException) {
            reportScanFailure(getString(R.string.network_permission))
        } catch (_: RuntimeException) {
            reportScanFailure(getString(R.string.scan_failed))
        }
    }

    private fun reportScanFailure(message: String) {
        scanError = message
        stopScan()
    }

    private fun stopScan() {
        scanGen += 1
        isResolving = false
        resolveQueue.clear()
        visibleNames.clear()
        candidates.clear()
        val active = discoveryListener
        discoveryListener = null
        if (active != null) {
            try {
                nsdManager?.stopServiceDiscovery(active)
            } catch (_: RuntimeException) {
            }
        }
        renderCandidates()
    }

    @Suppress("DEPRECATION")
    private fun pumpResolveQueue(gen: Int) {
        if (gen != scanGen || isResolving) return
        val next = resolveQueue.removeFirstOrNull() ?: return
        val manager = nsdManager ?: return
        isResolving = true
        manager.resolveService(next, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = postIfCurrent(gen) {
                isResolving = false
                visibleNames.remove(next.serviceName)
                pumpResolveQueue(gen)
            }

            override fun onServiceResolved(info: NsdServiceInfo) = postIfCurrent(gen) {
                isResolving = false
                val host = info.host?.hostAddress
                val model = info.attributes.entries.firstOrNull { it.key.equals("rpMd", true) }
                    ?.value?.toString(Charsets.UTF_8)
                if (
                    next.serviceName in visibleNames &&
                    model?.startsWith("AppleTV", true) == true &&
                    !host.isNullOrBlank() &&
                    info.port in 1..65535
                ) {
                    val candidate = Candidate(next.serviceName, host, info.port)
                    candidates[next.serviceName] = candidate
                    TelevisionList(this@MainActivity).remember(AppleTvEndpoint(candidate.name,candidate.name,host,info.port),false)
                    renderCandidates()
                    maybeAutoOpen(candidate)
                }
                pumpResolveQueue(gen)
            }
        })
    }

    private fun maybeAutoOpen(candidate: Candidate) {
        if (showingWelcome || suppressAutoOpen || hasAutoOpened) return
        val last = getSharedPreferences(PREFS_REMOTE, 0).getString(KEY_LAST, null)
        if (!last.isNullOrBlank() && last == candidate.name && TelevisionList(this).saved(last)) {
            openRemote(candidate)
        }
    }

    private fun openRemote(candidate: Candidate) {
        hasAutoOpened = true
        val intent=RemoteActivity.createIntent(this, candidate.name, candidate.address, candidate.port)
        if(showingWelcome){
            startActivityForResult(intent.putExtra(Welcome.EXTRA,true),SETUP_REQUEST)
            return
        }
        if(watch) intent.setClass(this,WatchRemote::class.java)
        startActivity(intent)
    }

    private fun postIfCurrent(gen: Int, block: () -> Unit) {
        mainHandler.post {
            if (gen == scanGen) block()
        }
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        window.decorView.setBackgroundColor(COLOR_BG)
        window.statusBarColor = COLOR_BG
        window.navigationBarColor = COLOR_BG
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        } else {
            val flags = window.decorView.systemUiVisibility and
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            window.decorView.systemUiVisibility = flags
        }
    }

    private var expanded = true
    private lateinit var deviceRoot: LinearLayout
    private lateinit var deviceHeader: LinearLayout
    private lateinit var deviceList: ScrollView
    private lateinit var idlePanel: FrameLayout
    private lateinit var idleButtons: LinearLayout
    private val compact get() = resources.configuration.screenHeightDp < 510

    private fun watchPicker():LinearLayout {
        val content=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL
            setPadding(dp(20),dp(28),dp(20),dp(34))}
        listContainer=content
        renderWatch(content)
        return LinearLayout(this).apply {
            setBackgroundColor(COLOR_BG)
            addView(ScrollView(this@MainActivity).apply {addView(content)},MATCH_PARENT,MATCH_PARENT)
        }
    }
    private fun renderWatch(content:LinearLayout){
        val saved=TelevisionList(this)
        fun label(value:String)=TextView(this).apply {
            text=value;gravity=Gravity.CENTER;textSize=14f;setTextColor(COLOR_TEXT)
            setPadding(dp(6),dp(5),dp(6),dp(5))
        }
        content.addView(label(getString(R.string.choose_tv)),MATCH_PARENT,dp(36))
        val all=candidates.values.toList()+saved.all().filterNot{it.name in candidates}.map{Candidate(it.name,it.host,it.port)}
        all.forEach { item ->
            content.addView(label(item.name).apply {
                background=remoteBezel(22)
                setOnClickListener{openRemote(item)}
                setOnLongClickListener{
                    AlertDialog.Builder(this@MainActivity).setMessage(getString(R.string.forget_title))
                        .setPositiveButton(getString(R.string.forget)){_,_-> saved.forget(item.name);renderCandidates()}
                        .setNegativeButton(getString(R.string.cancel),null).show()
                    true
                }
            },LinearLayout.LayoutParams(MATCH_PARENT,dp(46)).apply{bottomMargin=dp(5)})
        }
        if(all.isEmpty())content.addView(label(scanError?:getString(R.string.connect_wifi)))
        content.addView(label(getString(R.string.language)).apply{setOnClickListener{chooseLanguage()}},MATCH_PARENT,dp(44))
        content.addView(label(getString(R.string.rescan)).apply {setOnClickListener {startScan()}},MATCH_PARENT,dp(44))
    }

    private fun buildDeviceView(): LinearLayout {
        if(watch) return watchPicker()
        deviceRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
        }
        applySafeInsets(deviceRoot,16,if(compact) 4 else 14,if(compact) 4 else 8)
        deviceHeader = LinearLayout(this).apply {
            setPadding(dp(4),0,dp(4),0)
            gravity=Gravity.CENTER
        }
        deviceRoot.addView(deviceHeader,MATCH_PARENT,dp(58))
        listContainer = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        deviceList = ScrollView(this).apply { addView(listContainer,MATCH_PARENT,WRAP_CONTENT) }
        deviceRoot.addView(deviceList,MATCH_PARENT,dp(64))
        idlePanel=FrameLayout(this).apply {
            background=GradientDrawable().apply { setColor(0xff0b0b0b.toInt());cornerRadius=dp(42).toFloat() }
        }
        deviceRoot.addView(idlePanel,LinearLayout.LayoutParams(MATCH_PARENT,0,1f).apply {
            topMargin=dp(if(compact) 6 else 32)
            bottomMargin=dp(if(compact) 6 else 40)
        })
        idleButtons=LinearLayout(this).apply { alpha=.35f }
        deviceRoot.addView(idleButtons,MATCH_PARENT,dp(if(compact)76 else 118))
        updateIdleControls()
        renderCandidates()
        return deviceRoot
    }

    private fun updateIdleControls(){
        val prefs=getSharedPreferences(PREFS_REMOTE,0)
        idleButtons.populateControls(false,!prefs.getBoolean("volumeKeys",false)) { _,_,_-> }
        idlePanel.removeAllViews()
        if(prefs.getInt("navigation",0)==2) {
            idlePanel.background=null
            idlePanel.addView(RemoteSurface(this).apply {
                mode=2; isEnabled=false; alpha=.35f
            },MATCH_PARENT,MATCH_PARENT)
        } else {
            idlePanel.background=GradientDrawable().apply {
                setColor(0xff0b0b0b.toInt());cornerRadius=dp(42).toFloat()
            }
        }
    }

    private fun updateHeader(){
        deviceHeader.removeAllViews()
        fun disabled(kind:String,size:Float)=RemoteIcon(this,kind,size).apply {
            background=remoteBezel();isEnabled=false;alpha=.35f
        }
        if(!expanded) deviceHeader.addView(disabled("mute",20f),dp(58),dp(58))
        val bar=FrameLayout(this).apply {
            background=remoteBezel()
            setOnClickListener {
                if(scanError!=null){ startScan();return@setOnClickListener }
                android.transition.TransitionManager.beginDelayedTransition(deviceRoot,
                    android.transition.AutoTransition().apply{duration=85})
                expanded=!expanded
                renderCandidates()
            }
        }
        val label=LinearLayout(this).apply { gravity=Gravity.CENTER }
        selector=TextView(this).apply {
            text=when {
                scanError!=null -> getString(R.string.rescan)
                candidates.isEmpty() -> getString(R.string.searching)
                else -> getString(R.string.choose_tv)
            }
            setTextColor(COLOR_TEXT)
            textSize=17f
            typeface=Typeface.DEFAULT_BOLD
        }
        label.addView(selector)
        label.addView(RemoteIcon(this,if(expanded)"up" else "right",15f).apply {
            currentColor=COLOR_SUBTEXT
        },LinearLayout.LayoutParams(dp(16),dp(22)).apply{marginStart=dp(8)})
        bar.addView(label,MATCH_PARENT,MATCH_PARENT)
        if(expanded) {
            bar.addView(RemoteIcon(this,"gear",23f).apply{
                contentDescription=getString(R.string.settings)
                setOnClickListener {
                    RemoteSettings(this@MainActivity,{updateIdleControls();ControlsService.sync(this@MainActivity)}).show(connected=false)
                }
            },FrameLayout.LayoutParams(dp(58),MATCH_PARENT,Gravity.END))
        }
        deviceHeader.addView(bar,LinearLayout.LayoutParams(0,MATCH_PARENT,1f).apply {
            if(!expanded){marginStart=dp(10);marginEnd=dp(10)}
        })
        if(!expanded) deviceHeader.addView(disabled("power",26f),dp(58),dp(58))
    }

    private fun networkHelp() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24),dp(24),dp(24),dp(16))
            background = borderedBox(COLOR_SURFACE, COLOR_BORDER, dp(24))
        }
        fun label(message: String, size: Float, bold: Boolean) {
            content.addView(TextView(this).apply {
                text = message
                textSize = size
                setTextColor(if (bold) COLOR_TEXT else COLOR_SUBTEXT)
                if (bold) typeface = Typeface.DEFAULT_BOLD
                setPadding(0, if (bold) dp(14) else dp(4), 0, 0)
            })
        }
        label(getString(R.string.tv_missing),21f,true)
        label(getString(R.string.network_needed),15f,false)
        for ((title, body) in listOf(
            getString(R.string.same_network) to getString(R.string.wifi_tip),
            getString(R.string.wake_tv) to getString(R.string.wake_tip),
            getString(R.string.router) to getString(R.string.router_tip),
            "VPN" to getString(R.string.vpn_tip)
        )) {
            label(title,16f,true)
            label(body,14f,false)
        }
        val dialog = AlertDialog.Builder(this).setView(ScrollView(this).apply {addView(content)}).create()
        content.addView(TextView(this).apply {
            text = getString(R.string.got_it)
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT)
            setOnClickListener { dialog.dismiss() }
        },MATCH_PARENT,dp(54))
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun renderCandidates() {
        val container = listContainer ?: return
        container.removeAllViews()
        if(watch) {renderWatch(container);return}
        if(showingWelcome){
            val items=candidates.values.toList()+TelevisionList(this).all().filterNot{it.name in candidates}
                .map{Candidate(it.name,it.host,it.port)}
            if(items.isEmpty()){
                container.addView(TextView(this).apply{
                    text=scanError?:getString(R.string.searching)
                    gravity=Gravity.CENTER;setTextColor(COLOR_SUBTEXT);setPadding(dp(10),dp(20),dp(10),dp(20))
                },MATCH_PARENT,WRAP_CONTENT)
            }
            for(item in items)container.addView(TextView(this).apply{
                text=item.name+if(item.name in candidates)"" else " · "+getString(R.string.saved_suffix)
                textSize=17f;setTextColor(COLOR_TEXT);gravity=Gravity.CENTER_VERTICAL
                minHeight=dp(58);setPadding(dp(18),dp(12),dp(18),dp(12))
                setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.ic_chevron,0)
                compoundDrawablePadding=dp(10)
                isFocusable=true
                setOnClickListener{openRemote(item)}
            },MATCH_PARENT,WRAP_CONTENT)
            return
        }
        updateHeader()
        deviceList.visibility=if(expanded)View.VISIBLE else View.GONE
        val slots=if(compact) 1 else 3
        deviceList.layoutParams=deviceList.layoutParams.apply {
            height=dp(when {
                candidates.isEmpty()->if(compact) 54 else 100
                else -> 8+56*minOf(slots,candidates.size)
            })
        }
        if(!expanded)return
        val saved=TelevisionList(this).all().filterNot { candidates.containsKey(it.name) }
        val items=candidates.values.toList()+saved.map{Candidate(it.name,it.host,it.port)}
        if(items.isNotEmpty()){
            selector?.text=getString(R.string.choose_tv)
            deviceList.layoutParams=deviceList.layoutParams.apply {height=dp(8+56*minOf(slots,items.size))}
        }
        if(items.isEmpty()){
            container.addView(TextView(this).apply {
                text=scanError ?: getString(R.string.not_found)
                setTextColor(COLOR_SUBTEXT)
                gravity=Gravity.CENTER
                setOnClickListener { networkHelp() }
            },MATCH_PARENT,dp(54))
            return
        }
        container.setPadding(0,dp(8),0,0)
        for (item in items) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pressableBox(0, COLOR_SURFACE_PRESSED, 0, dp(16))
                setPadding(dp(52),0,dp(12),0)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT,dp(56))
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(getString(R.string.forget_title))
                        .setMessage(getString(R.string.forget_help))
                        .setNegativeButton(getString(R.string.cancel), null)
                        .setPositiveButton(getString(R.string.forget)) { _, _ ->
                            val ok = TelevisionList(applicationContext).forget(item.name)
                            if (ok) {
                                val prefs = getSharedPreferences(PREFS_REMOTE, 0)
                                if (prefs.getString(KEY_LAST, null) == item.name) {
                                    prefs.edit().remove(KEY_LAST).apply()
                                }
                            }
                            renderCandidates()
                            Toast.makeText(
                                this@MainActivity,
                                if (ok) getString(R.string.forgotten) else getString(R.string.forget_failed),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .show()
                    true
                }
                setOnClickListener {
                    openRemote(item)
                }
            }

            row.addView(
                RemoteIcon(this,"tv",22f).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                        marginEnd = dp(12)
                    }
                }
            )

            row.addView(
                TextView(this).apply {
                    text = item.name + if(candidates.containsKey(item.name)) "" else " · "+getString(R.string.saved_suffix)
                    setTextColor(COLOR_TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                }
            )

            container.addView(row)
        }
    }

    @Suppress("DEPRECATION")
    private fun applySafeInsets(view: View, horizontalDp: Int, topDp: Int, bottomDp: Int) {
        val h = dp(horizontalDp)
        val t = dp(topDp)
        val b = dp(bottomDp)
        view.setPadding(h, t, h, b)
        view.setOnApplyWindowInsetsListener { v, insets ->
            val leftInset: Int
            val topInset: Int
            val rightInset: Int
            val bottomInset: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                leftInset = bars.left
                topInset = bars.top
                rightInset = bars.right
                bottomInset = bars.bottom
            } else {
                leftInset = insets.systemWindowInsetLeft
                topInset = insets.systemWindowInsetTop
                rightInset = insets.systemWindowInsetRight
                bottomInset = insets.systemWindowInsetBottom
            }
            v.setPadding(h + leftInset, t + (if(compact)topInset else maxOf(dp(48),topInset)), h + rightInset, b + bottomInset)
            insets
        }
    }

    private fun borderedBox(fill: Int, stroke: Int, radiusPx: Int) = GradientDrawable().apply {
        setColor(fill)
        setStroke(dp(1), stroke)
        cornerRadius = radiusPx.toFloat()
    }

    private fun pressableBox(normal: Int, pressed: Int, stroke: Int, radiusPx: Int) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), borderedBox(pressed, stroke, radiusPx))
        addState(intArrayOf(), borderedBox(normal, stroke, radiusPx))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val SETUP_REQUEST=42
        const val SERVICE_TYPE = "_companion-link._tcp."
        const val SERVICE_TYPE_PREFIX = "_companion-link._tcp"
        const val PREFS_REMOTE = "remote"
        const val KEY_LAST = "last"
        const val EXTRA_CHOOSE = "choose"

        const val COLOR_BG = 0xFF000000.toInt()
        const val COLOR_SURFACE = 0xFF121212.toInt()
        const val COLOR_SURFACE_PRESSED = 0xFF1E1E22.toInt()
        const val COLOR_BORDER = 0xFF26262A.toInt()
        const val COLOR_PILL_BORDER = 0xFF34343A.toInt()
        const val COLOR_TEXT = 0xFFFFFFFF.toInt()
        const val COLOR_ICON = 0xFFE5E5EA.toInt()
        const val COLOR_SUBTEXT = 0xFF8E8E93.toInt()
        const val COLOR_MUTED = 0xFF48484A.toInt()
    }
}
