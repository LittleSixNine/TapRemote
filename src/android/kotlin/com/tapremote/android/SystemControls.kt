package com.tapremote.android

import android.app.*
import android.appwidget.*
import android.content.*
import android.media.*
import android.media.session.*
import android.os.*
import android.service.quicksettings.TileService
import android.widget.Toast

internal fun RemoteIcon.bitmap():android.graphics.Bitmap {
    val size=context.px(26)
    val bitmap=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888)
    layout(0,0,size,size)
    draw(android.graphics.Canvas(bitmap))
    return bitmap
}

private fun remoteIntent(ctx:Context)=Intent(ctx,MainActivity::class.java)
    .putExtra("resumeSaved",true)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
private const val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
internal fun openRemote(ctx:Context)=PendingIntent.getActivity(ctx,0,remoteIntent(ctx),flags)
internal fun commandIntent(ctx:Context,action:String,name:String)=
    PendingIntent.getForegroundService(ctx,action.hashCode(),Intent(ctx,ControlsService::class.java)
        .setData(android.net.Uri.fromParts("remote",name,null)).setAction(action).putExtra("name",name),flags)

class RemoteTile : TileService() {
    override fun onStartListening(){
        super.onStartListening()
        qsTile?.apply {
            label=getString(R.string.tile_label)
            icon=android.graphics.drawable.Icon.createWithResource(this@RemoteTile,R.drawable.ic_tile_remote)
            if(Build.VERSION.SDK_INT>=29) subtitle=options.getString("last",uiContext().getString(R.string.choose_tv))
            state=android.service.quicksettings.Tile.STATE_INACTIVE
            updateTile()
        }
    }
    @Suppress("DEPRECATION")
    override fun onClick(){
        super.onClick()
        if(Build.VERSION.SDK_INT>=34) startActivityAndCollapse(openRemote(this))
        else startActivityAndCollapse(remoteIntent(this))
    }
}

