package com.tapremote.android

import android.content.Context
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import com.jrs8205.appletvremote.protocol.companion.PlayState
import com.jrs8205.appletvremote.protocol.companion.MediaCapabilities
import kotlin.concurrent.thread
import java.util.concurrent.CompletableFuture

// All snapshots and timers belong to the main thread. Transport identity fences late events.
internal object WidgetPlayback {
    private val main=Handler(Looper.getMainLooper())
    private var owner:Any?=null
    private lateinit var app:Context
    private var target:AppleTvEndpoint?=null
    private var session:AirPlayMedia?=null
    private val retry=DetailRetry()
    private val reconnect=Runnable { retry.resume();RemoteWidget.refresh(app) }
    private val stable=Runnable { retry.reset() }
    private var failure:String?=null
    private var ready=false
    private val observers=mutableSetOf<()->Unit>()
    private val remoteObservers=mutableSetOf<()->Unit>()
    @Volatile private var published:PlaybackCapabilities?=null
    fun itemGuard(tv:AppleTvEndpoint,item:NowPlaying,next:Boolean):()->Boolean{
        val caps=capabilities(tv)
        val valid=caps.item?.sameItem(item)==true && caps.canChange(next)
        return {
            val current=published
            valid && current?.item?.sameItem(item)==true && current.canChange(next) &&
                TelevisionList(app).selected().matchesTv(tv)
        }
    }
    private fun notifyStatus(){
        published=target?.let(::capabilities)
        observers.toList().forEach { it() }
        remoteObservers.toList().forEach { it() }
    }
    fun iconLoaded(id:String){
        main.post { if(media?.appId==id)notifyStatus() }
    }
    fun observe(dialog:android.app.Dialog,refresh:()->Unit){
        observers.add(refresh)
        dialog.setOnDismissListener { observers.remove(refresh) }
        refresh()
    }
    fun status(ctx:Context,name:String):String {
        if(!ctx.getSharedPreferences("airplay",0).contains(name))return ctx.getString(R.string.detail_unpaired)
        if(target?.name!=name || !available(ctx))return ctx.getString(R.string.offline)
        failure?.let{return it}
        if(session==null)return ctx.getString(R.string.add_widget)
        if(!ready)return ctx.getString(R.string.connecting_busy)+" · "+session?.stage
        if(media?.hasDetails!=true){
            return ctx.getString(R.string.detail_wait)+session?.rejected?.let{" ($it)"}.orEmpty()
        }
        return ctx.getString(if(media?.title.isNullOrBlank())R.string.detail_partial else R.string.detail_live)
    }
    private var flags:MediaCapabilities?=null
    private var seekStatus=Availability.UNKNOWN
    fun capabilities(tv:AppleTvEndpoint):PlaybackCapabilities {
        val live=target.matchesTv(tv) && online && !sleeping
        return PlaybackCapabilities(current(tv),live,if(live)flags else null,seekStatus)
    }
    private var state=PlayState.UNKNOWN
    private var media:NowPlaying?=null
    private val hold=PlaybackHold()
    private var sleeping=false
    private val expire=Runnable { RemoteWidget.refresh(app);notifyStatus() }
    fun frozen(tv:AppleTvEndpoint):NowPlaying? =
        if(target.matchesTv(tv) && !sleeping)hold.read(tv,SystemClock.elapsedRealtime()) else null
    // Handler delays exclude deep sleep. Re-arm from elapsed time on each host refresh.
    private fun scheduleExpiry(){
        main.removeCallbacks(expire)
        val remaining=hold.until-SystemClock.elapsedRealtime()
        if(remaining>0)main.postDelayed(expire,remaining)
    }
    private fun forgetHold(){
        main.removeCallbacks(expire)
        hold.clear()
    }
    private fun freeze(){
        val tv=target?:return
        if(sleeping)return
        val now=SystemClock.elapsedRealtime()
        if(hold.begin(tv,media,now)){
            scheduleExpiry()
        }
    }
    fun expired(tv:AppleTvEndpoint?)=tv!=null && hold.expired(tv,SystemClock.elapsedRealtime())
    fun wake(ctx:Context){
        if(retry.wake())main.removeCallbacks(reconnect)
        RemoteWidget.refresh(ctx)
    }
    private var online=false
    private val tick=Runnable { RemoteWidget.refresh(app) }
    private var previewCount=0
    val previewing get()=previewCount>0 || remoteObservers.isNotEmpty()
    private var established=false

