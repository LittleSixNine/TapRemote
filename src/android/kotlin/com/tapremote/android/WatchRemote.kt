package com.tapremote.android

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import kotlin.math.abs

/** Standalone watch: the watch pairs with tvOS directly, never imports the phone's keys. */
class WatchRemote:LocalizedActivity() {
    private lateinit var tv:AppleTvEndpoint
    private lateinit var wire:CompanionTransport
    private lateinit var controller:SingleAppleTvRemoteController
    private val worker=RemoteRuntime.worker
    private var active=false
    private var generation=0
    private var pad:RemoteSurface?=null
    private var ready=false
    private var rotary=0f
    private var lastScroll=0L
    private var pin=CharArray(4)
    private var count=0
    private var menu=false
    private fun dp(v:Int)=px(v)
    private fun column()=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;setBackgroundColor(Color.BLACK)}
    private fun line()=LinearLayout(this).apply{gravity=Gravity.CENTER}
    private fun label(value:String,size:Float=13f)=TextView(this).apply{
        text=value;textSize=size;gravity=Gravity.CENTER;setTextColor(Color.WHITE);includeFontPadding=false
    }
    private fun button(value:String,action:()->Unit)=label(value).apply{
        background=remoteBezel(22);setOnClickListener{ action() }
        maxLines=2
        setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        setPadding(dp(5),0,dp(5),0)
    }
    private fun choose(){
        startActivity(Intent(this,MainActivity::class.java).putExtra("choose",true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val name=intent.getStringExtra(RemoteActivity.EXTRA_NAME)
        val host=intent.getStringExtra(RemoteActivity.EXTRA_HOST)
        val port=intent.getIntExtra(RemoteActivity.EXTRA_PORT,0)
        if(name.isNullOrBlank() || host.isNullOrBlank() || port !in 1..65535){finish();return}
        tv=AppleTvEndpoint(name,name,host,port)
        wire=CompanionTransport(applicationContext)
        controller=SingleAppleTvRemoteController(tv,wire)
    }
    override fun onStart(){
        super.onStart()
        if(!::controller.isInitialized)return
        active=true
        connect()
    }
    override fun onStop(){
        pad?.release()
        active=false;ready=false;generation++;wipe()
        if(::controller.isInitialized)worker.execute { controller.disconnect() }
        super.onStop()
    }
    private fun wipe(){pin.fill('\u0000');count=0}
    private fun job(work:()->Unit,done:()->Unit={}){
        val ticket=generation
        worker.execute {
            val ok=runCatching(work).isSuccess
            runOnUiThread {
                if(active && generation==ticket) {
                    if(ok) done() else errorPage()
                }
            }
        }
    }
    private fun status(text:String,retry:Boolean=false){
        val box=column().apply{gravity=Gravity.CENTER}
        box.addView(label(text),dp(151),dp(48))
        if(retry)box.addView(button(getString(R.string.retry)){connect()},dp(108),dp(40))
        box.addView(button(getString(R.string.choose_tv)){choose()},dp(108),dp(40))
        setContentView(box)
    }
    private fun errorPage(){ready=false;generation++;status(getString(R.string.watch_error),true)}
    private fun connect(){
        generation++;ready=false;status(getString(R.string.connecting_busy))
        job({controller.disconnect();controller.connect()}) {
            when(controller.state){
                is ConnectionState.Connected -> connected()
                is ConnectionState.AwaitingPin -> pinPage()
                else -> errorPage()
            }
        }
    }
    private fun pinPage(){
        wipe()
        val box=column().apply{gravity=Gravity.CENTER}
        val indicator=label(getString(R.string.watch_pin),14f)
        box.addView(indicator,MATCH_PARENT,dp(28))
        for (row in listOf("123","456","789","‹0⌫")){
            val keys=line().apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
            for(ch in row){
                val action:()->Unit={
                    when(ch){
                        '‹'->choose()
                        '⌫'->if(count>0)pin[--count]='\u0000'
                        else->if(count<4)pin[count++]=ch
                    }
                    indicator.text="●".repeat(count)+"○".repeat(4-count)
                    if(count==4){
                        val code=pin.copyOf();wipe();status(getString(R.string.pairing))
                        job({try {check(controller.submitPin(code) is PinSubmitResult.Verified)} finally {code.fill('\u0000')}}){connected()}
                    }
                }
                val key=if(ch.isDigit())button(ch.toString(),action) else
                    RemoteIcon(this,if(ch=='‹')"back" else "delete",16f).apply {
                        background=remoteBezel(22)
                        contentDescription=if(ch=='‹')getString(R.string.choose_tv) else getString(R.string.delete)
                        setOnClickListener{action()}
                    }
                keys.addView(key,LinearLayout.LayoutParams(dp(41),dp(34)).apply{setMargins(dp(1),dp(1),dp(1),dp(1))})
            }
            box.addView(keys)
        }
        setContentView(box)
    }
    private fun connected(){
        ready=true
        TelevisionList(this).remember(tv)
        controls()
    }
    private fun tap(key:RemoteKey){job({check(controller.tapKey(key) is RemoteCommandResult.Accepted)})}
    private fun controls(){
        menu=false
        val box=column().apply{gravity=Gravity.CENTER}
        val size=minOf(resources.configuration.screenWidthDp,resources.configuration.screenHeightDp)
        box.addView(line().apply {
            background=remoteBezel(22)
            setOnClickListener{optionsPage()}
            setPadding(dp(9),0,dp(7),0)
            addView(label(tv.name).apply {
                maxLines=1
                setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                ellipsize=android.text.TextUtils.TruncateAt.END
            },
                LinearLayout.LayoutParams(0,MATCH_PARENT,1f))
            addView(RemoteIcon(this@WatchRemote,"down",12f),dp(14),MATCH_PARENT)
        },dp((size*.55f).toInt()),dp(31))
        val surface=RemoteSurface(this).apply{
            mode=options.getInt("navigation",1)
            step=18
            small=true
            tap={this@WatchRemote.tap(it)}
            hold={ key,down->job({if(down)controller.pressKey(key) else controller.releaseKey(key)}) }
            glide={phase,x,y->job({wire.glide(phase,x,y)})}
            drawer={apps()}
        }
        pad=surface
        box.addView(surface,LinearLayout.LayoutParams(dp((size*.74f).toInt()),dp((size*.39f).toInt())).apply{setMargins(0,dp(4),0,dp(4))})
        val keys=line().apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
        for((icon,key) in listOf("media" to RemoteKey.PLAY_PAUSE,"back" to RemoteKey.MENU,"tv" to RemoteKey.HOME)){
            val view=RemoteIcon(this,icon,if(icon=="back")20f else 16f).apply{
                background=remoteBezel();contentDescription=getString(when(key){RemoteKey.HOME->R.string.home;RemoteKey.MENU->R.string.back;else->R.string.play_pause})
                setOnClickListener {tap(key)}
                setOnLongClickListener {
                    job({controller.pressKey(key);try{Thread.sleep(700)}finally{controller.releaseKey(key)}});true
                }
            }
            val width=if(icon=="back")44 else 38
            keys.addView(view,LinearLayout.LayoutParams(dp(width),dp(width)).apply{setMargins(dp(2),0,dp(2),0)})
        }
        box.addView(keys)
        setContentView(box)
        surface.requestFocus()
    }
    private fun listPage(title:String,items:List<Pair<String,()->Unit>>){
        menu=true
        val rows=column()
        rows.setPadding(0,dp(30),0,dp(32))
        rows.addView(label(title,15f),MATCH_PARENT,dp(35))
        for((text,action) in items) rows.addView(button(text,action),LinearLayout.LayoutParams(dp(150),dp(40)).apply{bottomMargin=dp(4)})
        rows.addView(button(getString(R.string.return_remote)){controls()},dp(132),dp(42))
        setContentView(ScrollView(this).apply {addView(rows);isVerticalScrollBarEnabled=false})
    }
    private fun optionsPage(){
        listPage(tv.name,listOf(
            getString(R.string.open_apps) to {apps()},
            getString(R.string.language) to {chooseLanguage()},
            getString(R.string.forward_ten_watch) to {job({wire.skip(10.0)})},
            getString(R.string.back_ten) to {job({wire.skip(-10.0)})},
            getString(R.string.touch) to {mode(1)},
            getString(R.string.ring_pad) to {mode(2)},
            getString(R.string.swipe) to {mode(0)},
            getString(R.string.change_tv) to {choose()}
        ))
    }
    private fun mode(value:Int){options.edit().putInt("navigation",value).apply();controls()}
    private fun apps(){
        var result=listOf<Pair<String,String>>()
        job({result=wire.applications()}){
            val frequency=options.orderMode(tv.name)==AppOrder.FREQUENCY
            val toggle=if(frequency)getString(R.string.switch_default) else getString(R.string.usage_watch)
            val rows=options.orderedApps(tv.name,result).map{(id,title)->
                title to {job({wire.launch(id){options.recordLaunch(tv.name,it)}}){controls()}}
            }
            listPage(if(rows.isEmpty())getString(R.string.empty_apps) else getString(R.string.apps),rows+(toggle to {
                options.edit().putInt(AppOrder.modeKey(tv.name),if(frequency)AppOrder.DEFAULT else AppOrder.FREQUENCY).apply()
                apps()
            }))
        }
    }
    override fun onGenericMotionEvent(event:MotionEvent):Boolean{
        if(ready && !menu && event.action==MotionEvent.ACTION_SCROLL && event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)){
            if(event.eventTime-lastScroll>300)rotary=0f
            lastScroll=event.eventTime
            rotary+=event.getAxisValue(MotionEvent.AXIS_SCROLL)
            if(abs(rotary)>=.5f){
                tap(if(rotary>0) RemoteKey.VOLUME_UP else RemoteKey.VOLUME_DOWN)
                rotary=0f
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }
    override fun onBackPressed(){if(ready && menu) controls() else super.onBackPressed()}
}
