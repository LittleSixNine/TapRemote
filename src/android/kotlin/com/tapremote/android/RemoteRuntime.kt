package com.tapremote.android

import android.content.Context
import android.content.pm.PackageManager
import java.util.concurrent.Executors
import org.json.JSONObject

internal val Context.watch: Boolean get() = packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)
internal val Context.options get() = getSharedPreferences("remote",Context.MODE_PRIVATE)

// The address is a hint for reconnecting. Pair verification still checks the accessory key.
internal class TelevisionList(private val context: Context) {
    private val records = context.getSharedPreferences("endpoints",Context.MODE_PRIVATE)
    private val paired = context.getSharedPreferences("paired",Context.MODE_PRIVATE)
    fun saved(name:String) = paired.contains(name)
    fun remember(tv:AppleTvEndpoint, select:Boolean=true) {
        if(!saved(tv.name)) return
        if(!context.watch && (select || context.options.getString("last",null)==tv.name))
            SleepTimer.checkDevice(context,tv)
        val value=JSONObject().put("host",tv.host).put("port",tv.port).toString()
        records.edit().putString(tv.name,value).apply()
        if(select) context.options.edit().putString("last",tv.name).apply()
    }
    fun get(name:String?):AppleTvEndpoint? {
        if(name==null || !saved(name)) return null
        val value=records.getString(name,null) ?: return null
        return runCatching {
            val data=JSONObject(value)
            AppleTvEndpoint(name,name,data.getString("host"),data.getInt("port"))
        }.getOrNull()
    }
    fun selected() = get(context.options.getString("last",null))
    fun all() = records.all.keys.sorted().mapNotNull(::get)
    fun forget(name:String):Boolean {
        if(!DeviceKeys(context,true).forget(name) || !DeviceKeys(context).forget(name)) return false
        if(!context.watch)SleepTimer.cancelDevice(context,name)
        records.edit().remove(name).apply()
        IrDevice.bind(context,name,null)
        context.options.edit().remove(AppOrder.legacyKey(name))
            .remove(AppOrder.modeKey(name)).remove(AppOrder.orderKey(name)).remove(AppOrder.hiddenKey(name))
            .remove(AppOrder.usageKey(name)).remove(AppOrder.regionKey(name)).apply()
        if(context.options.getString("last",null)==name) {
            context.options.edit().remove("last").apply()
            if(!context.watch) ControlsService.stop(context)
        }
        RemoteRuntime.worker.execute { RemoteRuntime.forget(name) }
        if(!context.watch) RemoteWidget.refresh(context)
        return true
    }
}

// Only the serial worker owns sessions. An activity and the notification never pair independently.
internal object RemoteRuntime {
    val worker=Executors.newSingleThreadExecutor()
    private var current:SingleAppleTvRemoteController?=null
    private var link:CompanionTransport?=null
    private var visible:SingleAppleTvRemoteController?=null
    @Volatile var mediaOwner=false
    var connectionChanged:((AppleTvEndpoint,Boolean)->Unit)?=null
    @Volatile var playback:((String,Boolean?)->Unit)?=null