    // The AirPlay and Companion sockets are independent. Only retain a previously
    // authorized session while the user has enabled background controls.
    private fun available(ctx:Context)=online ||
        (established && RemoteRuntime.mediaOwner && ctx.options.getBoolean("media",false))

    fun current(tv:AppleTvEndpoint):NowPlaying? =
        if(target.matchesTv(tv) && ready)media else null

    fun seek(tv:AppleTvEndpoint,opened:NowPlaying,targetSeconds:Double,done:(Boolean)->Unit){
        val channel=session?:run{done(false);return}
        val selected=TelevisionList(app).selected()
        if(!selected.matchesTv(tv) || !capabilities(tv).canSeek ||
            current(tv)?.sameItem(opened)!=true){done(false);return}
        val result=SeekResult()
        if(activeSeek!=null){done(false);return}
        activeSeek=result
        val timeout=Runnable { result.complete(false) }
        main.postDelayed(timeout,5500)
        result.whenComplete { success,_->
            main.post {
                main.removeCallbacks(timeout)
                if(activeSeek===result){
                    activeSeek=null
                    val same=session===channel && online && current(tv)?.sameItem(opened)==true &&
                        TelevisionList(app).selected().matchesTv(tv)
                    if(same){
                        seekStatus=when {
                            result.unsupported->Availability.UNSUPPORTED
                            success==true->Availability.AVAILABLE
                            else->Availability.UNKNOWN
                        }
                        notifyStatus()
                    }
                    done(success==true && same)
                }
            }
        }
        RemoteRuntime.worker.execute {
            try {
                if(result.isDone)return@execute
                val latest=published
                check(TelevisionList(app).selected()==selected && latest?.item?.sameItem(opened)==true && latest.canSeek)
                channel.seek(opened,targetSeconds,result)
            }catch(_:Exception){result.complete(false)}
        }
    }
    private var activeSeek:CompletableFuture<Boolean>?=null

    fun watchRemote(ctx:Context,observer:()->Unit,enable:Boolean){
        if(enable)remoteObservers.add(observer) else remoteObservers.remove(observer)
        RemoteWidget.refresh(ctx)
        if(enable)observer()
    }

    fun preview(dialog:android.app.Dialog,ctx:Context,refresh:()->Unit){
        previewCount++
        observers.add(refresh)
        dialog.setOnDismissListener{
            observers.remove(refresh)
            previewCount--
            RemoteWidget.refresh(ctx)
        }
        RemoteWidget.refresh(ctx)
        refresh()
    }