class ControlsService : Service() {
    private lateinit var session:MediaSession
    private val main=Handler(Looper.getMainLooper())
    private var target=""
    private var playing:Boolean?=null
    private var active=false
    private var newest=0
    private var checking=false
    private var retryMs=2000L
    private val retry=Runnable { checkLink() }
    private fun cancelRetry(){
        main.removeCallbacks(retry)
        retryMs=2000L
    }
    private fun scheduleCheck(){
        if(!active || !RemoteRuntime.mediaOwner || checking)return
        main.removeCallbacks(retry)
        main.postDelayed(retry,retryMs)
        retryMs=minOf(60000L,retryMs*2)
    }
    private fun checkLink(){
        val tv=TelevisionList(this).selected()?:return
        if(!active || !RemoteRuntime.mediaOwner || checking || tv.name!=target)return
        main.removeCallbacks(retry)
        checking=true
        RemoteRuntime.worker.execute {
            val done=runCatching { RemoteRuntime.recover(applicationContext,tv) }.getOrDefault(false)
            main.post {
                checking=false
                if(!active || !tv.matchesTv(TelevisionList(this).selected()))return@post
                if(done)cancelRetry() else scheduleCheck()
            }
        }
    }
    private val unlock=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){
            if(intent.action!=Intent.ACTION_USER_PRESENT || !active || !RemoteRuntime.mediaOwner)return
            WidgetPlayback.wake(applicationContext)
            checkLink()
        }
    }

    override fun onBind(intent:Intent?)=null
    override fun onCreate(){
        super.onCreate()
        val filter=IntentFilter(Intent.ACTION_USER_PRESENT)
        if(Build.VERSION.SDK_INT>=33)registerReceiver(unlock,filter,Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(unlock,filter)
        RemoteRuntime.connectionChanged={tv,connected->
            if(tv.name==target && tv.matchesTv(TelevisionList(this).selected())){
                if(connected)cancelRetry() else scheduleCheck()
            }
        }
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,uiContext().getString(R.string.channel_title),NotificationManager.IMPORTANCE_LOW))
        session=MediaSession(this,"TapRemote")
        session.setSessionActivity(openRemote(this))
        session.setPlaybackToRemote(object:VolumeProvider(VOLUME_CONTROL_RELATIVE,100,50){
            override fun onAdjustVolume(direction:Int){
                if(direction==AudioManager.ADJUST_LOWER || direction==AudioManager.ADJUST_RAISE)
                    main.post {dispatch(if(direction<0)"quieter" else "louder")}
            }
        })
        session.setCallback(object:MediaSession.Callback(){
            override fun onPlay()=dispatch(if(playing==null)"toggle" else "play")
            override fun onPause()=dispatch("pause")
            override fun onSkipToNext()=dispatch("next")
            override fun onSkipToPrevious()=dispatch("previous")
            override fun onFastForward()=dispatch("next")
            override fun onRewind()=dispatch("previous")
            override fun onStop()=dismiss()
        },main)
        RemoteRuntime.playback={name,state->main.post {
            if(active && name==target){playing=state;publish()}
        }}
    }

    private fun dismiss(){
        options.edit().putBoolean("media",false).apply()
        stopSelf()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        newest=startId
        val action=intent?.action ?: "start"
        val selected=TelevisionList(this).selected()
        if(selected==null || intent?.getStringExtra("name")!=selected.name) {
            if(!active)stopSelf(startId)
            return START_NOT_STICKY
        }
        if(action=="stop"){dismiss();return START_NOT_STICKY}
        if(target!=selected.name){playing=null;cancelRetry()}
        target=selected.name
        active=true
        RemoteRuntime.mediaOwner=options.getBoolean("media",false)
        publish()
        dispatch(action,startId)
        return START_NOT_STICKY
    }
    private fun dispatch(action:String,id:Int=newest){
        if(!active)return
        val tv=TelevisionList(this).selected() ?: return
        if(tv.name!=target)return
        val ctx=applicationContext
        RemoteRuntime.worker.execute {
            val result=runCatching { RemoteRuntime.command(ctx,tv,action) }
            main.post {
                if(!active || tv.name!=target)return@post
                if(result.isFailure){
                    Toast.makeText(ctx,ctx.uiContext().getString(R.string.reconnect_hint),Toast.LENGTH_SHORT).show()
                    if(RemoteRuntime.mediaOwner)scheduleCheck() else if(id==newest)stopSelf(id)
                }else if(!options.getBoolean("media",false))stopSelf(id)
                else {
                    when(action){
                        "play"->playing=true
                        "pause"->playing=false
                    }
                    publish()
                }
            }
        }
    }
    override fun onConfigurationChanged(newConfig:android.content.res.Configuration){
        super.onConfigurationChanged(newConfig)
        if(active)publish()
    }
    private fun publish(){
        val title=if(playing==null)"TapRemote" else if(playing==true)uiContext().getString(R.string.playing) else uiContext().getString(R.string.paused)
        val state=if(playing==true)PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,target)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,title).build())
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
            .setState(state,PlaybackState.PLAYBACK_POSITION_UNKNOWN,if(playing==true)1f else 0f).build())
        session.isActive=true
        val note=Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_remote).setContentTitle(target).setContentText(title)
            .setContentIntent(openRemote(this)).setOnlyAlertOnce(true).setShowWhen(false)
            .setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0,1,2))
        fun button(kind:String,label:String,op:String){
            val icon=RemoteIcon(this,kind,24f)
            if(kind=="previous" || kind=="next")icon.seconds=options.getInt(kind,10)
            note.addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithBitmap(icon.bitmap()),
                label,commandIntent(this,op,target)).build())
        }
        button("previous",uiContext().getString(R.string.rewind),"previous")
        if(playing==true)button("pause",uiContext().getString(R.string.pause),"pause")
        else button("play",uiContext().getString(R.string.play_pause),if(playing==null)"toggle" else "play")
        button("next",uiContext().getString(R.string.fast_forward),"next")
        button("close",uiContext().getString(R.string.stop_controls),"stop")
        startForeground(107,note.build())
    }
    override fun onDestroy(){
        active=false
        unregisterReceiver(unlock)
        RemoteRuntime.connectionChanged=null
        RemoteRuntime.playback=null
        RemoteRuntime.mediaOwner=false
        RemoteRuntime.worker.execute{RemoteRuntime.dropIfHidden()}
        main.removeCallbacksAndMessages(null)
        session.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    companion object {
        private const val CHANNEL="tv.controls"
        fun stop(ctx:Context){ctx.stopService(Intent(ctx,ControlsService::class.java))}
        fun sync(ctx:Context){
            if(ctx.watch)return
            RemoteWidget.refresh(ctx)
            val tv=TelevisionList(ctx).selected()
            if(!ctx.options.getBoolean("media",false) || tv==null){stop(ctx);return}
            try {
                ctx.startForegroundService(Intent(ctx,ControlsService::class.java).setAction("start").putExtra("name",tv.name))
            }catch(_:IllegalStateException){
                Toast.makeText(ctx,ctx.uiContext().getString(R.string.media_error),Toast.LENGTH_SHORT).show()
            }
        }
    }
}