    fun attach(controller:SingleAppleTvRemoteController, transport:CompanionTransport, foreground:Boolean){
        if(current!==controller) {
            current?.disconnect()
            current=controller
            link=transport
            if(!transport.app.watch)WidgetPlayback.bind(transport,controller.endpoint)
            transport.playback={playing->playback?.invoke(controller.endpoint.name,playing)}
        }
        if(foreground) visible=controller
    }
    fun detach(controller:SingleAppleTvRemoteController) {
        if(visible===controller) visible=null
        val lost=(controller.state as? ConnectionState.Disconnected)?.reason==DisconnectReason.CONNECTION_LOST
        if(current===controller && (!mediaOwner || (!lost && controller.state !is ConnectionState.Connected)))
            drop(preserve=lost || controller.state is ConnectionState.Connected)
    }
    fun dropIfHidden() { if(visible==null && !mediaOwner) drop() }
    fun forget(name:String) { if(current?.endpoint?.name==name) drop() }
    private fun drop(preserve:Boolean=false){
        link?.let{if(!it.app.watch)WidgetPlayback.unbind(it,preserve)}
        current?.disconnect()
        link?.playback=null
        link=null;current=null;visible=null
    }
    // Serialized with user commands. Never replay a button or initiate pairing on unlock.
    fun recover(ctx:Context,tv:AppleTvEndpoint):Boolean {
        val ctl=current?:return true
        val wire=link?:return true
        if(!mediaOwner || !ctl.endpoint.matchesTv(tv) || !TelevisionList(ctx).selected().matchesTv(tv))return true
        if(ctl.state is ConnectionState.Connected){
            try {wire.checkConnection();return true}
            catch(_:com.jrs8205.appletvremote.protocol.companion.CompanionException.Remote){return true}
            catch(_:Exception){ /* Rebuild the failed transport below. */ }
        }else if((ctl.state as? ConnectionState.Disconnected)?.reason!=DisconnectReason.CONNECTION_LOST)return true
        if(!mediaOwner || !ctx.options.getBoolean("media",false) || !TelevisionList(ctx).saved(tv.name))return true
        wire.allowPairing(false)
        val result=try { ctl.reconnect() } finally { wire.allowPairing(visible===ctl) }
        return (result as? ConnectionState.Disconnected)?.reason!=DisconnectReason.CONNECTION_LOST
    }

    // Runs on worker. A cold alarm may open a verified, short-lived session
    // but must never displace an active remote, present a PIN or retry a command.
    fun timed(context:Context,plan:SleepPlan,claim:()->Boolean):Boolean {
        val ctl=current
        if(ctl!=null && !ctl.endpoint.matchesTv(plan.tv))return false
        if(ctl?.state is ConnectionState.Connected)
            return checkNotNull(link).timedCommand(plan.pause,claim)
        if(visible!=null || !TelevisionList(context).selected().matchesTv(plan.tv))return false
        val channel=CompanionTransport(context)
        channel.allowPairing(false)
        return try {
            if(channel.connect(plan.tv) !is TransportConnectOutcome.Connected)return false
            channel.timedCommand(plan.pause,claim)
        }finally{channel.disconnect()}
    }

    fun command(context:Context, tv:AppleTvEndpoint, action:String) {
        check(TelevisionList(context).selected()?.name==tv.name)
        val display=visible
        check(display==null || display.endpoint.name==tv.name)
        if(action=="louder" || action=="quieter"){
            val key=if(action=="louder")IrKey.UP else IrKey.DOWN
            IrDevice.boundSignal(context,tv.name,key)?.let{IrDevice.send(context,it);return}
        }
        if(current?.endpoint?.name!=tv.name || current?.state !is ConnectionState.Connected) {
            check(display==null)
            val transport=CompanionTransport(context.applicationContext)
            val controller=SingleAppleTvRemoteController(tv,transport)
            attach(controller,transport,false)
            transport.allowPairing(false)
            check(controller.connect() is ConnectionState.Connected)
        }
        val ctl=checkNotNull(current)
        val wire=checkNotNull(link)
        fun press(key:RemoteKey){check(ctl.tapKey(key) is RemoteCommandResult.Accepted)}
        when(action) {
            "start" -> playback?.invoke(tv.name,wire.lastPlayback)
            "play" -> wire.play(true)
            "pause" -> wire.play(false)
            "toggle" -> press(RemoteKey.PLAY_PAUSE)
            "next" -> wire.skip(context.options.getInt("next",10).toDouble())
            "previous" -> wire.skip(-context.options.getInt("previous",10).toDouble())
            "louder" -> press(RemoteKey.VOLUME_UP)
            "quieter" -> press(RemoteKey.VOLUME_DOWN)
            else -> error("Unknown command")
        }
    }
}