    fun unbind(link:CompanionTransport,preserve:Boolean=false){
        link.mediaStatus=null
        link.sleepStatus=null
        main.post {
            if(owner===link){
                if(preserve && media!=null)freeze()
                owner=null;online=false;established=false
                if(!preserve){target=null;sleeping=false}
                reset(preserve)
                RemoteWidget.refresh(link.app)
            }
        }
    }
    fun reset(preserve:Boolean=false){
        if(!preserve)forgetHold()
        activeSeek?.complete(false)
        main.removeCallbacks(tick)
        main.removeCallbacks(reconnect)
        main.removeCallbacks(stable)
        session?.close();session=null;retry.reset();media=null
        ready=false;failure=null;seekStatus=Availability.UNKNOWN
        notifyStatus()
    }
    fun bind(link:CompanionTransport,tv:AppleTvEndpoint){
        val token=link
        main.post {
            val same=target.matchesTv(tv)
            if(same && media!=null)freeze()
            flags=null;owner=token;app=link.app;target=tv;online=false;established=false;state=PlayState.UNKNOWN
            sleeping=false
            reset(preserve=same)
            RemoteWidget.refresh(link.app)
        }
        link.sleepStatus={asleep->
            main.post {
                if(token!==owner || sleeping==asleep)return@post
                sleeping=asleep
                if(asleep){state=PlayState.INACTIVE;flags=null;reset()}
                RemoteWidget.refresh(link.app)
            }
        }
        link.mediaStatus={connected,capability->
            main.post {
                if(token!==owner)return@post
                online=connected
                if(connected)established=true
                else { activeSeek?.complete(false);seekStatus=Availability.UNKNOWN }
                flags=if(connected)capability else null
                state=flags?.playState?:PlayState.UNKNOWN
                if(established && !sleeping)RemoteRuntime.connectionChanged?.invoke(tv,connected)
                if(!available(link.app)){
                    if(established && media!=null)freeze()
                    reset(preserve=true)
                }
                // Command flags describe available buttons, not whether MRP still has media.
                RemoteWidget.refresh(link.app)
                notifyStatus()
            }
        }
    }
    fun restart(ctx:Context){
        reset()
        RemoteWidget.refresh(ctx)
    }
    fun snapshot(ctx:Context,tv:AppleTvEndpoint?):Pair<PlayState,NowPlaying?>{
        main.removeCallbacks(tick)
        if(tv==null || !target.matchesTv(tv)){
            forgetHold()
            if(session!=null || retry.waiting)reset()
            return PlayState.UNKNOWN to null
        }
        if(sleeping)return PlayState.INACTIVE to null
        if(hold.until!=0L)scheduleExpiry()
        val cached=hold.read(tv,SystemClock.elapsedRealtime())
        if(!available(ctx))return PlayState.UNKNOWN to cached
        if(session==null && !retry.waiting && ctx.getSharedPreferences("airplay",0).contains(tv.name)){
            val channel=AirPlayMedia(tv.host)
            session=channel
            failure=null
            notifyStatus()
            thread(name="TapRemote now playing",isDaemon=true){
                val error=try {
                    channel.use {
                        val credentials=DeviceKeys(ctx,true).load(tv.name)?:throw java.security.KeyStoreException()
                        it.listen(credentials,ready={
                            main.post {
                                if(session===channel){
                                    ready=true
                                    main.postDelayed(stable,30000)
                                    notifyStatus()
                                }
                            }
                        }){item->
                            main.post {
                                if(session===channel){
                                    // Initial client announcements can precede the first player.
                                    if(item!=null || media!=null)forgetHold()
                                    if(media?.let{item==null || !it.sameItem(item)}==true){
                                        seekStatus=Availability.UNKNOWN
                                        flags=null
                                    }
                                    media=item
                                    notifyStatus()
                                    RemoteWidget.refresh(ctx)
                                }
                            }
                        }
                    }
                    java.io.EOFException()
                }catch(e:Exception){e}
                main.post {
                    if(session!==channel)return@post
                    activeSeek?.complete(false)
                    session=null;ready=false;seekStatus=Availability.UNKNOWN;freeze();media=null
                    main.removeCallbacks(stable)
                    val cause=channel.backgroundError?:error
                    val delay=retry.failed(cause)
                    val detail=when(cause){
                        is AirResponse->"HTTP/RTSP "+cause.code
                        else->{
                            val source=cause.stackTrace.firstOrNull { it.fileName in setOf("AirPlayMedia.kt","NowPlaying.kt") }
                            cause.javaClass.simpleName+(source?.let { " "+it.fileName+"#"+it.lineNumber }?:"")
                        }
                    }
                    val ui=ctx.uiContext()
                    val reason=when {
                        delay==null->R.string.detail_auth
                        cause is java.net.SocketTimeoutException->R.string.no_response
                        cause is java.io.IOException->R.string.connection_lost
                        cause is com.jrs8205.appletvremote.protocol.crypto.AuthenticationFailedException->R.string.detail_integrity
                        else->R.string.protocol_error
                    }
                    // Only expose the protocol stage and error category, never raw messages or keys.
                    failure=ui.getString(reason)+" ("+channel.stage+" · "+detail+")"+
                        if(delay!=null)" · "+ui.getString(R.string.detail_retry,delay) else ""
                    if(delay!=null)main.postDelayed(reconnect,delay*1000L)
                    notifyStatus()
                    RemoteWidget.refresh(ctx)
                }
            }
        }
        val info=media
        if(info?.playing==true && info.position()!=null && info.position()!=info.duration)
            main.postDelayed(tick,10000)
        return state to (info?:cached)
    }
}
