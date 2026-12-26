package com.tapremote.android

import kotlin.math.roundToInt
import android.animation.ValueAnimator
import android.app.Activity
import android.widget.FrameLayout
import android.graphics.Color
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.RejectedExecutionException

class RemoteActivity:LocalizedActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val workerExecutor = RemoteRuntime.worker

    private lateinit var transport: CompanionTransport
    private var controller: SingleAppleTvRemoteController? = null
    private lateinit var endpoint: AppleTvEndpoint

    private var uiState: ConnectionState = ConnectionState.Disconnected()
    private var shouldAutoConnectOnStart = true
    private var manualDisconnect = false
    private var pairingCancelled = false
    private var lastErrorMessage: String? = null
    private var isTornDown = false

    private val uiPressedKeys = linkedSetOf<RemoteKey>()
    private val presses=linkedMapOf<RemoteKey,PressFeedback>()
    private val keyViews = linkedMapOf<RemoteKey, RemoteIcon>()

    private lateinit var deviceGlyph: View
    private lateinit var connectingSpinner: android.widget.ProgressBar
    private var spinning=false
    private var pinDialog: AlertDialog? = null
    private var pinInputView: EditText? = null
    private var pinErrorView: TextView? = null
    private var isSubmittingPin = false

    private var setupStep=0
    private var setupFinished=false
    private var setupRing=false
    private var setupSide=false
    private lateinit var setupLayer:FrameLayout

    private var foreground = false
    private val stateListener: (ConnectionState) -> Unit = { nextState ->
        mainHandler.post {
            if (foreground && !isTornDown && !isFinishing && !isDestroyed) {
                renderConnectionState(nextState)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.drawDarkPage()

        val parsed = parseEndpointFromIntent(intent)
        if (parsed == null) {
            Toast.makeText(this, getString(R.string.invalid_device), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        endpoint = parsed
        SleepTimer.checkDevice(this,endpoint)

        transport = CompanionTransport(applicationContext)
        transport.textFocus = { focused ->
            onScreen { if (focused && setupStep==0) keyboard() else typing?.dismiss() }
        }
        val remoteController = SingleAppleTvRemoteController(
            endpoint = endpoint,
            transport = transport,
        )
        remoteController.addStateListener(stateListener)
        controller = remoteController

        val remote=buildContentView()
        setupStep=savedInstanceState?.getInt("setupStep")?:if(intent.getBooleanExtra(Welcome.EXTRA,false))2 else 0
        setupFinished=savedInstanceState?.getBoolean("setupFinished")==true
        if(setupFinished)setResult(RESULT_OK)
        if(setupStep==0)setContentView(remote) else {
            setupRing=savedInstanceState?.getBoolean("ring")?:(surface.mode==2)
            setupSide=savedInstanceState?.getBoolean("side")?:prefs.getBoolean("volumeKeys",false)
            setupLayer=FrameLayout(this)
            remote.visibility=View.GONE
            setContentView(FrameLayout(this).apply{
                addView(remote,MATCH_PARENT,MATCH_PARENT)
                addView(setupLayer,MATCH_PARENT,MATCH_PARENT)
            })
        }
        renderConnectionState(ConnectionState.Connecting(endpoint))
        if(savedInstanceState?.getBoolean("touchLocked")==true && setupStep==0)quick.lock()
    }

    override fun onSaveInstanceState(out:Bundle){
        if(::quick.isInitialized)out.putBoolean("touchLocked",quick.isLocked)
        out.putInt("setupStep",setupStep)
        out.putBoolean("setupFinished",setupFinished)
        out.putBoolean("ring",setupRing)
        out.putBoolean("side",setupSide)
        super.onSaveInstanceState(out)
    }

    private fun showSetup(){
        if(setupStep==0)return
        val page=if(uiState !is ConnectionState.Connected){
            Welcome(this,2,back={finish()}).apply{
                add(RemoteIcon(this@RemoteActivity,"tv",48f),0,dp(64))
                add(label(endpoint.name,24f,Color.WHITE,true))
                add(label(if(!this@RemoteActivity.foreground)getString(R.string.connecting_busy) else connection.text.toString()))
                if(this@RemoteActivity.foreground && uiState is ConnectionState.Disconnected)action(R.string.retry,::retryConnect)
                else if(uiState is ConnectionState.AwaitingPin)action(R.string.enter_pairing,::showPinDialogIfNeeded)
            }
        }else if(setupStep==3){
            Welcome(this,3,back={finish()},skip={
                setupRing=prefs.getInt("navigation",0)==2
                setupStep=4
                showSetup()
            }).apply {
                navigation(setupRing,{setupRing=it}){setupStep=4;showSetup()}
            }
        }else if(setupStep==4){
            Welcome(this,4,back={setupStep=3;showSetup()},skip={
                setupSide=prefs.getBoolean("volumeKeys",false)
                setupStep=5;showSetup()
            }).apply{
                volume(endpoint.name,setupSide,{setupSide=it},::testVolume,::showSetup){setupStep=5;showSetup()}
            }
        }else{
            val paired=hasDetailsPairing(this,endpoint)
            Welcome(this,5,back={setupStep=4;showSetup()},skip=if(paired)null else ::finishSetup).apply{
                playbackIntro(this@RemoteActivity,endpoint,paired,::showSetup,::finishSetup)
            }
        }
        setupLayer.removeAllViews()
        setupLayer.addView(page,MATCH_PARENT,MATCH_PARENT)
        page.requestApplyInsets()
    }

    private fun testVolume(key:RemoteKey){
        if(!foreground || setupStep!=4 || uiState !is ConnectionState.Connected)return
        if(sendIr(key.irVolume()))return
        operation { check(controller?.tapKey(key) is RemoteCommandResult.Accepted) }
    }

    private fun finishSetup(){
        if(setupStep!=5 || uiState !is ConnectionState.Connected)return
        if(setupRing!=(prefs.getInt("navigation",0)==2))prefs.selectNavigation(prefs.switchTarget())
        prefs.edit().putBoolean("volumeKeys",setupSide).putBoolean("welcome_done",true).apply()
        setupStep=0
        intent.removeExtra(Welcome.EXTRA)
        setupFinished=true
        setResult(RESULT_OK)
        setupLayer.removeAllViews()
        setupLayer.visibility=View.GONE
        refreshMode()
        root.visibility=View.VISIBLE
        root.requestApplyInsets()
    }

    override fun onStart() {
        super.onStart()
        foreground = true
        updateIrIndicator()
        if(::quick.isInitialized)quick.onStart()
        if(::timeline.isInitialized)timeline.observe(true)
        if(::top.isInitialized)buildHeader()
        if(setupStep!=0 && uiState is ConnectionState.Connected)showSetup()
        if (controller != null && shouldAutoConnectOnStart) {
            startInitialConnect()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::surface.isInitialized) surface.release()
        releaseAllPressedKeysFromUi()
    }

    override fun onStop() {
        foreground = false
        if(::quick.isInitialized)quick.onStop()
        if(::timeline.isInitialized)timeline.observe(false)
        hideConnecting()
        super.onStop()
        val wasActiveOrConnecting = uiState !is ConnectionState.Disconnected
        shouldAutoConnectOnStart = wasActiveOrConnecting && !manualDisconnect && !pairingCancelled
        dismissPinDialogSafely()
        releaseAllPressedKeysFromUi()
        val activeController = controller ?: return
        runOnWorker {
            RemoteRuntime.detach(activeController)
        }
    }

    override fun dispatchTouchEvent(event:MotionEvent):Boolean {
        // Catch a second finger even when Android would split it off to a
        // sibling button or the timeline instead of delivering it to the ring.
        if(event.actionMasked==MotionEvent.ACTION_POINTER_DOWN && ::surface.isInitialized &&
            surface.mode==2 && surface.isPressed){
            surface.release()
            return true
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            if(::surface.isInitialized)surface.release()
            releaseAllPressedKeysFromUi()
        }
    }

    override fun onDestroy() {
        isTornDown = true
        if(::quick.isInitialized)quick.destroy()
        shelfMotion?.cancel()
        ordering?.dismiss()
        dismissPinDialogSafely()
        cancelAllLongPressCallbacks()
        uiPressedKeys.clear()
        mainHandler.removeCallbacksAndMessages(null)
        val activeController = controller
        controller = null
        if (activeController != null) {
            runOnWorker {
                activeController.removeStateListener(stateListener)
                transport.textFocus=null
                RemoteRuntime.detach(activeController)
            }
        }

        super.onDestroy()
    }

    private fun parseEndpointFromIntent(source: Intent?): AppleTvEndpoint? {
        if (source == null) return null
        val name = source.getStringExtra(EXTRA_NAME)?.trim().orEmpty()
        val host = source.getStringExtra(EXTRA_HOST)?.trim().orEmpty()
        val port = source.getIntExtra(EXTRA_PORT, -1)
        if (name.isEmpty() || host.isEmpty() || port !in 1..65535) {
            return null
        }
        return AppleTvEndpoint(
            deviceId = "$host:$port",
            name = name,
            host = host,
            port = port,
        )
    }

    private fun startInitialConnect() {
        val activeController = controller ?: return
        manualDisconnect = false
        pairingCancelled = false
        lastErrorMessage = null
        if(TelevisionList(this).selected()?.name != endpoint.name) ControlsService.stop(this)
        runOnWorker {
            RemoteRuntime.attach(activeController,transport,true)
            val unchanged=activeController.state is ConnectionState.Connected || activeController.state is ConnectionState.AwaitingPin
            val state=activeController.connect()
            if(unchanged) stateListener(state)
        }
    }

    private fun retryConnect() {
        val activeController = controller ?: return
        manualDisconnect = false
        pairingCancelled = false
        lastErrorMessage = null
        shouldAutoConnectOnStart = true
        runOnWorker {
            RemoteRuntime.attach(activeController,transport,true)
            activeController.reconnect()
        }
    }

    private fun disconnectByUser() {
        val activeController = controller ?: return
        ControlsService.stop(this)
        SleepTimer.cancelDevice(this,endpoint.name)
        quick.onStart()
        manualDisconnect = true
        pairingCancelled = false
        shouldAutoConnectOnStart = false
        lastErrorMessage = null
        dismissPinDialogSafely()
        releaseAllPressedKeysFromUi()
        runOnWorker {
            RemoteRuntime.forget(activeController.endpoint.name)
        }
    }

    private fun cancelPairingByUser() {
        val activeController = controller ?: return
        pairingCancelled = true
        hideConnecting()
        finish()
        manualDisconnect = false
        shouldAutoConnectOnStart = false
        lastErrorMessage = null
        dismissPinDialogSafely()
        runOnWorker {
            activeController.disconnect()
        }
    }

    private fun runOnWorker(action: () -> Unit) {
        if (workerExecutor.isShutdown) return
        try {
            workerExecutor.execute {
                try {
                    action()
                } catch (_: Throwable) {
                    mainHandler.post {
                        if (!isTornDown && !isFinishing && !isDestroyed) {
                            lastErrorMessage = getString(R.string.communication_error)
                            renderConnectionState(ConnectionState.Disconnected(DisconnectReason.PROTOCOL_ERROR))
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private val prefs by lazy { getSharedPreferences("remote",0) }
    private lateinit var timeline:PlaybackPanel
    private lateinit var modeButton:RemoteIcon
    private lateinit var surface: RemoteSurface
    private lateinit var root: LinearLayout
    private lateinit var top: LinearLayout
    private lateinit var middle: FrameLayout
    private lateinit var bottom: LinearLayout
    private lateinit var selector: LinearLayout
    private lateinit var connection: TextView
    private lateinit var quick:QuickControls
    private lateinit var tray:LinearLayout
    private lateinit var apps: AppShelf
    private var choosing=false
    private var appsVisible=false
    private var shelfProgress=0f
    private var shelfMotion:ValueAnimator?=null
    private var lastRequest=0
    private var typing: AlertDialog?=null
    private var ordering:AlertDialog?=null

    // Keep the header width and controls steady while a saved session resumes.
    private fun setSpinning(active:Boolean){
        spinning=active
        if(!::deviceGlyph.isInitialized)return
        deviceGlyph.visibility=if(active)View.INVISIBLE else View.VISIBLE
        connectingSpinner.visibility=if(active)View.VISIBLE else View.GONE
    }

    private fun hideConnecting() {
        mainHandler.removeCallbacks(showSpinner)
        mainHandler.removeCallbacks(showSlowConnection)
        setSpinning(false)
    }

    private fun waitingInForeground()=foreground && !isFinishing && !isDestroyed &&
        (uiState is ConnectionState.Connecting || uiState is ConnectionState.Reconnecting)

    private val showSpinner=Runnable {
        if(waitingInForeground())setSpinning(true)
    }
    private val showSlowConnection=Runnable {
        if(!waitingInForeground())return@Runnable
        connection.text=getString(R.string.wake_wait,endpoint.name)
        connection.visibility=View.VISIBLE
        if(setupStep!=0)showSetup()
    }

    private fun renderConnectionState(state: ConnectionState) {
        hideConnecting()
        if ((manualDisconnect || pairingCancelled) && state !is ConnectionState.Disconnected) return
        uiState=state
        val ready=state is ConnectionState.Connected
        val waiting=state is ConnectionState.Connecting || state is ConnectionState.Reconnecting
        if(!ready) {
            surface.release()
            clearLocalKeyVisualStates()
            typing?.dismiss()
            closeApps()
        }
        surface.isEnabled=ready
        modeButton.isEnabled=ready
        timeline.setControlEnabled(ready)
        bottom.alpha=if(ready || waiting) 1f else .32f
        middle.alpha=bottom.alpha
        keyViews.values.forEach { it.isEnabled=ready }
        connection.visibility=if(ready || waiting) View.GONE else View.VISIBLE
        when(state) {
            is ConnectionState.Connected -> {
                pairingCancelled=false;manualDisconnect=false;lastErrorMessage=null
                dismissPinDialogSafely()
                TelevisionList(this).remember(endpoint)
                quick.onStart()
                if(setupStep==2)setupStep=3
                RemoteWidget.refresh(this)
                ControlsService.sync(this)
            }
            is ConnectionState.AwaitingPin -> {
                connection.text=getString(R.string.enter_code)
                connection.setOnClickListener { showPinDialogIfNeeded() }
                showPinDialogIfNeeded()
            }
            is ConnectionState.Disconnected -> {
                dismissPinDialogSafely()
                if(state.reason==DisconnectReason.USER_REQUESTED || state.reason==DisconnectReason.PAIRING_REJECTED){
                    SleepTimer.cancelDevice(this,endpoint.name)
                    quick.onStart()
                }
                connection.text=resolveDisconnectedMessage(state.reason)+" · "+getString(R.string.retry_suffix)
                connection.setOnClickListener { retryConnect() }
            }
            else -> {
                dismissPinDialogSafely()
                connection.text=getString(R.string.connecting_busy)
                connection.setOnClickListener(null)
                if(foreground){
                    mainHandler.postDelayed(showSpinner,1000L)
                    mainHandler.postDelayed(showSlowConnection,5000L)
                }
            }
        }
        showSetup()
    }

    private fun chooseTv() {
        startActivity(Intent(this, MainActivity::class.java).putExtra("choose",true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    private fun icon(type:String, label:String, size:Float, circle:Boolean=true) =
        RemoteIcon(this,type,size).apply {
            contentDescription=label
            if(circle) background=pressableBox(COLOR_BUTTON,COLOR_BUTTON_PRESSED,COLOR_BORDER,dp(80))
        }

    private fun row()=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
    private fun weighted()=LinearLayout.LayoutParams(0,MATCH_PARENT,1f)
    private val compact get() = resources.configuration.screenHeightDp < 510
    private val twoColumns get()=compact && resources.configuration.screenWidthDp>=550
    private fun buildContentView(): LinearLayout {
        root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
        }
        root.padForSystemBars(dp(if(twoColumns)8 else 16),dp(if(compact)4 else 14),
            dp(if(compact)4 else 8),minTop=if(compact)0 else dp(48))
        val controls=if(twoColumns)LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER_VERTICAL
        } else root
        top=row().apply {setPadding(dp(4),0,dp(4),0)}
        controls.addView(top,MATCH_PARENT,dp(58))
        selector=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;visibility=View.GONE }
        controls.addView(object:ScrollView(this) {
            override fun onMeasure(w:Int,h:Int){
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(dp(if(compact)96 else 210),View.MeasureSpec.AT_MOST))
            }
        }.apply {addView(selector,MATCH_PARENT,WRAP_CONTENT)},MATCH_PARENT,WRAP_CONTENT)
        buildHeader()
        connection=textView(getString(R.string.connecting_busy),14f,COLOR_SUBTEXT,false).apply {
            gravity=Gravity.CENTER
            setPadding(0,dp(12),0,0)
        }
        controls.addView(connection,MATCH_PARENT,WRAP_CONTENT)
        surface=RemoteSurface(this)
        timeline=PlaybackPanel(this,endpoint,surface,
            controlsHeld={uiPressedKeys.isNotEmpty() || surface.isPressed},
            onState={caps->
                keyViews[RemoteKey.PLAY_PAUSE]?.renderPlayback(caps.playing)
                for(i in 0..1)middle.findViewWithTag<View>("skip$i")?.apply{
                    isEnabled=caps.canSkip(i==1)
                    alpha=if(isEnabled)1f else .4f
                }
            },
            play={operation{controller?.tapKey(RemoteKey.PLAY_PAUSE)}},
            skip={seconds->operation{transport.skip(seconds.toDouble())}},
            change={next,item->
                val valid=WidgetPlayback.itemGuard(endpoint,item,next)
                operation { if(valid())transport.changeItem(next) }
            })
        controls.addView(timeline,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{
            topMargin=dp(if(compact)4 else 12)
        })
        middle=object:FrameLayout(this){
            override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
                super.onSizeChanged(w,h,oldw,oldh)
                // In very short split windows leave the handle and skip buttons clear.
                val room=if(h>=dp(116))View.VISIBLE else View.INVISIBLE
                modeButton.visibility=room
                surface.visibility=room
                if(room==View.INVISIBLE && surface.isPressed)surface.release()
            }
        }
        apps=AppShelf(this)
        quick=QuickControls(this,endpoint,::refreshMode,::settings,::keyboard){
            surface.release()
            releaseAllPressedKeysFromUi()
            typing?.dismiss()
            closeApps()
        }
        tray=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            visibility=View.GONE
            addView(quick.strip,MATCH_PARENT,dp(44))
            addView(apps,MATCH_PARENT,0)
        }
        val panel=object:FrameLayout(this) {
            override fun onMeasure(w:Int,h:Int) {
                val height=View.MeasureSpec.getSize(h)
                // Prefer one scrollable row over shrinking the direction ring
                // to a tiny target when playback details use the upper area.
                val maxGrid=(height-dp(44)-dp(165)).coerceAtLeast(dp(58))
                val grid=if(tray.visibility==VISIBLE)apps.fit(View.MeasureSpec.getSize(w),maxGrid) else 0
                val full=if(tray.visibility==VISIBLE)minOf(height,dp(44)+grid) else 0
                // Measure the cards at their final size throughout the reveal.
                val revealed=(full*shelfProgress).roundToInt()
                middle.layoutParams.height=height-revealed
                apps.layoutParams.height=grid
                tray.layoutParams.height=full
                tray.translationY=(full-revealed).toFloat()
                super.onMeasure(w,h)
            }
        }.apply {
            addView(middle,MATCH_PARENT,MATCH_PARENT)
            addView(tray,FrameLayout.LayoutParams(MATCH_PARENT,0,Gravity.BOTTOM))
        }
        if(twoColumns){
            root.orientation=LinearLayout.HORIZONTAL
            root.addView(panel,LinearLayout.LayoutParams(0,MATCH_PARENT,1f).apply{marginEnd=dp(12)})
            root.addView(ScrollView(this).apply{
                isFillViewport=true
                addView(controls,MATCH_PARENT,WRAP_CONTENT)
            },LinearLayout.LayoutParams(0,MATCH_PARENT,1.2f))
        }else root.addView(panel,LinearLayout.LayoutParams(MATCH_PARENT,0,1f).apply {
            topMargin=dp(if(compact) 4 else 10);bottomMargin=dp(if(compact) 6 else 24)
        })
        surface.apply {
            mode=prefs.getInt("navigation",0)
            tap={ key-> runOnWorker { controller?.tapKey(key) } }
            hold={ key,down-> if(down) onKeyTouchDown(key) else onKeyTouchUp(key) }
            glide={ phase,x,y-> operation { transport.glide(phase,x,y) } }
            drawer={ if(appsVisible) closeApps() else openApps() }
        }
        middle.addView(surface,MATCH_PARENT,MATCH_PARENT)
        quick.install(middle)
        modeButton=icon("ring","",24f,false).apply {
            currentColor=0xffe2e2e7.toInt()
            background=android.graphics.drawable.InsetDrawable(
                pressableBox(0xff363638.toInt(),0xff515155.toInt(),Color.TRANSPARENT,dp(18)),dp(6))
            setOnClickListener {
                if(surface.isPressed)return@setOnClickListener
                pulse(Pulse.LIGHT)
                prefs.selectNavigation(prefs.switchTarget())
                updateNavigation()
            }
        }
        middle.addView(modeButton,FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP or Gravity.RIGHT).apply {
            topMargin=dp(6);rightMargin=dp(6)
        })
        val handle=icon("up",getString(R.string.app_list),22f,false).apply {
            currentColor=COLOR_SUBTEXT
            setOnClickListener { if(appsVisible) closeApps() else openApps() }
            var origin=0f
            setOnTouchListener { v,e ->
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN -> origin=e.rawY
                    MotionEvent.ACTION_UP -> if(kotlin.math.abs(e.rawY-origin)<dp(12)) v.performClick()
                        else if(e.rawY<origin) openApps() else closeApps()
                }
                true
            }
        }
        handle.tag="handle"
        middle.addView(handle,FrameLayout.LayoutParams(dp(80),dp(60),Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM))
        for ((i,kind) in listOf("previous","next").withIndex()) {
            val delta=if(i==0) -1.0 else 1.0
            val skip=icon(kind,if(i==0) getString(R.string.back_ten) else getString(R.string.forward_ten),26f,false)
            skip.tag="skip$i"
            skip.setOnClickListener {
                if(uiState is ConnectionState.Connected){
                    skip.pulse(Pulse.LIGHT)
                    operation { transport.skip(delta*skip.seconds) }
                }
            }
            middle.addView(skip,FrameLayout.LayoutParams(dp(68),dp(62),Gravity.BOTTOM or if(i==0) Gravity.START else Gravity.END))
        }
        bottom=row()
        controls.addView(bottom,MATCH_PARENT,dp(if(compact)76 else 118))
        refreshMode()
        return root
    }

    private fun buildHeader(){
        top.removeAllViews()
        val title=row().apply {
            gravity=Gravity.CENTER
            background=pressableBox(COLOR_BUTTON,COLOR_BUTTON_PRESSED,COLOR_BORDER,dp(40))
            setOnClickListener { toggleSelector() }
            setOnLongClickListener { settings();true }
        }
        if(!choosing) {
            top.addView(icon("mute",getString(R.string.mute),20f).apply {setOnClickListener { if(!sendIr(IrKey.MUTE)) operation { transport.mute() } }},dp(58),dp(58))
        }
        if(choosing) { title.addView(View(this),dp(48),dp(1)); title.addView(View(this),weighted()) }
        deviceGlyph=icon("tv","Apple TV",19f,false)
        connectingSpinner=android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleSmall).apply{
            indeterminateTintList=android.content.res.ColorStateList.valueOf(COLOR_TEXT)
            contentDescription=getString(R.string.connecting)
        }
        title.addView(FrameLayout(this).apply{
            addView(deviceGlyph,MATCH_PARENT,MATCH_PARENT)
            addView(connectingSpinner,FrameLayout.LayoutParams(dp(17),dp(17),Gravity.CENTER))
        },dp(26),dp(30))
        setSpinning(spinning)
        title.addView(textView(endpoint.name,16f,COLOR_TEXT,true).apply {
            maxWidth=minOf(dp(if(choosing) 220 else 144), (resources.displayMetrics.widthPixels-dp(if(choosing) 195 else 221)).coerceAtLeast(dp(64)))
            maxLines=1
            setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            ellipsize=android.text.TextUtils.TruncateAt.END
            setPadding(dp(4),0,dp(4),0)
            gravity=Gravity.CENTER
            tooltipText=endpoint.name
        },WRAP_CONTENT,dp(48))
        title.addView(icon(if(choosing)"up" else "right",getString(R.string.switch_device),14f,false).apply{currentColor=COLOR_SUBTEXT},dp(16),dp(24))
        top.addView(title,weighted().apply { if(!choosing){marginStart=dp(10);marginEnd=dp(10)} })
        if(choosing) {
            title.addView(View(this),weighted())
            title.addView(icon("gear",getString(R.string.settings),24f,false).apply {setOnClickListener {settings()}},dp(48),dp(48))
        } else {
            val powerHint=if(IrDevice.power(this,endpoint.name) && IrDevice.available(this))
                getString(R.string.ir_power) else getString(R.string.wake_sleep)
            top.addView(icon("power",powerHint,26f).apply {
                setOnClickListener { if(!sendIr(IrKey.POWER)) operation { transport.wakeTv() } }
                setOnLongClickListener { operation { transport.sleepTv() }; true }
            },dp(58),dp(58))
        }
    }

    private fun toggleSelector() {
        choosing=!choosing
        android.transition.TransitionManager.beginDelayedTransition(root,android.transition.AutoTransition().apply{duration=90})
        buildHeader()
        selector.removeAllViews()
        selector.visibility=if(choosing) View.VISIBLE else View.GONE
        if(!choosing)return
        val current=row().apply {setOnClickListener {toggleSelector()}}
        current.addView(icon("check",getString(R.string.selected),19f,false),dp(38),dp(52))
        current.addView(icon("tv",getString(R.string.current_device),22f,false).apply{currentColor=0xffffbc00.toInt()},dp(32),dp(52))
        current.addView(textView(endpoint.name,16f,COLOR_TEXT,true))
        selector.addView(current,MATCH_PARENT,dp(52))
        TelevisionList(this).all().filter { it.name != endpoint.name }.forEach { saved ->
            selector.addView(row().apply {
                setPadding(dp(38),0,dp(12),0)
                addView(icon("tv","Apple TV",22f,false),dp(32),dp(48))
                addView(textView(saved.name,16f,COLOR_TEXT,false))
                setOnClickListener {
                    releaseAllPressedKeysFromUi()
                    startActivity(createIntent(this@RemoteActivity,saved.name,saved.host,saved.port))
                    finish()
                }
            },MATCH_PARENT,dp(48))
        }
        selector.addView(textView(getString(R.string.change_tv),16f,COLOR_TEXT,false).apply{
            setPadding(dp(70),0,0,0);gravity=Gravity.CENTER_VERTICAL
            setOnClickListener {chooseTv()}
        },MATCH_PARENT,dp(48))
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val key=volumeKey(keyCode) ?: return super.onKeyDown(keyCode,event)
        if(event.repeatCount==0) onKeyTouchDown(key)
        return true
    }
    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val key=volumeKey(keyCode) ?: return super.onKeyUp(keyCode,event)
        onKeyTouchUp(key)
        return true
    }
    private fun volumeKey(code:Int): RemoteKey? {
        val side=when(setupStep){0->prefs.getBoolean("volumeKeys",false);4->setupSide;else->false}
        if(uiState !is ConnectionState.Connected || !side)return null
        return when(code) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP->RemoteKey.VOLUME_UP
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN->RemoteKey.VOLUME_DOWN
            else -> null
        }
    }
    private fun settings(){
        if(choosing) toggleSelector()
        RemoteSettings(this,{refreshMode();ControlsService.sync(this)}).show(::keyboard,::volumeDialog,::chooseTv,::disconnectByUser,tvName=endpoint.name,manualOrder=::manualOrder)
    }

    private fun manualOrder(){
        if(uiState !is ConnectionState.Connected)return
        closeApps()
        val loading=AlertDialog.Builder(this).setMessage(getString(R.string.loading_apps)).setNegativeButton(getString(R.string.cancel),null).show()
        ordering=loading
        loading.setOnDismissListener{if(ordering===loading)ordering=null}
        runOnWorker{
            val list=runCatching{transport.applications()}.getOrNull()
            mainHandler.post{
                if(isFinishing || isDestroyed || !loading.isShowing)return@post
                loading.dismiss()
                if(!foreground)return@post
                if(list.isNullOrEmpty())Toast.makeText(this,getString(R.string.apps_error),Toast.LENGTH_LONG).show()
                else startActivity(Intent(this,ManualOrderActivity::class.java)
                    .putExtra("tv",endpoint.name)
                    .putExtra("ids",list.map{it.first}.toTypedArray())
                    .putExtra("names",list.map{it.second}.toTypedArray()))
            }
        }
    }

    private fun volumeDialog(){
        val previous=keyViews.toMap()
        val controls=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            background=borderedBox(COLOR_BUTTON,COLOR_BORDER,dp(27))
        }
        listOf("high","low").forEachIndexed { j,kind ->
            val button=icon(kind,if(j==0)getString(R.string.louder) else getString(R.string.quieter),24f,false)
            bindRemoteKey(button,if(j==0)RemoteKey.VOLUME_UP else RemoteKey.VOLUME_DOWN,kind)
            controls.addView(button,dp(54),dp(59))
        }
        updateIrIndicator()
        android.app.Dialog(this).apply {
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            setContentView(controls)
            window?.apply {setGravity(Gravity.END or Gravity.CENTER_VERTICAL);setBackgroundDrawableResource(android.R.color.transparent)}
            setOnDismissListener {
                releaseAllPressedKeysFromUi()
                keyViews.clear()
                keyViews.putAll(previous)
                updateIrIndicator()
            }
            show()
        }
    }

    private fun refreshMode() {
        quick.onStart()
        if(appsVisible) apps.refreshPreferences()
        if(appsVisible && !prefs.getBoolean("appLauncher",true)){closeApps();return}
        surface.release()
        releaseAllPressedKeysFromUi()
        keyViews.clear()
        presses.clear()
        bottom.populateControls(true,!prefs.getBoolean("volumeKeys",false),bind=::bindRemoteKey)
        updateIrIndicator()
        keyViews.values.forEach {it.isEnabled=uiState is ConnectionState.Connected}
        updateNavigation()
        surface.step=listOf(48,32,20)[prefs.getInt("speed",1)]
        root.keepScreenOn=prefs.getBoolean("awake",false)
        surface.isHapticFeedbackEnabled=prefs.getBoolean("haptic",true)
        keyViews.values.forEach {it.isHapticFeedbackEnabled=surface.isHapticFeedbackEnabled}
        for(i in 0..1) {
            val button=middle.findViewWithTag<RemoteIcon>("skip$i")
            val seconds=prefs.getInt(button.kind,10)
            button.seconds=seconds
            button.contentDescription=(if(i==0)getString(R.string.skip_back) else getString(R.string.skip_forward))+" "+getString(R.string.seconds_suffix, seconds)
            button.invalidate()
        }
        timeline.refresh()
        middle.findViewWithTag<View>("handle").visibility=if(prefs.getBoolean("appLauncher",true)) View.VISIBLE else View.GONE
    }

    private fun updateNavigation(){
        surface.mode=prefs.getInt("navigation",0)
        val labels=intArrayOf(R.string.swipe_pad,R.string.continuous_pad,R.string.ring_pad)
        surface.contentDescription=getString(if(surface.mode==2)R.string.ring_hint else labels[surface.mode])
        val target=prefs.switchTarget()
        modeButton.kind=if(target==2)"ring" else "pad"
        modeButton.contentDescription=getString(labels[target])
        modeButton.tooltipText=modeButton.contentDescription

    }

    private fun animateShelf(open:Boolean){
        shelfMotion?.cancel()
        val target=if(open)1f else 0f
        val handle=middle.findViewWithTag<View>("handle")
        shelfMotion=ValueAnimator.ofFloat(shelfProgress,target).apply{
            duration=((if(open)320 else 260)*kotlin.math.abs(target-shelfProgress)).toLong()
            interpolator=android.view.animation.PathInterpolator(.22f,0f,.2f,1f)
            addUpdateListener{
                shelfProgress=it.animatedValue as Float
                tray.alpha=shelfProgress
                handle.rotation=180f*shelfProgress
                middle.requestLayout()
                if(!open && shelfProgress==0f){
                    apps.clearShelf()
                    tray.visibility=View.GONE
                    timeline.foldedForApps=false
                }
            }
            start()
        }
    }

    private fun closeApps(){
        if(!appsVisible) return
        lastRequest++
        appsVisible=false
        quick.setOpen(false)
        surface.expanded=false
        animateShelf(false)
    }

    private fun openApps(){
        if(uiState !is ConnectionState.Connected || appsVisible || !prefs.getBoolean("appLauncher",true)) return
        appsVisible=true
        if(!twoColumns && root.height>0 && root.height<dp(700))timeline.foldedForApps=true
        quick.setOpen(true)
        val id=++lastRequest
        surface.expanded=true
        val loading=textView(getString(R.string.loading_grid),16f,COLOR_SUBTEXT,false).apply {gravity=Gravity.CENTER}
        // Quick controls work while the TV app list is still loading.
        tray.visibility=View.VISIBLE
        apps.visibility=View.VISIBLE
        apps.removeAllViews()
        apps.addView(loading,MATCH_PARENT,MATCH_PARENT)
        animateShelf(true)
        runOnWorker {
            val entries=try {transport.applications()} catch (_:Exception){null}
            onScreen {
                if(id!=lastRequest)return@onScreen
                if(entries.isNullOrEmpty()){
                    loading.text=if(entries==null)getString(R.string.retry_apps) else getString(R.string.no_apps)
                    loading.setOnClickListener {closeApps();openApps()}
                    return@onScreen
                }
                val wasLoading=loading.parent!=null
                apps.show(entries,endpoint.name){ appId ->
                    if(!appsVisible || id!=lastRequest)return@show
                    operation {transport.launch(appId){options.recordLaunch(endpoint.name,it)}}
                    closeApps()
                }
                if(wasLoading)apps.getChildAt(0)?.apply{
                    alpha=0f
                    animate().alpha(1f).setDuration(160).start()
                }
            }
        }
    }

    private fun keyboard(){
        if(typing!=null || uiState !is ConnectionState.Connected || quick.isLocked)return
        val bar=row().apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
        val entry=EditText(this).apply {
            hint=getString(R.string.type_tv)
            setTextColor(Color.WHITE);setHintTextColor(COLOR_SUBTEXT)
            isSingleLine=true;isSaveEnabled=false;setTextSize(16f)
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            background=borderedBox(0xff1d1d20.toInt(),COLOR_BORDER,dp(32))
            setPadding(dp(16),0,dp(50),0)
        }
        bar.addView(FrameLayout(this).apply{
            addView(entry,MATCH_PARENT,MATCH_PARENT)
            addView(icon("close",getString(R.string.clear),18f,false).apply{setOnClickListener {entry.text.clear()}},
                FrameLayout.LayoutParams(dp(48),MATCH_PARENT,Gravity.END))
        },LinearLayout.LayoutParams(0,dp(52),1f).apply{marginEnd=dp(10)})
        val dialog=AlertDialog.Builder(this).setView(bar).create()
        typing=dialog
        bar.addView(icon("down",getString(R.string.close_keyboard),20f).apply {setOnClickListener{dialog.dismiss()}},dp(52),dp(52))
        entry.setOnEditorActionListener {_,_,_->
            val value=entry.text.toString()
            if(value.isNotEmpty()) operation(getString(R.string.select_field)) {transport.type(value)}
            dialog.dismiss();true
        }
        dialog.setOnDismissListener { entry.text.clear();typing=null }
        dialog.window?.apply{
            setGravity(Gravity.BOTTOM)
            setBackgroundDrawableResource(android.R.color.transparent)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        dialog.show()
        dialog.window?.setLayout(MATCH_PARENT,WRAP_CONTENT)
        entry.requestFocus()
    }

    override fun onBackPressed(){
        when {
            setupStep in 4..5 && uiState is ConnectionState.Connected->{setupStep--;showSetup()}
            appsVisible -> closeApps()
            choosing -> toggleSelector()
            else -> super.onBackPressed()
        }
    }

    private fun onScreen(action: () -> Unit) = mainHandler.post {
        if (foreground && !isFinishing && !isDestroyed && uiState is ConnectionState.Connected) action()
    }

    private fun operation(error: String = getString(R.string.no_response), action: () -> Unit) {
        if (uiState !is ConnectionState.Connected) return
        runOnWorker {
            try { action() } catch (_: Exception) {
                onScreen { Toast.makeText(this, error, Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun resolveDisconnectedMessage(reason: DisconnectReason?): String {
        lastErrorMessage?.let { return it }
        if (pairingCancelled) {
            return getString(R.string.pairing_cancelled)
        }
        return when (reason) {
            DisconnectReason.USER_REQUESTED -> getString(R.string.disconnected)
            DisconnectReason.CONNECTION_LOST -> getString(R.string.connection_lost)
            DisconnectReason.PAIRING_REJECTED -> getString(R.string.pairing_failed)
            DisconnectReason.PROTOCOL_ERROR -> getString(R.string.protocol_error)
            null -> getString(R.string.offline)
        }
    }

    private fun showPinDialogIfNeeded() {
        if (isTornDown || isFinishing || isDestroyed) return
        val existing = pinDialog
        if (existing != null && existing.isShowing) {
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = borderedBox(COLOR_SURFACE, COLOR_BORDER, dp(16))
            setPadding(dp(24), dp(24), dp(24), dp(18))
            gravity=Gravity.CENTER_HORIZONTAL
        }

        container.addView(textView(getString(R.string.enter_pairing), 21f, COLOR_TEXT, true).apply{gravity=Gravity.CENTER})
        container.addView(
            textView(getString(R.string.pin_prompt, endpoint.name), 13f, COLOR_SUBTEXT, false).apply {
                gravity=Gravity.CENTER;setPadding(0, dp(8), 0, dp(24))
            }
        )

        val input = EditText(this).apply {
            hint = "0000"
            setHintTextColor(COLOR_HINT)
            setTextColor(COLOR_TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.35f
            gravity = Gravity.CENTER
            isSingleLine = true
            isSaveEnabled = false
            isLongClickable = false
            setTextIsSelectable(false)
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            textDirection=View.TEXT_DIRECTION_LTR
            keyListener = DigitsKeyListener.getInstance("0123456789٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹")
            filters = arrayOf(InputFilter.LengthFilter(PIN_LENGTH))
            imeOptions = EditorInfo.IME_ACTION_DONE or
                EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            background = borderedBox(COLOR_BG, COLOR_BORDER, dp(12))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }
        val cells = row().apply { gravity=Gravity.CENTER;layoutDirection=View.LAYOUT_DIRECTION_LTR }
        val digits = List(4) { index ->
            textView("", 30f, COLOR_TEXT, true).apply {
                gravity=Gravity.CENTER
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                background=borderedBox(COLOR_BG,if(index==0) COLOR_TEXT else COLOR_BORDER,dp(12))
                cells.addView(this,LinearLayout.LayoutParams(dp(56),dp(72)).apply {
                    if(index>0) marginStart=dp(12)
                })
            }
        }
        input.alpha=.01f
        input.contentDescription=getString(R.string.pin_label)
        input.isCursorVisible=false
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
            override fun afterTextChanged(value:android.text.Editable) {
                digits.forEachIndexed { index, cell ->
                    cell.text=value.getOrNull(index)?.toString().orEmpty()
                    cell.background=borderedBox(COLOR_BG,if(index==value.length) COLOR_TEXT else COLOR_BORDER,dp(12))
                }
                if(value.length==4) input.post { if(pinInputView===input && input.length()==4) submitPinFromDialog() }
            }
        })
        container.addView(FrameLayout(this).apply {
            addView(cells,MATCH_PARENT,dp(72))
            addView(input,MATCH_PARENT,dp(72))
        },MATCH_PARENT,dp(72))
        container.addView(textView(getString(R.string.no_pin),13f,COLOR_SUBTEXT,false).apply{
            gravity=Gravity.CENTER;setPadding(0,dp(16),0,0)
        })

        val errorLabel = textView("", 12f, COLOR_ERROR, false).apply {
            visibility = View.GONE
            setPadding(0, dp(10), 0, 0)
        }
        container.addView(errorLabel)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(18), 0, 0)
        }

        val cancelButton = Button(this).apply {
            text = getString(R.string.cancel)
            isAllCaps = false
            setTextColor(COLOR_SUBTEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = pressableBox(COLOR_BUTTON, COLOR_BUTTON_PRESSED, COLOR_BORDER, dp(10))
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(18), dp(10), dp(18), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
            setOnClickListener { cancelPairingByUser() }
        }

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitPinFromDialog()
                true
            } else {
                false
            }
        }

        buttonRow.addView(cancelButton)
        container.addView(buttonRow)

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setCancelable(false)
            .create()

        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                cancelPairingByUser()
                true
            } else {
                false
            }
        }

        dialog.window?.apply {
            setBackgroundDrawable(GradientDrawable().apply { setColor(0x00000000) })
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        }

        pinDialog = dialog
        pinInputView = input
        pinErrorView = errorLabel
        isSubmittingPin = false

        dialog.show()
        input.requestFocus()
    }

    private fun submitPinFromDialog() {
        if (isSubmittingPin) return
        val input = pinInputView ?: return
        val errorView = pinErrorView ?: return
        val activeController = controller ?: return
        val editable = input.text

        if (editable.length != PIN_LENGTH) {
            errorView.text = getString(R.string.incomplete_pin)
            errorView.visibility = View.VISIBLE
            return
        }

        val pinChars = CharArray(PIN_LENGTH)
        editable.getChars(0, PIN_LENGTH, pinChars, 0)
        editable.clear()

        for (i in pinChars.indices) {
            val digit=pinChars[i].digitToIntOrNull()
            if (digit==null) {
                pinChars.fill('\u0000')
                errorView.text = getString(R.string.digits_only)
                errorView.visibility = View.VISIBLE
                return
            }
            pinChars[i]='0'+digit
        }

        isSubmittingPin = true
        errorView.visibility = View.GONE
        input.isEnabled = false
        errorView.setTextColor(COLOR_SUBTEXT); errorView.text=getString(R.string.pairing); errorView.visibility=View.VISIBLE

        if (workerExecutor.isShutdown) {
            pinChars.fill('\u0000')
            return
        }

        try {
            workerExecutor.execute {
                val result = try {
                    activeController.submitPin(pinChars)
                } catch (_: Throwable) {
                    null
                } finally {
                    pinChars.fill('\u0000')
                }

                mainHandler.post {
                    if (isTornDown || isFinishing || isDestroyed) return@post
                    isSubmittingPin = false
                    when (result) {
                        PinSubmitResult.Verified -> {
                            dismissPinDialogSafely()
                        }

                        PinSubmitResult.Rejected -> {
                            if (uiState is ConnectionState.AwaitingPin) {
                                restorePinDialogInput(getString(R.string.wrong_pin))
                            } else {
                                dismissPinDialogSafely()
                            }
                        }

                        PinSubmitResult.InvalidFormat -> {
                            restorePinDialogInput(getString(R.string.pin_required))
                        }

                        PinSubmitResult.InvalidState -> {
                            dismissPinDialogSafely()
                        }

                        null -> {
                            lastErrorMessage = getString(R.string.pin_error)
                            dismissPinDialogSafely()
                            renderConnectionState(ConnectionState.Disconnected(DisconnectReason.PROTOCOL_ERROR))
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            pinChars.fill('\u0000')
            isSubmittingPin = false
        }
    }

    private fun restorePinDialogInput(errorMessage: String) {
        val input = pinInputView ?: return
        input.text?.clear()
        input.isEnabled = true
        pinErrorView?.apply {
            text = errorMessage
            visibility = View.VISIBLE
        }
        input.requestFocus()
    }

    private fun dismissPinDialogSafely() {
        isSubmittingPin = false
        pinInputView?.text?.clear()
        val dialog = pinDialog
        pinDialog = null
        pinInputView = null
        pinErrorView = null
        if (dialog != null && dialog.isShowing) {
            try {
                dialog.dismiss()
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    private fun updateIrIndicator(){
        val button=keyViews[RemoteKey.VOLUME_UP]?:return
        button.irIndicator=IrDevice.saved(this,endpoint.name)?.keys?.any { (key,signal)->
            (key==IrKey.UP || key==IrKey.DOWN) && IrDevice.supported(this,signal)
        }==true
    }

    private fun sendIr(key:IrKey?):Boolean{
        val signal=IrDevice.boundSignal(this,endpoint.name,key?:return false) ?: return false
        val lamp=if(key==IrKey.UP || key==IrKey.DOWN)keyViews[RemoteKey.VOLUME_UP] else null
        IrDevice.send(this,signal){ok->if(ok && foreground)lamp?.flashIr()}
        return true
    }

    private val irHeld=mutableMapOf<RemoteKey,Runnable>()
    private fun holdIr(key:RemoteKey):Boolean{
        val signal=IrDevice.boundSignal(this,endpoint.name,key.irVolume()?:return false) ?: return false
        val lamp=keyViews[RemoteKey.VOLUME_UP]
        val task=object:Runnable{
            var repeating=false
            override fun run(){
                if(irHeld[key]!==this || !foreground || key !in uiPressedKeys)return
                val delay=if(repeating)85L else 350L
                IrDevice.send(this@RemoteActivity,signal,repeating){ok->
                    if(ok && foreground)lamp?.flashIr()
                    if(ok && irHeld[key]===this)mainHandler.postDelayed(this,delay)
                }
                repeating=true
            }
        }
        irHeld[key]=task
        task.run()
        return true
    }

    private fun bindRemoteKey(view: RemoteIcon, key: RemoteKey, label: String) {
        keyViews[key] = view
        view.contentDescription = label
        val feel=PressFeedback(view)
        view.isHapticFeedbackEnabled=prefs.getBoolean("haptic",true)
        view.setOnClickListener {
            if(uiState !is ConnectionState.Connected)return@setOnClickListener
            view.pulse(if(key.irVolume()==null)Pulse.PRESS else Pulse.LIGHT)
            if(!sendIr(key.irVolume()))runOnWorker { controller?.tapKey(key) }
        }
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (uiState !is ConnectionState.Connected) {
                        return@setOnTouchListener false
                    }
                    v.isPressed = true
                    presses[key]=feel
                    feel.start(key.irVolume()==null,key==RemoteKey.HOME)
                    onKeyTouchDown(key)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (key in uiPressedKeys && !isPointInsideView(v, event.x, event.y)) {
                        v.isPressed = false
                        presses.remove(key)?.finish(true)
                        onKeyTouchUp(key)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                    presses.remove(key)?.finish(event.actionMasked!=MotionEvent.ACTION_UP)
                    v.isPressed = false
                    onKeyTouchUp(key)
                    true
                }

                else -> false
            }
        }
    }

    private fun onKeyTouchDown(key:RemoteKey) {
        if (!uiPressedKeys.add(key)) {
            return
        }
        val activeController = controller ?: return
        if(!holdIr(key))runOnWorker {
            activeController.pressKey(key)
        }
    }

    private fun onKeyTouchUp(key: RemoteKey) {
        if (uiPressedKeys.remove(key)) {
            irHeld.remove(key)?.let { mainHandler.removeCallbacks(it);return }
            val activeController = controller
            if (activeController != null) {
                runOnWorker {
                    activeController.releaseKey(key)
                }
            }
        }
    }

    private fun releaseAllPressedKeysFromUi() {
        val hadPressed = uiPressedKeys.any{it !in irHeld}
        clearLocalKeyVisualStates()
        if (hadPressed) {
            val activeController = controller
            if (activeController != null) {
                runOnWorker {
                    activeController.releaseAllKeys()
                }
            }
        }
    }

    private fun clearLocalKeyVisualStates() {
        cancelAllLongPressCallbacks()
        uiPressedKeys.clear()
        for (view in keyViews.values) {
            view.isPressed = false
        }
    }

    private fun cancelAllLongPressCallbacks() {
        irHeld.values.forEach{mainHandler.removeCallbacks(it)}
        irHeld.clear()
        presses.values.forEach { it.finish(true) }
        presses.clear()
    }

    private fun isPointInsideView(view: View, x: Float, y: Float): Boolean {
        return x >= 0f && y >= 0f && x <= view.width.toFloat() && y <= view.height.toFloat()
    }

    private fun textView(text: String, sp: Float, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        if (bold) paint.isFakeBoldText = true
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

    private fun circleDrawable(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_NAME = "com.tapremote.android.extra.NAME"
        const val EXTRA_HOST = "com.tapremote.android.extra.HOST"
        const val EXTRA_PORT = "com.tapremote.android.extra.PORT"

        fun createIntent(context: Context, name: String, host: String, port: Int): Intent {
            return Intent(context, RemoteActivity::class.java).apply {
                putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PORT, port)
            }
        }

        private const val PIN_LENGTH = 4

        private const val COLOR_BG = 0xFF000000.toInt()
        private const val COLOR_SURFACE = 0xFF141414.toInt()
        private const val COLOR_BUTTON = 0xFF121212.toInt()
        private const val COLOR_BUTTON_PRESSED = 0xFF383838.toInt()
        private const val COLOR_BORDER = 0xFF424244.toInt()
        private const val COLOR_TEXT = 0xFFFFFFFF.toInt()
        private const val COLOR_SUBTEXT = 0xFF9C9CA1.toInt()
        private const val COLOR_HINT = 0xFF6E788A.toInt()
        private const val COLOR_ACCENT = 0xFF39393C.toInt()
        private const val COLOR_ACCENT_PRESSED = 0xFF4A4A4A.toInt()
        private const val COLOR_ACCENT_LIGHT = 0xFF5D98EA.toInt()
        private const val COLOR_CONNECTED = 0xFF34C77B.toInt()
        private const val COLOR_WARNING = 0xFFF2B03E.toInt()
        private const val COLOR_ERROR = 0xFFE55353.toInt()
    }
}
